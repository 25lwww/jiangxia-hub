import SwiftUI
import UIKit
import UserNotifications

struct QzFoundDevice: Identifiable {
    let id: UUID
    let name: String
    let rssi: Int
}

private let qzCountdownChoices: [(String, Int)] = [("关闭", 0), ("5分", 5), ("10分", 10), ("15分", 15), ("20分", 20), ("30分", 30)]

struct QizhiHomeView: View {
    @EnvironmentObject var store: PlanStore
    @Environment(\.presentationMode) private var mode
    @Environment(\.colorScheme) private var scheme

    @State private var session: QzSession?
    @State private var phone = ""
    @State private var smsCode = ""
    @State private var smsSent = false
    @State private var busy = false
    @State private var scanning = false
    @State private var status = ""
    @State private var wallet = ""
    @State private var keepScreen = false
    @State private var countdownMinutes = 0
    @State private var bills: [QzBill] = []
    @State private var billMonth = HubDate.monthStart(Date())
    @State private var found: [QzFoundDevice] = []
    @State private var devices: [QzWaterDevice] = []
    @State private var activeDevice: QzWaterDevice?
    @State private var startedAt: Double = 0
    @State private var elapsed: Double = 0
    @State private var timer: Timer?

    private var palette: HubPalette { HubPalette.resolve(theme: store.plan.theme, scheme: scheme) }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                Text("趣智校园").font(.system(size: 22, weight: .bold)).foregroundColor(palette.fg)
                Text("宿舍热水 · 智能蓝牙/云端水控").font(.system(size: 12)).foregroundColor(palette.secondary)

                if session == nil {
                    loginCard
                } else {
                    accountCard
                    if !found.isEmpty { foundCard }
                    if !bills.isEmpty { billsCard }
                    ForEach(devices, id: \.mac) { device in deviceCard(device) }
                }

