import SwiftUI
import UIKit

// MARK: - 乐校通跳转设置

struct LexiaotongSettingsView: View {
    @Environment(\.presentationMode) private var mode
    @EnvironmentObject var store: PlanStore
    @Environment(\.colorScheme) private var scheme
    @State private var channel = LexiaotongPrefs.channel
    @State private var hint = LexiaotongPrefs.hintEnabled

    var body: some View {
        let palette = HubPalette.resolve(theme: store.plan.theme, scheme: scheme)
        NavigationView {
            Form {
                Section(header: Text("跳转方式")) {
                    Button(action: { channel = "wechat" }) {
                        HStack {
                            Text("跳转微信小程序").foregroundColor(palette.fg)
                            Spacer()
                            if channel == "wechat" {
                                Image(systemName: "checkmark").foregroundColor(palette.accent)
                            }
                        }
                    }
                    Button(action: { channel = "alipay" }) {
                        HStack {
                            Text("跳转支付宝小程序").foregroundColor(palette.fg)
                            Spacer()
                            if channel == "alipay" {
                                Image(systemName: "checkmark").foregroundColor(palette.accent)
                            }
                        }
                    }
                }
                Section(header: Text("提示")) {
                    Toggle("跳转提示", isOn: $hint)
                    Text("开启后每次跳转都会提示，长按乐校通可更换方式。")
                        .font(.system(size: 11))
                        .foregroundColor(palette.secondary)
                }
            }
            .navigationTitle("乐校通跳转设置")
            .navigationBarTitleDisplayMode(.inline)
            .navigationBarItems(
                leading: Button("取消") { mode.wrappedValue.dismiss() },
                trailing: Button("保存") {
                    LexiaotongPrefs.save(channel: channel, hint: hint)
                    mode.wrappedValue.dismiss()
                }
            )
        }
    }
}

// MARK: - 快递取件（深链快捷跳转，参考 QuickJump，MIT）

struct ExpressChain {
    let uris: [String]
}

struct ExpressEntry: Identifiable {
    let id = UUID()
    let title: String
    let app: String
    let symbol: String
    let chains: [ExpressChain]
    let web: String?
}

enum ExpressLauncher {
    static let entries: [ExpressEntry] = [
        ExpressEntry(title: "菜鸟身份码", app: "菜鸟裹裹", symbol: "shippingbox.fill",
                     chains: [ExpressChain(uris: ["cainiao://desktop/station_code", "cainiao://client.main"])],
                     web: nil),
        ExpressEntry(title: "淘宝身份码", app: "淘宝", symbol: "bag.fill",
                     chains: [ExpressChain(uris: [
                        "taobao://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fpages-fast.m.taobao.com%2Fwow%2Fz%2Funiapp%2F1011717%2Flast-mile-fe%2Fend-collect-platform%2Fidentity-code%3Fx-ssr%3Dtrue",
                        "tbopen://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fpages-fast.m.taobao.com%2Fwow%2Fz%2Funiapp%2F1011717%2Flast-mile-fe%2Fend-collect-platform%2Fidentity-code%3Fx-ssr%3Dtrue"
                     ])],
                     web: "https://pages-fast.m.taobao.com/wow/z/uniapp/1011717/last-mile-fe/end-collect-platform/identity-code?x-ssr=true"),
        ExpressEntry(title: "淘宝待取快递", app: "淘宝", symbol: "bag.fill",
                     chains: [ExpressChain(uris: [
                        "taobao://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fpages-fast.m.taobao.com%2Fwow%2Fz%2Funiapp%2F1100333%2Flast-mile-fe%2Fm-end-school-tab%2Fhome",
                        "tbopen://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fpages-fast.m.taobao.com%2Fwow%2Fz%2Funiapp%2F1100333%2Flast-mile-fe%2Fm-end-school-tab%2Fhome"
                     ])],
                     web: "https://pages-fast.m.taobao.com/wow/z/uniapp/1100333/last-mile-fe/m-end-school-tab/home"),
        ExpressEntry(title: "拼多多身份码", app: "拼多多", symbol: "bag.fill",
                     chains: [ExpressChain(uris: [
                        "pinduoduo://com.xunmeng.pinduoduo/mdkd/package?tab=ID_CODE&entry_source=11&refer_page_name=login&refer_page_sn=10169",
                        "pinduoduo://com.xunmeng.pinduoduo/mdkd/package?tab=ID_CODE&entry_source=11",
                        "pinduoduo://com.xunmeng.pinduoduo/mdkd/package"
                     ])],
                     web: "https://m.pinduoduo.net/mdkd/package?entry_source=18&extra_params=from_wx_jump%3D1&p_channel=0"),
        ExpressEntry(title: "拼多多待取快递", app: "拼多多", symbol: "bag.fill",
                     chains: [ExpressChain(uris: ["pinduoduo://com.xunmeng.pinduoduo/mdkd/package"])],
                     web: "https://m.pinduoduo.net/mdkd/package?entry_source=18&extra_params=from_wx_jump%3D1&p_channel=0"),
        ExpressEntry(title: "抖音待取快递", app: "抖音 / 抖音极速版", symbol: "play.rectangle.fill",
                     chains: [
                        ExpressChain(uris: ["snssdk1128://ecom_order_list", "snssdk1128://wallet"]),
                        ExpressChain(uris: ["snssdk2329://ecom_order_list", "snssdk2329://wallet"])
                     ], web: nil),
        ExpressEntry(title: "京东待取快递", app: "京东", symbol: "bag.fill",
                     chains: [ExpressChain(uris: ["openjd://virtual?params=%7B%22category%22%3A%22jump%22%2C%22des%22%3A%22orderlist%22%7D"])],
                     web: "https://order.jd.com/center/list.action")
    ]

