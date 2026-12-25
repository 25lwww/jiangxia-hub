import SwiftUI
import UIKit

private func applyHubBarAppearance(_ palette: HubPalette) {
    let nav = UINavigationBar.appearance()
    let navAppearance = UINavigationBarAppearance()
    navAppearance.configureWithOpaqueBackground()
    navAppearance.backgroundColor = UIColor(palette.bg)
    navAppearance.titleTextAttributes = [.foregroundColor: UIColor(palette.fg)]
    navAppearance.largeTitleTextAttributes = [.foregroundColor: UIColor(palette.fg)]
    nav.standardAppearance = navAppearance
    nav.scrollEdgeAppearance = navAppearance
    nav.compactAppearance = navAppearance
    nav.tintColor = UIColor(palette.accent)
    nav.isTranslucent = false

    let tab = UITabBar.appearance()
    let tabAppearance = UITabBarAppearance()
    tabAppearance.configureWithOpaqueBackground()
    tabAppearance.backgroundColor = UIColor(palette.surface)
    for item in [tabAppearance.stackedLayoutAppearance,
                 tabAppearance.inlineLayoutAppearance,
                 tabAppearance.compactInlineLayoutAppearance] {
        item.normal.iconColor = UIColor(palette.secondary)
        item.normal.titleTextAttributes = [.foregroundColor: UIColor(palette.secondary)]
        item.selected.iconColor = UIColor(palette.accent)
        item.selected.titleTextAttributes = [.foregroundColor: UIColor(palette.accent)]
    }
    tab.standardAppearance = tabAppearance
    if #available(iOS 15.0, *) { tab.scrollEdgeAppearance = tabAppearance }
    tab.isTranslucent = false
}

struct ContentView: View {
    @EnvironmentObject var store: PlanStore
    @StateObject private var router = HubRouter()
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        let palette = HubPalette.resolve(theme: store.plan.theme, scheme: scheme)
        ZStack(alignment: .bottom) {
            TabView(selection: $router.tab) {
                NavigationView {
                    HomeView()
                }
                .navigationViewStyle(StackNavigationViewStyle())
                .tabItem { Label("首页", systemImage: "house") }
                .tag(0)

                NavigationView {
                    ScheduleView()
                }
                .navigationViewStyle(StackNavigationViewStyle())
                .tabItem { Label("课表", systemImage: "calendar") }
                .tag(1)

                NavigationView {
                    LifeView()
                }
                .navigationViewStyle(StackNavigationViewStyle())
                .tabItem { Label("生活", systemImage: "square.grid.2x2") }
                .tag(2)

                NavigationView {
                    MeView()
                }
                .navigationViewStyle(StackNavigationViewStyle())
                .tabItem { Label("我的", systemImage: "person") }
                .tag(3)
            }
            .accentColor(palette.accent)

            if let undo = router.undo {
                HStack(spacing: 12) {
                    Text(undo.message)
                        .font(.system(size: 13))
                        .foregroundColor(.white)
                    Button("撤销") {
                        undo.action()
                        router.dismissUndo()
                    }
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(.yellow)
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 10)
                .background(Color.black.opacity(0.82))
                .cornerRadius(12)
                .padding(.horizontal, 24)
                .padding(.bottom, 90)
            } else if let toast = router.toast {
                ToastOverlay(text: toast)
                    .transition(.opacity)
            }
        }
        .environmentObject(router)
        .sheet(item: $router.sheet) { sheet in
            HubSheetView(sheet: sheet)
                .environmentObject(store)
                .environmentObject(router)
        }
        .onAppear {
            applyHubBarAppearance(palette)
            ReminderCenter.shared.authorizationStatus { status in
                if status == .notDetermined {
                    ReminderCenter.shared.requestAuthorization { _ in
                        ReminderCenter.shared.reschedule(plan: store.plan)
                    }
                } else {
                    ReminderCenter.shared.reschedule(plan: store.plan)
                }
            }
        }
        .onChange(of: scheme) { _ in
            applyHubBarAppearance(HubPalette.resolve(theme: store.plan.theme, scheme: scheme))
        }
        .onChange(of: store.plan.theme) { _ in
            applyHubBarAppearance(HubPalette.resolve(theme: store.plan.theme, scheme: scheme))
        }
    }
}