                if !status.isEmpty {
                    Text(status).font(.system(size: 12)).foregroundColor(palette.secondary).padding(.vertical, 4)
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 14)
        }
        .background(palette.bg.ignoresSafeArea())
        .navigationTitle("趣智校园")
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { restoreState() }
        .onDisappear { timer?.invalidate(); UIApplication.shared.isIdleTimerDisabled = false }
    }

    // MARK: 登录卡片

    private var loginCard: some View {
        VStack(alignment: .leading, spacing: 9) {
            Text("手机号登录").font(.system(size: 15, weight: .semibold)).foregroundColor(palette.fg)
            TextField("手机号", text: Binding(get: { phone }, set: { phone = String($0.filter { $0.isNumber }.prefix(11)); smsSent = false }))
                .keyboardType(.numberPad)
                .textFieldStyle(RoundedBorderTextFieldStyle())
                .disabled(busy)
            HStack(spacing: 8) {
                TextField("短信验证码", text: Binding(get: { smsCode }, set: { smsCode = String($0.filter { $0.isNumber }.prefix(6)) }))
                    .keyboardType(.numberPad)
                    .textFieldStyle(RoundedBorderTextFieldStyle())
                    .disabled(busy)
                Button(smsSent ? "已发送" : "获取验证码") { sendSms() }
                    .font(.system(size: 13))
                    .foregroundColor(palette.accent)
                    .disabled(busy || phone.count != 11 || smsSent)
            }
            Button(busy ? "处理中…" : "登录趣智校园") { login() }
                .font(.system(size: 15, weight: .medium))
                .foregroundColor(palette.accent)
                .disabled(busy || !smsSent || smsCode.count != 6)
            Text("发码和登录均由你主动操作。会话令牌经 iOS Keychain 加密后保存在本机。")
                .font(.system(size: 11))
                .foregroundColor(palette.secondary)
        }
        .padding(15)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(palette.surface)
        .cornerRadius(22)
    }

    // MARK: 账户卡片

    private var accountCard: some View {
        VStack(alignment: .leading, spacing: 9) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(session?.userName.isEmpty == false ? session!.userName : "趣智校园账户")
                        .font(.system(size: 15, weight: .semibold)).foregroundColor(palette.fg)
                    Text(phone).font(.system(size: 12)).foregroundColor(palette.secondary)
                }
                Spacer()
                Button("退出") { logout() }
                    .font(.system(size: 13)).foregroundColor(palette.accent)
            }
            HStack(spacing: 10) {
                Button(scanning ? "正在扫描…" : "扫描附近热水器") { scan() }
                    .font(.system(size: 13))
                    .foregroundColor(palette.accent)
                    .disabled(busy || scanning)
                Button(wallet.isEmpty ? "读取余额" : "余额 ¥\(wallet)") { refreshWallet() }
                    .font(.system(size: 13))
                    .foregroundColor(palette.accent)
                    .disabled(busy)
            }
            Toggle(isOn: Binding(get: { keepScreen }, set: { v in
                keepScreen = v
                UserDefaults.standard.set(v, forKey: "qz.keepScreen")
                UIApplication.shared.isIdleTimerDisabled = v
            })) {
                Text("用水时屏幕常亮").font(.system(size: 13)).foregroundColor(palette.fg)
            }
            HStack(spacing: 6) {
                Text("超时关水").font(.system(size: 12)).foregroundColor(palette.secondary)
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 5) {
                        ForEach(qzCountdownChoices.indices, id: \.self) { i in
                            let choice = qzCountdownChoices[i]
                            Button(choice.0) {
                                countdownMinutes = choice.1
                                UserDefaults.standard.set(choice.1, forKey: "qz.countdown")
                            }
                            .font(.system(size: 12))
                            .foregroundColor(countdownMinutes == choice.1 ? .white : palette.fg)
                            .padding(.horizontal, 9)
                            .padding(.vertical, 5)
                            .background(countdownMinutes == choice.1 ? palette.accent : palette.line.opacity(0.55))
                            .cornerRadius(13)
                        }
                    }
                }
            }
            HStack(spacing: 12) {
                Button("读取账单") { refreshBills() }.font(.system(size: 13)).foregroundColor(palette.accent).disabled(busy)
                Button("刷新常用") { restoreFavorites() }.font(.system(size: 13)).foregroundColor(palette.accent).disabled(busy)
            }
        }
        .padding(15)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(palette.surface)
        .cornerRadius(22)
    }

    private var foundCard: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("附近设备").font(.system(size: 14, weight: .semibold)).foregroundColor(palette.fg)
            ForEach(found.sorted { $0.rssi > $1.rssi }) { f in
                Button(action: { inspectFound(f) }) {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(f.name).font(.system(size: 13, weight: .medium)).foregroundColor(palette.fg)
                            Text("信号 \(f.rssi) dBm").font(.system(size: 11)).foregroundColor(palette.secondary)
                        }
                        Spacer()
                        Text("查询并添加").font(.system(size: 12)).foregroundColor(palette.accent)
                    }
                    .padding(.vertical, 4)
                }
                .buttonStyle(PlainButtonStyle())
            }
        }
        .padding(15)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(palette.surface)
        .cornerRadius(22)
    }

    private var billsCard: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack {
                Button("‹") { billMonth = HubDate.monthStart(HubDate.add(billMonth, days: -1)); refreshBills() }
                    .foregroundColor(palette.accent)
                Text(monthTitle(billMonth)).font(.system(size: 14, weight: .semibold)).foregroundColor(palette.fg).frame(maxWidth: .infinity)
                Button("›") { billMonth = HubDate.monthStart(HubDate.add(billMonth, days: 32)); refreshBills() }
                    .foregroundColor(palette.accent)
            }
            ForEach(bills.prefix(20).indices, id: \.self) { i in
                let b = bills[i]
                HStack {
                    VStack(alignment: .leading, spacing: 1) {
                        Text(b.description.isEmpty ? "趣智消费" : b.description).font(.system(size: 12)).foregroundColor(palette.fg)
                        Text(b.date).font(.system(size: 10)).foregroundColor(palette.secondary)
                    }
                    Spacer()
                    Text("¥\(b.money)").font(.system(size: 12)).foregroundColor(palette.fg)
                }
                .padding(.vertical, 2)
            }
        }
        .padding(15)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(palette.surface)
        .cornerRadius(22)
    }

    private func deviceCard(_ device: QzWaterDevice) -> some View {
        let inUse = !device.activeOrder.isEmpty
        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(device.name).font(.system(size: 14, weight: .semibold)).foregroundColor(palette.fg)
                    Text(device.sn).font(.system(size: 11)).foregroundColor(palette.secondary)
                }
                Spacer()
                Button(device.favourite ? "★ 常用" : "☆ 收藏") { toggleFavorite(device) }
                    .font(.system(size: 13)).foregroundColor(palette.accent)
            }
            HStack {
                Text(device.isBle != false ? "通道：蓝牙直连" : "通道：云端")
                    .font(.system(size: 12)).foregroundColor(palette.secondary)
                Spacer()
                Button("切换通道") { toggleChannel(device) }
                    .font(.system(size: 13)).foregroundColor(palette.accent)
            }
            if inUse {
                Text("用水中 · \(Int(elapsed) / 60)分\(Int(elapsed) % 60)秒")
                    .font(.system(size: 13)).foregroundColor(Color(hex: 0x4C9875))
                Button(busy ? "正在复核…" : "结束用水") { stopUsage(device) }
                    .font(.system(size: 14, weight: .medium)).foregroundColor(palette.accent).disabled(busy)
            } else {
                Button(busy ? "处理中…" : "开始用水") { startUsage(device) }
                    .font(.system(size: 14, weight: .medium)).foregroundColor(palette.accent).disabled(busy)
            }
        }
        .padding(15)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(palette.surface)
        .cornerRadius(22)
    }

    // MARK: - 状态

    private func restoreState() {
        session = QizhiAPI.savedSession()
        phone = session?.telephone ?? phone
        keepScreen = UserDefaults.standard.bool(forKey: "qz.keepScreen")
        countdownMinutes = UserDefaults.standard.integer(forKey: "qz.countdown")
        UIApplication.shared.isIdleTimerDisabled = keepScreen
        if session != nil {
            loadLocalState()
            restoreFavorites()
            refreshWallet()
        }
        timer = Timer.scheduledTimer(withTimeInterval: 1, repeats: true) { _ in
            guard let device = activeDevice, !device.activeOrder.isEmpty, startedAt > 0 else { return }
            elapsed = max(0, Date().timeIntervalSince1970 - startedAt / 1000)
        }
    }

    private func monthTitle(_ d: Date) -> String {
        let c = HubDate.cal.dateComponents([.year, .month], from: d)
        return String(format: "%04d-%02d", c.year ?? 0, c.month ?? 0)
    }

    // MARK: - 登录

    private func sendSms() {
        busy = true
        let p = phone
        QizhiAPI.run { () -> String in
            do {
                let r = try QizhiAPI.sendSms(p)
                return r.ok ? r.message : (r.message.isEmpty ? "验证码发送失败" : r.message)
            } catch {
                return error.localizedDescription
            }
        } completion: { msg in
            busy = false
            status = msg
            smsSent = true
        }
    }

    private func login() {
        busy = true
        let p = phone, code = smsCode
        QizhiAPI.run { () -> (QzSession?, String) in
            do { return try QizhiAPI.loginSms(phone: p, code: code) } catch { return (nil, error.localizedDescription) }
        } completion: { pair in
            busy = false
            guard let s = pair.0 else { status = pair.1; return }
            if !QizhiAPI.saveSession(s) {
                status = "登录成功，但保存本机会话失败，请重试"
                return
            }
            session = s
            status = pair.1
            refreshWallet()
            loadLocalState()
            restoreFavorites()
        }
    }

    private func logout() {
        QizhiAPI.clearSession()
        session = nil
        devices = []
        activeDevice = nil
        startedAt = 0
        wallet = ""
        status = "已退出登录"
    }

    // MARK: - 余额 / 账单

    private func refreshWallet() {
        guard let s = session else { return }
        busy = true
        QizhiAPI.run { QizhiAPI.wallet(s) } completion: { r in
            busy = false
            wallet = (r.data?["money"] as? String) ?? ""
            status = r.message
        }
    }

    private func refreshBills() {
        guard let s = session else { return }
        let month = monthTitle(billMonth)
        busy = true
        QizhiAPI.run { QizhiAPI.monthBills(s, month: month) } completion: { pair in
            busy = false
            bills = pair.1
            status = pair.0.ok ? "\(month) 账单 \(pair.1.count) 条" : pair.0.message
        }
    }

    // MARK: - 设备

    private func scan() {
        guard !scanning else { return }
        scanning = true
        status = "正在扫描附近热水器…"
        found = []
        DispatchQueue.global(qos: .userInitiated).async {
            let ble = QzBLE()
            let list = ble.scan(timeout: 12) { _, _, _ in }
            ble.disconnect()
            DispatchQueue.main.async {
                scanning = false
                found = list.map { QzFoundDevice(id: $0.id, name: $0.name, rssi: $0.rssi) }
                status = list.isEmpty ? "扫描结束，未发现趣智校园热水器" : "扫描结束，发现 \(list.count) 台设备"
            }
        }
    }

    private func inspectFound(_ f: QzFoundDevice) {
        guard let s = session else { return }
        busy = true
        status = "正在核验设备与订单状态…"
        DispatchQueue.global(qos: .userInitiated).async {
            let ble = QzBLE()
            let conn = ble.connect(identifier: f.id)
            if case .failed(let reason) = conn {
                ble.disconnect()
                DispatchQueue.main.async { busy = false; status = "连接失败：\(reason)" }
                return
            }
            let payload = ble.queryRaw()
            ble.disconnect()
            guard let payload = payload else {
                DispatchQueue.main.async { busy = false; status = "未能读取设备状态" }
                return
            }
            // iOS 拿不到广播 MAC：从状态帧里试候选 MAC，命中哪个就用哪个查台账
            var resolved: QzDeviceInfo?
            var ledger = ""
            for cand in QzBleFlow.macCandidates(from: payload) + MacFormat.lookupVariants(f.name) {
                let (api, info) = QizhiAPI.fullDeviceByMac(s, mac: cand)
                if api.ok, let info = info, !info.sn.isEmpty {
                    resolved = info
                    ledger = cand
                    break
                }
            }
            guard let info = resolved else {
                DispatchQueue.main.async { busy = false; status = "未能核验设备信息/订单状态，暂不加入可控设备" }
                return
            }
            QizhiStore.rememberPeripheral(peripheralId: f.id.uuidString, mac: ledger)
            let existing = QizhiStore.favorites(s).first { ($0["snCode"] as? String) == info.sn }
            let order = QizhiAPI.queryUsing(s, sn: info.sn)
            var device = QzWaterDevice(name: info.name, mac: ledger, sn: info.sn, id: info.id,
                                       projectId: info.projectId, smallTypeId: info.smallTypeId,
                                       bigTypeId: info.bigTypeId, isBle: info.isBle ?? true,
                                       favourite: existing != nil, ledgerMac: ledger,
                                       peripheralId: f.id.uuidString)
            if order.apiOk {
                if order.orderNo.isEmpty || order.isOwner {
                    device.activeOrder = order.isOwner ? order.orderNo : ""
                    device.owner = !order.orderNo.isEmpty && order.isOwner
                } else {
                    DispatchQueue.main.async { busy = false; status = "设备正由其他账户使用" }
                    return
                }
            }
            let orderActive = device.activeOrder
            DispatchQueue.main.async {
                busy = false
                setDevice(device)
                if !orderActive.isEmpty {
                    registerActiveOrder(device, order: orderActive, at: Date().timeIntervalSince1970 * 1000, ble: QizhiStore.bleSession(s))
                    status = "已恢复本人进行中的订单"
                } else {
                    status = "设备已验证空闲，可以开始使用"
                }
            }
        }
    }

    private func setDevice(_ d: QzWaterDevice) {
        if let idx = devices.firstIndex(where: { $0.mac == d.mac }) { devices[idx] = d }
        else { devices.append(d) }
        if !d.activeOrder.isEmpty && d.owner {
            activeDevice = d
            if startedAt == 0 { startedAt = Date().timeIntervalSince1970 * 1000 }
        }
    }

    private func loadLocalState() {
        guard let s = session else { return }
        for item in QizhiStore.favorites(s) {
            let d = QizhiStore.device(fromFavorite: item, session: s)
            if !d.mac.isEmpty && !devices.contains(where: { $0.mac == d.mac }) { devices.append(d) }
        }
        if let saved = QizhiStore.activeOrder(s) {
            let sn = (saved["sn"] as? String) ?? ""
            if let row = devices.first(where: { $0.sn == sn }) {
                var order = row
                order.activeOrder = (saved["order"] as? String) ?? ""
                order.owner = true
                order.autoEndAt = (saved["autoEnd"] as? Double) ?? 0
                setDevice(order)
                startedAt = (saved["started"] as? Double) ?? Date().timeIntervalSince1970 * 1000
                QzWatcher.shared.start(session: s)
            }
        }
    }

    private func restoreFavorites() {
        guard let s = session else { return }
        for item in QizhiStore.favorites(s) {
            let raw = QizhiStore.device(fromFavorite: item, session: s)
            if raw.mac.isEmpty || devices.contains(where: { $0.mac == raw.mac }) { continue }
            var device = raw
            var resolved: QzDeviceInfo?
            var ledger = device.mac
            for cand in MacFormat.lookupVariants(device.mac) {
                let (api, info) = QizhiAPI.fullDeviceByMac(s, mac: cand)
                if api.ok, let info = info { resolved = info; ledger = cand; break }
            }
            if let info = resolved {
                device = QzWaterDevice(name: info.name, mac: ledger, sn: info.sn, id: info.id,
                                       projectId: info.projectId, smallTypeId: info.smallTypeId,
                                       bigTypeId: info.bigTypeId, isBle: info.isBle ?? true,
                                       favourite: true, ledgerMac: ledger, peripheralId: device.peripheralId)
                let order = QizhiAPI.queryUsing(s, sn: device.sn)
                if order.apiOk && (order.orderNo.isEmpty || order.isOwner) {
                    device.activeOrder = order.isOwner ? order.orderNo : ""
                    device.owner = !order.orderNo.isEmpty && order.isOwner
                }
            }
            let present = devices.contains(where: { $0.mac == device.mac })
            if !present { devices.append(device) }
        }
    }

    private func toggleFavorite(_ device: QzWaterDevice) {
        guard let s = session else { return }
        var d = device
        if d.favourite {
            QizhiStore.removeFavorite(s, d)
            d.favourite = false
            status = "已移出常用设备"
        } else {
            QizhiStore.addFavorite(s, d)
            d.favourite = true
            status = "已加入常用设备"
        }
        if let idx = devices.firstIndex(where: { $0.mac == device.mac }) { devices[idx] = d }
    }

    private func toggleChannel(_ device: QzWaterDevice) {
        var d = device
        let currentlyBle = d.isBle != false
        d.isBle = !currentlyBle
        if let idx = devices.firstIndex(where: { $0.mac == device.mac }) { devices[idx] = d }
        status = d.isBle == true ? "已切换为蓝牙直连" : "已切换为云端"
    }

    private func registerActiveOrder(_ device: QzWaterDevice, order: String, at: Double, ble: QzBleSession? = nil) {
        guard let s = session else { return }
        let end = countdownMinutes > 0 ? at + Double(countdownMinutes) * 60000 : 0
        var updated = device
        updated.activeOrder = order
        updated.owner = true
        updated.autoEndAt = end
        setDevice(updated)
        startedAt = at
        activeDevice = updated
        QizhiStore.saveOrder(s, device: updated, order: order, startedAt: at, autoEndAt: end)
        if let ble = ble { QizhiStore.saveBleSession(s, session: ble, startedAt: at) } else { QizhiStore.clearBleSession(s) }
        QzWatcher.shared.start(session: s)
        requestLocalNotificationPermission()
    }

    private func clearActiveOrder(_ device: QzWaterDevice) {
        guard let s = session else { return }
        activeDevice = nil
        startedAt = 0
        elapsed = 0
        var d = device
        d.activeOrder = ""
        d.owner = false
        d.autoEndAt = 0
        if let idx = devices.firstIndex(where: { $0.mac == device.mac }) { devices[idx] = d }
        QizhiStore.clearOrder(s)
        QizhiStore.clearBleSession(s)
        QzWatcher.shared.stop()
    }

    private func requestLocalNotificationPermission() {
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound]) { _, _ in }
    }

    // MARK: - 用水

    private func startUsage(_ device: QzWaterDevice) {
        guard let s = session else { return }
        busy = true
        DispatchQueue.global(qos: .userInitiated).async {
            if device.isBle != false {
                guard let pid = UUID(uuidString: device.peripheralId) else {
                    DispatchQueue.main.async { busy = false; status = "请先扫描附近热水器并添加该设备（需要蓝牙绑定）" }
                    return
                }
                let result = QzBleFlow.open(session: s, device: device, peripheralId: pid)
                DispatchQueue.main.async {
                    busy = false
                    switch result {
                    case .opened(let sess):
                        registerActiveOrder(device, order: sess.orderNo, at: Date().timeIntervalSince1970 * 1000, ble: sess)
                        status = "已通过蓝牙流程确认开阀"
                    case .notBleDevice:
                        status = "此设备不包含水控蓝牙服务"
                    case .unconfirmed(let m), .failed(let m):
                        status = m
                    }
                }
                return
            }
            // 云端通道
            let pre = QizhiAPI.currentOrder(s, sn: device.sn)
            guard pre.ok, let data = pre.data else {
                DispatchQueue.main.async { busy = false; status = "无法确认设备空闲，未发送开水请求" }
                return
            }
            let occupied = (data["orderNo"] as? String) ?? ""
            let owner = (data["isOwner"] as? Bool) ?? false
            if !occupied.isEmpty {
                DispatchQueue.main.async {
                    busy = false
                    if owner {
                        registerActiveOrder(device, order: occupied, at: Date().timeIntervalSince1970 * 1000)
                        status = "已恢复本人进行中的订单"
                    } else { status = "设备正由其他账户使用，未发送开水请求" }
                }
                return
            }
            let started = QizhiAPI.start(s, sn: device.sn)
            guard started.ok else {
                DispatchQueue.main.async { busy = false; status = "开水请求未确认：\(started.message)；请先核对设备状态，不会自动重发" }
                return
            }
            var confirmedOrder = ""
            for _ in 0..<8 {
                Thread.sleep(forTimeInterval: 0.9)
                let check = QizhiAPI.startResult(s, sn: device.sn)
                if check.ok, let d = check.data,
                   let no = d["orderNo"] as? String, !no.isEmpty,
                   (d["deviceSnCode"] as? String) == device.sn {
                    confirmedOrder = no
                    break
                }
            }
            DispatchQueue.main.async {
                busy = false
                if confirmedOrder.isEmpty {
                    status = "开水结果尚未确认，未重复提交请求；请手动刷新订单状态"
                } else {
                    registerActiveOrder(device, order: confirmedOrder, at: Date().timeIntervalSince1970 * 1000)
                    status = "已确认开始用水"
                }
            }
        }
    }

    private func stopUsage(_ device: QzWaterDevice) {
        guard let s = session else { return }
        busy = true
        DispatchQueue.global(qos: .userInitiated).async {
            if let ble = QizhiStore.bleSession(s), ble.sn == device.sn {
                let res = QzBleFlow.close(session: s, bleSession: ble)
                DispatchQueue.main.async {
                    busy = false
                    switch res {
                    case .closed(let api):
                        clearActiveOrder(device)
                        let money = (api?.data?["upMoney"] as? String) ?? ""
                        status = "蓝牙用水已结束并完成结算" + (money.isEmpty ? "" : " · 消费 ¥\(money)")
                    case .pending(let m), .failed(let m):
                        status = m
                    }
                }
                return
            }
            let pre = QizhiAPI.currentOrder(s, sn: device.sn)
            let order = (pre.data?["orderNo"] as? String) ?? ""
            let isOwner = (pre.data?["isOwner"] as? Bool) ?? false
            guard pre.ok, isOwner, order == device.activeOrder else {
                DispatchQueue.main.async { busy = false; status = "无法确认订单仍归属当前账户，未发送关水请求" }
                return
            }
            let close = QizhiAPI.stop(s, sn: device.sn, order: device.activeOrder)
            guard close.ok else {
                DispatchQueue.main.async { busy = false; status = "关水命令未确认：\(close.message)" }
                return
            }
            DispatchQueue.main.async { status = "关水请求已受理，正在检查设备订单状态" }
            for attempt in 1...6 {
                Thread.sleep(forTimeInterval: 1.5)
                let check = QizhiAPI.currentOrder(s, sn: device.sn)
                if check.ok, let data = check.data {
                    let current = (data["orderNo"] as? String) ?? ""
                    let stillOwner = (data["isOwner"] as? Bool) ?? false
                    if current.isEmpty || current != device.activeOrder {
                        let result = QizhiAPI.consumeResult(s, sn: device.sn, order: device.activeOrder)
                        DispatchQueue.main.async {
                            busy = false
                            clearActiveOrder(device)
                            if let n = result.data?["consumeMoney"] as? NSNumber {
                                status = String(format: "关水已确认，消费 ¥%.3f", n.doubleValue / 1000.0)
                            } else {
                                status = "关水已确认，结算金额稍后更新"
                            }
                        }
                        return
                    }
                    if !stillOwner {
                        DispatchQueue.main.async { busy = false; status = "订单状态变化，已停止自动复核，请重新检查" }
                        return
                    }
                }
                if attempt == 6 {
                    DispatchQueue.main.async { busy = false; status = "设备仍未确认空闲；保留订单状态，请稍后重试" }
                }
            }
        }
    }
}

extension QizhiAPI {
    /// 在后台队列执行同步任务，结果回到主线程
    static func run<T>(_ work: @escaping () -> T, completion: @escaping (T) -> Void) {
        DispatchQueue.global(qos: .userInitiated).async {
            let value = work()
            DispatchQueue.main.async { completion(value) }
        }
    }
}
