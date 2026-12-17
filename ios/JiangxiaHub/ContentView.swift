import SwiftUI

struct ContentView: View {
    @EnvironmentObject var store: PlanStore
    @Environment(\.colorScheme) private var scheme
    @State private var tab = 0

    var body: some View {
        let palette = HubPalette.resolve(theme: store.plan.theme, scheme: scheme)
        TabView(selection: $tab) {
            Text("首页").tabItem { Label("首页", systemImage: "house") }.tag(0)
            Text("课表").tabItem { Label("课表", systemImage: "calendar") }.tag(1)
            Text("生活").tabItem { Label("生活", systemImage: "square.grid.2x2") }.tag(2)
            Text("我的").tabItem { Label("我的", systemImage: "person") }.tag(3)
        }
        .accentColor(palette.accent)
    }
}
