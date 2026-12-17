import Foundation
import UserNotifications

enum QzBleOpenResult {
    case opened(QzBleSession)
    case failed(String)
    case unconfirmed(String)
    case notBleDevice
}

enum QzBleCloseResult {
    case closed(QzApiResult?)
    case pending(String)
    case failed(String)
}

enum QzBleFlow {
    /// 从状态帧里找出可能表示设备 MAC 的 6 字节窗口（iOS 拿不到广播地址，连上后按候选人查台账）
    static func macCandidates(from payload: [UInt8]) -> [String] {
        guard payload.count >= 8 else { return [] }
        var out: [String] = []
        var seen = Set<String>()
        for i in 0...(payload.count - 6) {
            let slice = Array(payload[i..<(i + 6)])
            if slice.allSatisfy({ $0 == 0 || $0 == 0xFF }) { continue }
            let hex = BleFrame.toHex(slice).uppercased()
            if seen.insert(hex).inserted { out.append(hex) }
        }
        return out
    }

    static func open(session: QzSession, device: QzWaterDevice, peripheralId: UUID) -> QzBleOpenResult {
        let ledgerMac = device.ledgerMac
        let ble = QzBLE()
        switch ble.connect(identifier: peripheralId) {
        case .ready:
            break
        case .noService:
            ble.disconnect()
            return .notBleDevice
        case .failed(let reason):
            ble.disconnect()
            return .failed(reason)
        }
        guard let state = ble.query() else {
            ble.disconnect()
            return .failed("未能读取设备状态")
        }
        if state.state != 0 {
            ble.disconnect()
            return .failed("设备状态为 \(state.state)，需要先按 LinYu 遗留订单流程恢复；本次未开阀")
        }
        guard let signature = BleSignBuilder.signRateOrder(loginCode: session.loginCode, telephone: session.telephone,
                                                          deviceId: device.id, xfModel: "0",
                                                          randomNumber: state.randomNumber) else {
            ble.disconnect()
            return .failed("费率签名失败")
        }
        let rateCall = QizhiAPI.bleRate(session, deviceId: device.id, mac: ledgerMac,
                                        macType: BleSignBuilder.macType(state.devType, state.a1),
                                        bigTypeId: String(device.bigTypeId), smallTypeId: String(device.smallTypeId),
                                        proto: state.protocolType, random: state.randomNumber,
                                        xfModel: "0", signature: signature)
        let (api, rate) = rateCall
        guard api.ok, let rate = rate, !rate.downData.isEmpty else {
            ble.disconnect()
            return .failed(api.message.isEmpty ? "服务端没有返回蓝牙费率包" : api.message)
        }
        guard let bytes = BleFrame.fromHex(rate.downData) else {
            ble.disconnect()
            return .failed("费率包格式无效，未写入设备")
        }
        if !ble.writeRate(bytes) {
            ble.disconnect()
            return .unconfirmed("费率命令已发送但设备未确认，结果未知；请检查设备，勿重复操作")
        }
        let newSession = QzBleSession(mac: ledgerMac, ledgerMac: ledgerMac, deviceId: device.id, sn: device.sn,
                                      projectId: device.projectId, accountId: session.accountId,
                                      proto: state.protocolType, random: state.randomNumber,
                                      consumeDate: rate.consumeDate, orderNo: rate.orderNo,
                                      peripheralId: peripheralId.uuidString)
        QizhiStore.saveBleSession(session, session: newSession, startedAt: Date().timeIntervalSince1970 * 1000)
        return .opened(newSession)
    }

    static func close(session: QzSession, bleSession s: QzBleSession) -> QzBleCloseResult {
        guard let pid = UUID(uuidString: s.peripheralId) else {
            return .failed("缺少蓝牙设备标识，请重新扫描")
        }
        let ble = QzBLE()
        let connectResult = ble.connect(identifier: pid)
        switch connectResult {
        case .ready:
            break
        case .noService:
            ble.disconnect()
            return .failed("设备未提供兼容蓝牙水控服务")
        case .failed(let reason):
            ble.disconnect()
            return .pending("关水流程需要重新连接：\(reason)")
        }
        if !ble.closeValve() {
            ble.disconnect()
            return .pending("设备未确认关水；保留订单，重新连接后可复核")
        }
        ble.disconnect()
        Thread.sleep(forTimeInterval: 0.6)
        if case .failed(let reason) = ble.connect(identifier: pid) {
            return .pending("设备已确认关阀，结算待复核；请重新靠近设备重试（\(reason)）")
        }
        var state: QzDeviceState?
        for _ in 0..<3 where state == nil {
            state = ble.query(timeout: 4)
            if state == nil { Thread.sleep(forTimeInterval: 0.6) }
        }
        guard let st = state else {
            return .pending("关阀已发出，设备状态暂未确认")
        }
        if st.state == 0 {
            ble.disconnect()
            QizhiStore.clearBleSession(session)
            return .closed(nil)
        }
        guard let payload = ble.collect() else {
            return .pending("设备关阀后消费数据未读取，等待重试")
        }
        if payload.count < 42 || payload[0] != 0x80 {
            return .pending("设备返回数据未通过校验，未上传结算")
        }
        let xfData = BleFrame.toHex(payload).lowercased()
        guard let sig = BleSignBuilder.signUpload(loginCode: session.loginCode, telephone: session.telephone,
                                                  xfData: xfData) else {
            return .pending("结算签名失败")
        }
        let upload = QizhiAPI.bleUpload(session, proto: s.proto, random: s.random, xfData: xfData, signature: sig)
        if !upload.ok && !(upload.code == 206 || upload.code == 209) {
            if let failSig = BleSignBuilder.signFail(loginCode: session.loginCode, telephone: session.telephone,
                                                     consumeDate: s.consumeDate) {
                _ = QizhiAPI.bleFail(session, consumeDate: s.consumeDate, signature: failSig)
            }
            return .pending("结算上传未确认（\(upload.code)），保留记录等待核对")
        }
        let clData = (upload.data?["clData"] as? String) ?? ""
        let plain = KlcxkjCrypto.decryptByAes(clData)
        let backHex: String
        if let plain = plain {
            if let dash = plain.firstIndex(of: "-") {
                backHex = String(plain[plain.index(after: dash)...])
            } else {
                backHex = plain
            }
        } else {
            backHex = ""
        }
        guard let back = BleFrame.fromHex(backHex), !back.isEmpty, ble.writeBack(back) else {
            return .pending("服务端已接收消费数据，设备清理未确认；请重试连接并复核")
        }
        ble.disconnect()
        QizhiStore.clearBleSession(session)
        return .closed(upload)
    }
}

