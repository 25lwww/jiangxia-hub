import SwiftUI

struct QizhiBillsView: View {
    @EnvironmentObject var store: PlanStore
    @Environment(\.colorScheme) private var scheme
    @State private var month = HubDate.monthStart(Date())
    @State private var bills: [QzBill] = []
    @State private var loading = false
    @State private var message = ""

    private var palette: HubPalette { HubPalette.resolve(theme: store.plan.theme, scheme: scheme) }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Button("‹ 上个月") { month = HubDate.monthStart(HubDate.add(month, days: -1)); load() }.font(.system(size: 13)).foregroundColor(palette.accent)
                    Text(monthTitle(month)).font(.system(size: 15, weight: .semibold)).foregroundColor(palette.fg).frame(maxWidth: .infinity)
                    Button("下个月 ›") { month = HubDate.monthStart(HubDate.add(month, days: 32)); load() }.font(.system(size: 13)).foregroundColor(palette.accent)
                }.padding(12).background(palette.surface).cornerRadius(16)
                if !message.isEmpty { Text(message).font(.system(size: 12)).foregroundColor(palette.secondary) }
                if loading { ProgressView().frame(maxWidth: .infinity) }
                else if bills.isEmpty {
                    Text("该月无消费账单").font(.system(size: 13)).foregroundColor(palette.secondary).frame(maxWidth: .infinity).padding(28).background(palette.surface).cornerRadius(16)
                } else {
                    ForEach(bills.prefix(50).indices, id: \.self) { i in
                        let b = bills[i]
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(b.description.isEmpty ? "趣智消费" : b.description).font(.system(size: 14, weight: .medium)).foregroundColor(palette.fg)
                                Text(b.date).font(.system(size: 11)).foregroundColor(palette.secondary)
                            }
                            Spacer()
                            Text("¥\(b.money)").font(.system(size: 15, weight: .semibold)).foregroundColor(palette.accent)
                        }.padding(14).background(palette.surface).cornerRadius(16)
                    }
                }
            }.padding(.horizontal, 18).padding(.vertical, 12)
        }
        .background(palette.bg.ignoresSafeArea())
        .navigationTitle("趣智账单")
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { load() }
    }

    private func monthTitle(_ d: Date) -> String {
        let c = HubDate.cal.dateComponents([.year, .month], from: d)
        return String(format: "%04d-%02d", c.year ?? 0, c.month ?? 0)
    }

    private func load() {
        guard let s = QizhiAPI.savedSession() else { message = "请先登录趣智校园"; return }
        loading = true; message = ""
        let m = monthTitle(month)
        QizhiAPI.run { QizhiAPI.monthBills(s, month: m) } completion: { pair in
            loading = false; bills = pair.1
            if !pair.0.ok { message = pair.0.message }
        }
    }
}
