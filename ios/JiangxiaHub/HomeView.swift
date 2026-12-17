import SwiftUI
import UIKit

enum HitokotoClient {
    static func fetch(_ completion: @escaping (String?) -> Void) {
        guard let url = URL(string: "https://v1.hitokoto.cn/?encode=json&charset=utf-8") else {
            completion(nil); return
        }
        var req = URLRequest(url: url)
        req.timeoutInterval = 8
        req.setValue("JiangxiaHub/0.3 iOS", forHTTPHeaderField: "User-Agent")
        URLSession.shared.dataTask(with: req) { data, _, _ in
            var result: String?
            if let data = data,
               let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
               let text = (obj["hitokoto"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) {
                let from = ((obj["from"] as? String) ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
                if !text.isEmpty {
                    result = from.isEmpty ? text : "\(text) —— \(from)"
                }
            }
            DispatchQueue.main.async { completion(result) }
        }.resume()
    }
}

let hubAllServices = ["趣智校园", "快递取件", "乐校通", "宿舍购电", "故障报修", "教务系统", "网上办事大厅", "第二课堂", "必备指南", "学生缴费", "学校官网"]

struct QuickServiceEditorView: View {
    let current: [String]
    let onSave: ([String]) -> Void
    @Environment(\.presentationMode) private var mode
    @EnvironmentObject var store: PlanStore
    @Environment(\.colorScheme) private var scheme

    @State private var selected: Set<String> = []
    @State private var items: [String] = []

    init(current: [String], onSave: @escaping ([String]) -> Void) {
        self.current = current
        self.onSave = onSave
        let known = current.filter { hubAllServices.contains($0) }
        let rest = hubAllServices.filter { !current.contains($0) }
        var seen = Set<String>()
        let ordered = (known + rest).filter { seen.insert($0).inserted }
        _items = State(initialValue: ordered)
        _selected = State(initialValue: Set(current))
    }

    var body: some View {
        let palette = HubPalette.resolve(theme: store.plan.theme, scheme: scheme)
        NavigationView {
            List {
                Section(header: Text("勾选要显示的快捷方式；按住右侧三条横杠拖动排序，靠前的显示在前。")
                    .font(.system(size: 12))
                    .foregroundColor(palette.secondary)) {
                    ForEach(items, id: \.self) { service in
                        HStack(spacing: 10) {
                            Button(action: { toggle(service) }) {
                                Image(systemName: selected.contains(service) ? "checkmark.circle.fill" : "circle")
                                    .foregroundColor(selected.contains(service) ? palette.accent : palette.secondary)
                            }
                            .buttonStyle(PlainButtonStyle())
                            Image(systemName: serviceSymbol(service))
                                .font(.system(size: 15))
                                .foregroundColor(palette.accent)
                            Text(service).font(.system(size: 13)).foregroundColor(palette.fg)
                        }
                    }
                    .onMove { offsets, dest in items.move(fromOffsets: offsets, toOffset: dest) }
                }
            }
            .environment(\.editMode, .constant(.active))
            .navigationTitle("编辑常用服务")
            .navigationBarTitleDisplayMode(.inline)
            .navigationBarItems(
                leading: Button("取消") { mode.wrappedValue.dismiss() },
                trailing: Button("保存") {
                    onSave(items.filter { selected.contains($0) })
                    mode.wrappedValue.dismiss()
                }
            )
        }
    }

    private func toggle(_ service: String) {
        if selected.contains(service) { selected.remove(service) } else { selected.insert(service) }
    }
}

struct HomeView: View {
    @EnvironmentObject var store: PlanStore
    @EnvironmentObject var router: HubRouter
    @Environment(\.colorScheme) private var scheme

    @State private var quote = ""
    @State private var showShortcutEditor = false
    @State private var showGuidePicker = false
    @State private var zoomImage: GuideImage?

    var body: some View {
        let palette = HubPalette.resolve(theme: store.plan.theme, scheme: scheme)
        let plan = store.plan
        let today = HubDate.today
        let todayLessons = plan.on(today)
        let month = HubDate.cal.component(.month, from: today)
        let dayOfMonth = HubDate.cal.component(.day, from: today)
        let weekday = HubDate.weekday(today)

        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(quote.isEmpty ? "你好，今天也顺利" : quote)
                        .font(.system(size: 14))
                        .foregroundColor(palette.secondary)
                        .lineLimit(2)
                    Text("\(month)月\(dayOfMonth)日 · 星期\(HubTimes.weekNames[weekday - 1])")
                        .font(.system(size: 23, weight: .bold))
                        .foregroundColor(palette.fg)
                }
                .padding(.top, 17)
                .padding(.bottom, 16)

                SectionHeader(title: "今日课程", action: "查看课表", onAction: { router.tab = 1 }, palette: palette)
                VStack(alignment: .leading, spacing: 5) {
                    Text("今天有 \(todayLessons.count) 门课")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(palette.accent)
                    if todayLessons.isEmpty {
                        Text("没有课程安排，留些时间给自己。")
                            .font(.system(size: 13))
                            .foregroundColor(palette.secondary)
                    }
                    ForEach(todayLessons, id: \.id) { l in
                        Button(action: { router.tab = 1 }) {
                            HStack(alignment: .top, spacing: 0) {
                                VStack(alignment: .leading, spacing: 1) {
                                    Text("\(l.first)-\(l.last)")
                                        .font(.system(size: 12, weight: .bold))
                                        .foregroundColor(palette.accent)
                                    Text("\(HubTimes.start(l.first))-\(HubTimes.end(l.last))")
                                        .font(.system(size: 10))
                                        .foregroundColor(palette.secondary)
                                }
                                .frame(width: 88, alignment: .leading)
                                VStack(alignment: .leading, spacing: 1) {
                                    Text(l.name)
                                        .font(.system(size: 14, weight: .medium))
                                        .foregroundColor(palette.fg)
                                    Text(l.room)
                                        .font(.system(size: 12))
                                        .foregroundColor(palette.secondary)
                                }
                                Spacer()
                            }
                            .padding(.vertical, 5)
                        }
                        .buttonStyle(PlainButtonStyle())
                    }
                }
                .padding(15)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(palette.surface)
                .cornerRadius(23)

                Spacer().frame(height: 22)

                SectionHeader(title: "常用服务", action: "管理", onAction: { showShortcutEditor = true }, palette: palette)
                serviceGrid(services: plan.commonServices, palette: palette)

                Spacer().frame(height: 22)

                SectionHeader(title: "必备指南", action: "管理", onAction: { showGuidePicker = true }, palette: palette)
                let homeGuides = plan.homeGuides.compactMap { GuideCatalog.byId($0) }
                if homeGuides.isEmpty {
                    Text("暂无展示图片，点击右上角「管理」添加")
                        .font(.system(size: 12))
                        .foregroundColor(palette.secondary)
                        .padding(.vertical, 6)
                }
                ForEach(homeGuides) { img in
                    GuideCard(image: img, palette: palette) { zoomImage = img }
                        .padding(.bottom, 10)
                }

                Spacer().frame(height: 22)

                Button(action: { router.showToast(LifeLinks.openQqChannel()) }) {
                    HStack(alignment: .top, spacing: 10) {
                        Image(systemName: "megaphone.fill")
                            .font(.system(size: 17))
                            .foregroundColor(palette.accent)
                        VStack(alignment: .leading, spacing: 3) {
                            Text("校园公告").font(.system(size: 15, weight: .semibold)).foregroundColor(palette.fg)
                            Text("点击加入 QQ 频道查看公告")
                                .font(.system(size: 12))
                                .foregroundColor(palette.secondary)
                            Text("点击进入 QQ 频道")
                                .font(.system(size: 10))
                                .foregroundColor(palette.accent)
                        }
                        Spacer()
                    }
                    .padding(15)
                    .background(palette.surface)
                    .cornerRadius(21)
                }
                .buttonStyle(PlainButtonStyle())
                .padding(.bottom, 14)
            }
            .padding(.horizontal, 18)
        }
        .background(palette.bg.ignoresSafeArea())
        .navigationBarHidden(true)
        .onAppear {
            HitokotoClient.fetch { text in
                if let text = text { quote = text }
            }
        }
        .sheet(isPresented: $showShortcutEditor) {
            QuickServiceEditorView(current: store.plan.commonServices) { list in
                store.update { $0.commonServices = list }
            }
        }
        .sheet(isPresented: $showGuidePicker) {
            GuidePickerView(current: store.plan.homeGuides) { ids in
                store.update { $0.homeGuides = ids }
            }
        }
        .fullScreenCover(item: $zoomImage) { img in
            GuideZoomView(image: img)
        }
    }

    private func serviceGrid(services: [String], palette: HubPalette) -> some View {
        let columns = [GridItem(.flexible(), spacing: 9), GridItem(.flexible(), spacing: 9), GridItem(.flexible(), spacing: 9)]
        return LazyVGrid(columns: columns, spacing: 9) {
            ForEach(Array(services.enumerated()), id: \.offset) { _, service in
                Button(action: { router.open(service) }) {
                    VStack(spacing: 8) {
                        Spacer(minLength: 0)
                        Image(systemName: serviceSymbol(service))
                            .font(.system(size: 22))
                            .foregroundColor(palette.accent)
                        Text(service)
                            .font(.system(size: 11, weight: .medium))
                            .foregroundColor(palette.fg)
                            .lineLimit(1)
                        Spacer(minLength: 0)
                    }
                    .frame(maxWidth: .infinity)
                    .frame(height: 95)
                    .background(palette.surface)
                    .cornerRadius(19)
                }
                .buttonStyle(PlainButtonStyle())
                .simultaneousGesture(LongPressGesture(minimumDuration: 0.45).onEnded { _ in
                    if service == "乐校通" { router.sheet = .lexSettings }
                })
            }
        }
    }
}
