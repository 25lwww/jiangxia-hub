import SwiftUI

struct DormPowerView: View {
    @EnvironmentObject var store: PlanStore
    @Environment(\.colorScheme) private var scheme
    @Environment(\.presentationMode) private var presentation
    @State private var areas: [DormRoomNode] = []
    @State private var buildings: [DormRoomNode] = []
    @State private var units: [DormRoomNode] = []
    @State private var rooms: [DormRoomNode] = []
    @State private var areaId = ""
    @State private var buildId = ""
    @State private var unitId = ""
    @State private var roomName = DormPowerStoreIOS.roomName
    @State private var roomVerify = DormPowerStoreIOS.roomVerify
    @State private var reading: DormReading? = DormPowerStoreIOS.cached()
    @State private var loading = false
    @State private var message = ""
    @State private var rebind = false
    @State private var enabled = DormPowerStoreIOS.enabled
    @State private var intervalText = String(DormPowerStoreIOS.intervalHours)
    @State private var thresholdText = String(format: "%.1f", DormPowerStoreIOS.threshold)

    var body: some View {
        let palette = HubPalette.resolve(theme: store.plan.theme, scheme: scheme)
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Button("返回") { presentation.wrappedValue.dismiss() }.font(.system(size: 15)).foregroundColor(palette.accent)
                    Spacer()
                    Text("宿舍电量查询").font(.system(size: 18, weight: .semibold)).foregroundColor(palette.fg)
                    Spacer()
                    if !roomVerify.isEmpty {
                        Button("刷新") { refresh() }.font(.system(size: 14)).foregroundColor(palette.accent).disabled(loading)
                    }
                }
                if !message.isEmpty { Text(message).font(.system(size: 12)).foregroundColor(message.contains("失败") ? Color(hex: 0xD64545) : palette.secondary) }
                if loading { ProgressView().frame(maxWidth: .infinity) }
                if roomVerify.isEmpty || rebind {
                    treeCard(palette)
                } else {
                    boundCard(palette)
                    readingCard(palette)
                    settingsCard(palette)
                }
            }.padding(.horizontal, 16).padding(.vertical, 10)
        }
        .background(palette.bg.ignoresSafeArea())
        .onAppear {
            if roomVerify.isEmpty || rebind { loadAreas() }
            else if reading == nil { refresh() }
        }
        .onChange(of: rebind) { _ in if rebind && areas.isEmpty { loadAreas() } }
        .onChange(of: roomVerify) { _ in if !roomVerify.isEmpty && reading == nil && !loading { refresh() } }
    }

    private func treeCard(_ palette: HubPalette) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("选择缴费房间").font(.system(size: 15, weight: .semibold)).foregroundColor(palette.fg)
            Text("缴费单位：福建江夏学院 · 项目：电费支出（云缴费）").font(.system(size: 12)).foregroundColor(palette.secondary)
            Text("按 主校区 → 楼栋 → 单元/楼层 → 房间 选择；无需登录账号。").font(.system(size: 11)).foregroundColor(palette.secondary)
            nodeList("校区", areas, selected: areaId, palette: palette) { areaId = $0.id; buildings = []; units = []; rooms = []; loadBuildings($0.id) }
            if !areaId.isEmpty { nodeList("楼栋", buildings, selected: buildId, palette: palette) { buildId = $0.id; units = []; rooms = []; loadUnits(areaId, $0.id) } }
            if !buildId.isEmpty { nodeList("单元/楼层", units, selected: unitId, palette: palette) { unitId = $0.id; rooms = []; loadRooms(areaId, buildId, $0.id) } }
            if !unitId.isEmpty { nodeList("房间", rooms, selected: "", palette: palette) { chooseRoom($0) } }
            if !roomVerify.isEmpty { Button("取消更换") { rebind = false }.font(.system(size: 13)).foregroundColor(palette.accent) }
        }.padding(14).frame(maxWidth: .infinity, alignment: .leading).background(palette.surface).cornerRadius(16)
    }

    private func nodeList(_ title: String, _ nodes: [DormRoomNode], selected: String, palette: HubPalette, onPick: @escaping (DormRoomNode) -> Void) -> some View {
        VStack(alignment: .leading, spacing: 1) {
            if !nodes.isEmpty {
                Text(title).font(.system(size: 12, weight: .semibold)).foregroundColor(palette.secondary).padding(.top, 4)
                ForEach(nodes) { node in
                    Button { onPick(node) } label: {
                        HStack {
                            Text(node.name).font(.system(size: 13)).foregroundColor(node.id == selected ? palette.accent : palette.fg)
                            Spacer()
                            if node.id == selected { Text("已选").font(.system(size: 11)).foregroundColor(palette.accent) }
                        }.padding(.vertical, 5)
                    }.buttonStyle(PlainButtonStyle())
                }
            }
        }
    }

    private func boundCard(_ palette: HubPalette) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Text(roomName.isEmpty ? "已绑定房间" : roomName).font(.system(size: 15, weight: .semibold)).foregroundColor(palette.fg)
                Spacer()
                Button("更换房间") { rebind = true; areas = []; buildings = []; units = []; rooms = [] }.font(.system(size: 13)).foregroundColor(palette.accent)
            }
            Text("缴费单位：福建江夏学院 · 项目：电费支出（云缴费）").font(.system(size: 11)).foregroundColor(palette.secondary)
        }.padding(14).frame(maxWidth: .infinity, alignment: .leading).background(palette.surface).cornerRadius(16)
    }

    private func readingCard(_ palette: HubPalette) -> some View {
        let avg: Double? = reading.flatMap { DormPowerMathIOS.averageDaily($0, DormPowerStoreIOS.history()) }
        let remain = reading.flatMap { DormPowerMathIOS.remainingHours($0.odd, avg) }
        let now = Date().timeIntervalSince1970
        let forecast = reading.flatMap { DormPowerMathIOS.forecast(now, $0.odd, avg) }
        let th = Double(thresholdText) ?? DormPowerStoreIOS.threshold
        let alert = reading.flatMap { DormPowerMathIOS.alert($0, avg, threshold: th, now: now) }
        return VStack(alignment: .leading, spacing: 5) {
            Text("当前电量").font(.system(size: 15, weight: .semibold)).foregroundColor(palette.fg)
            if let r = reading {
                Text(String(format: "%.1f 度", r.odd)).font(.system(size: 32, weight: .bold)).foregroundColor(palette.accent)
                Text(String(format: "约 ¥%.2f（电价 0.533 元/度）", r.odd * 0.533)).font(.system(size: 12)).foregroundColor(palette.secondary)
                Text("近期日均：" + (avg.map { String(format: "%.1f 度/天", $0) } ?? "数据积累中")).font(.system(size: 12)).foregroundColor(palette.fg)
                Text("当前电量还能用：" + DormPowerMathIOS.durationText(remain)).font(.system(size: 12)).foregroundColor(palette.fg)
                Text("预计用完：" + DormPowerMathIOS.dateText(forecast)).font(.system(size: 12)).foregroundColor(palette.fg)
                Text("最近查询：" + DormPowerMathIOS.dateText(r.at)).font(.system(size: 11)).foregroundColor(palette.secondary)
            } else {
                Text(loading ? "正在查询…" : "暂无数据，点击右上角刷新").font(.system(size: 13)).foregroundColor(palette.secondary)
            }
            if let alert = alert { Text(alert).font(.system(size: 12)).foregroundColor(Color(hex: 0xD64545)) }
            Text("学校每日 00:00–00:30 为一卡通结算时段；低电预警按“撑到次日 08:00 + 20% 余量”计算。").font(.system(size: 11)).foregroundColor(palette.secondary)
        }.padding(14).frame(maxWidth: .infinity, alignment: .leading).background(palette.surface).cornerRadius(16)
    }

    private func settingsCard(_ palette: HubPalette) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("定时查询与低电预警").font(.system(size: 15, weight: .semibold)).foregroundColor(palette.fg)
            Toggle("开启定时查询", isOn: $enabled).toggleStyle(SwitchToggleStyle())
                .onChange(of: enabled) { on in if on { DormPowerIOS.requestNotificationPermission() } }
            HStack {
                Text("每").font(.system(size: 13)).foregroundColor(palette.fg)
                TextField("小时", text: $intervalText).keyboardType(.numberPad).textFieldStyle(RoundedBorderTextFieldStyle()).frame(width: 70)
                Text("小时自动查询").font(.system(size: 13)).foregroundColor(palette.fg)
            }
            HStack {
                Text("低电阈值").font(.system(size: 13)).foregroundColor(palette.fg)
                TextField("度", text: $thresholdText).keyboardType(.decimalPad).textFieldStyle(RoundedBorderTextFieldStyle()).frame(width: 80)
                Text("度").font(.system(size: 13)).foregroundColor(palette.fg)
            }
            Button("保存设置") { saveSettings() }.frame(maxWidth: .infinity).padding(.vertical, 8).background(palette.accent).foregroundColor(.white).cornerRadius(10)
            Text("iOS 后台定时查询受系统调度限制，会结合后台刷新与回到前台时补查；请允许通知。").font(.system(size: 11)).foregroundColor(palette.secondary)
        }.padding(14).frame(maxWidth: .infinity, alignment: .leading).background(palette.surface).cornerRadius(16)
    }

    private func loadAreas() {
        loading = true; message = "正在读取校区…"
        DormPowerAPI.shared.fetchAreas { result in
            loading = false
            switch result { case .success(let list): areas = list; message = ""; case .failure(let e): message = "读取校区失败：\(e.localizedDescription)" }
        }
    }
    private func loadBuildings(_ area: String) {
        loading = true
        DormPowerAPI.shared.fetchBuildings(area: area) { result in
            loading = false
            switch result { case .success(let list): buildings = list; case .failure(let e): message = "读取楼栋失败：\(e.localizedDescription)" }
        }
    }
    private func loadUnits(_ area: String, _ build: String) {
        loading = true
        DormPowerAPI.shared.fetchUnits(area: area, build: build) { result in
            loading = false
            switch result { case .success(let list): units = list; case .failure(let e): message = "读取单元失败：\(e.localizedDescription)" }
        }
    }
    private func loadRooms(_ area: String, _ build: String, _ unit: String) {
        loading = true
        DormPowerAPI.shared.fetchRooms(area: area, build: build, unit: unit) { result in
            loading = false
            switch result { case .success(let list): rooms = list; case .failure(let e): message = "读取房间失败：\(e.localizedDescription)" }
        }
    }
    private func chooseRoom(_ room: DormRoomNode) {
        roomName = room.name; roomVerify = room.id; reading = nil; rebind = false
        DormPowerStoreIOS.save(roomName: room.name, roomVerify: room.id)
        refresh()
    }
    private func refresh() {
        guard !roomVerify.isEmpty, !loading else { return }
        loading = true; message = "正在查询电量…"
        DormPowerAPI.shared.fetchReading(roomName: roomName, roomVerify: roomVerify) { result in
            loading = false
            switch result {
            case .success(let r): reading = r; DormPowerStoreIOS.record(r); message = ""
            case .failure(let e): message = "查询失败：\(e.localizedDescription)"
            }
        }
    }
    private func saveSettings() {
        guard let hours = Int(intervalText), (1...24).contains(hours), let th = Double(thresholdText), th >= 0 else {
            message = "请输入有效的小时数和低电阈值"; return
        }
        DormPowerStoreIOS.saveSettings(enabled: enabled, hours: hours, threshold: th)
        HubBackground.scheduleNextRefresh()
        if enabled { DormPowerIOS.runIfDue(force: true) }
        message = enabled ? "已保存：每 \(hours) 小时自动查询" : "已关闭定时查询"
    }
}