    /// 依次尝试深链、网页；全部失败返回提示文案
    static func launch(_ entry: ExpressEntry, completion: @escaping (String?) -> Void) {
        var candidates: [String] = []
        for chain in entry.chains { candidates.append(contentsOf: chain.uris) }
        if let web = entry.web { candidates.append(web) }
        tryNext(candidates, index: 0, entry: entry, completion: completion)
    }

    private static func tryNext(_ urls: [String], index: Int, entry: ExpressEntry, completion: @escaping (String?) -> Void) {
        guard index < urls.count else {
            completion("暂时无法打开「\(entry.title)」，请确认已安装\(entry.app)或稍后重试")
            return
        }
        guard let url = URL(string: urls[index]) else {
            tryNext(urls, index: index + 1, entry: entry, completion: completion)
            return
        }
        UIApplication.shared.open(url, options: [:]) { ok in
            DispatchQueue.main.async {
                if ok { completion(nil) } else { tryNext(urls, index: index + 1, entry: entry, completion: completion) }
            }
        }
    }
}

struct ExpressView: View {
    @EnvironmentObject var store: PlanStore
    @Environment(\.colorScheme) private var scheme
    @Environment(\.presentationMode) private var mode
    @State private var status = ""

    var body: some View {
        let palette = HubPalette.resolve(theme: store.plan.theme, scheme: scheme)
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                Text("快递取件")
                    .font(.system(size: 24, weight: .bold))
                    .foregroundColor(palette.fg)
                Text("本地快捷跳转 · 不登录平台账号、不读取快递数据")
                    .font(.system(size: 12))
                    .foregroundColor(palette.secondary)
                ForEach(ExpressLauncher.entries) { entry in
                    Button(action: {
                        ExpressLauncher.launch(entry) { msg in status = msg ?? "" }
                    }) {
                        HStack(spacing: 13) {
                            Image(systemName: entry.symbol)
                                .font(.system(size: 20))
                                .foregroundColor(palette.accent)
                                .frame(width: 28)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(entry.title)
                                    .font(.system(size: 15, weight: .semibold))
                                    .foregroundColor(palette.fg)
                                Text("\(entry.app) · 点击直达")
                                    .font(.system(size: 12))
                                    .foregroundColor(palette.secondary)
                            }
                            Spacer()
                            Image(systemName: "chevron.right")
                                .font(.system(size: 13))
                                .foregroundColor(palette.secondary)
                        }
                        .padding(15)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(palette.surface)
                        .cornerRadius(20)
                    }
                    .buttonStyle(PlainButtonStyle())
                }
                if !status.isEmpty {
                    Text(status)
                        .font(.system(size: 12))
                        .foregroundColor(palette.secondary)
                }
                Text("入口清单参考 QuickJump（MIT），入口失效时会依次尝试备用链接或网页。")
                    .font(.system(size: 11))
                    .foregroundColor(palette.secondary)
                    .padding(.top, 6)
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 16)
        }
        .background(palette.bg.ignoresSafeArea())
        .navigationTitle("快递取件")
        .navigationBarTitleDisplayMode(.inline)
    }
}