/// 订单监视（对应 Android 的 QizhiWatchService；iOS 无前台服务，改为 App 存活期间的定时复核 + 本地通知）
final class QzWatcher {
    static let shared = QzWatcher()
    private let queue = DispatchQueue(label: "edu.fjjxu.hub.qizhi.watch")
    private var token = 0

    func start(session: QzSession) {
        guard QizhiStore.activeOrder(session) != nil else { return }
        token += 1
        let my = token
        queue.async { [weak self] in self?.loop(session: session, my: my) }
    }

    func stop() { token += 1 }

    private func alive(_ my: Int) -> Bool { my == token }

    private func loop(session: QzSession, my: Int) {
        while alive(my) {
            guard let order = QizhiStore.activeOrder(session) else { return }
            let sn = (order["sn"] as? String) ?? ""
            let orderNo = (order["order"] as? String) ?? ""
            let startedAt = (order["started"] as? Double) ?? 0
            let autoEnd = (order["autoEnd"] as? Double) ?? 0
            let now = Date().timeIntervalSince1970 * 1000
            let ble = QizhiStore.bleSession(session)
            if let ble = ble, ble.sn == sn {
                if autoEnd > 0 && now >= autoEnd {
                    let result = QzBleFlow.close(session: session, bleSession: ble)
                    switch result {
                    case .closed:
                        QizhiStore.clearOrder(session)
                        QizhiStore.clearBleSession(session)
                        notify("蓝牙倒计时结束，已关阀并结算")
                        return
                    case .pending(let m), .failed(let m):
                        notify("倒计时结束：\(m)")
                    }
                    Thread.sleep(forTimeInterval: 15)
                    continue
                }
                let wait = autoEnd > 0 ? min(max((autoEnd - now) / 1000, 1), 15) : 15
                _ = startedAt
                Thread.sleep(forTimeInterval: wait)
                continue
            }
            if autoEnd > 0 && now >= autoEnd {
                let result = QizhiAPI.queryUsing(session, sn: sn)
                if result.apiOk && result.isOwner && result.orderNo == orderNo {
                    let close = QizhiAPI.stop(session, sn: sn, order: result.orderNo)
                    if close.ok {
                        if confirmIdle(session: session, sn: sn, orderNo: orderNo) {
                            QizhiStore.clearOrder(session)
                            notify("倒计时结束，已确认关水")
                            return
                        }
                        notify("倒计时结束，正在复核关水状态")
                    } else {
                        notify("倒计时结束，关水请求未确认；请立即检查设备")
                    }
                } else if result.apiOk && result.orderNo.isEmpty {
                    QizhiStore.clearOrder(session)
                    notify("设备报告空闲")
                    return
                } else {
                    notify("无法确认原订单状态，未自动发送关水")
                }
                Thread.sleep(forTimeInterval: 15)
                continue
            }
            let check = QizhiAPI.queryUsing(session, sn: sn)
            if check.apiOk {
                if check.orderNo.isEmpty {
                    QizhiStore.clearOrder(session)
                    notify("设备已报告空闲")
                    return
                }
                if check.orderNo != orderNo || !check.isOwner {
                    notify("检测到订单变化，请打开应用检查设备")
                    Thread.sleep(forTimeInterval: 15)
                    continue
                }
            }
            let wait = autoEnd > 0 ? min(max((autoEnd - now) / 1000, 1), 15) : 15
            Thread.sleep(forTimeInterval: wait)
        }
    }

    private func confirmIdle(session: QzSession, sn: String, orderNo: String) -> Bool {
        for _ in 0..<6 {
            Thread.sleep(forTimeInterval: 1.5)
            let r = QizhiAPI.queryUsing(session, sn: sn)
            if r.apiOk && (r.orderNo.isEmpty || r.orderNo != orderNo) { return true }
        }
        return false
    }

    private func notify(_ text: String) {
        let content = UNMutableNotificationContent()
        content.title = "江夏校园通 · 趣智校园"
        content.body = text
        content.sound = .default
        let trigger = UNTimeIntervalNotificationTrigger(timeInterval: 1, repeats: false)
        UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: UUID().uuidString, content: content, trigger: trigger))
    }
}
