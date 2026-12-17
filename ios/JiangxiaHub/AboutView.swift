import SwiftUI

enum AppMeta {
    static let repo = "https://github.com/25lwww/jiangxia-hub"
    static var version: String {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "0.3.0"
    }
}

struct AboutView: View {
    @EnvironmentObject var store: PlanStore
    @Environment(\.colorScheme) private var scheme

    private let credits: [(String, String)] = [
        ("CampusHub-User", "https://github.com/qianyumeng0228/CampusHub-User"),
        ("WUTer-pocket", "https://github.com/adrian147258/WUTer-pocket"),
        ("Android Design System Skills", "https://github.com/Yang-Ya-Chao/android-design-system-skills"),
        ("FolkPatch", "https://github.com/LyraVoid/FolkPatch"),
        ("QuickJump", "https://github.com/chuhe0719/QuickJump"),
        ("LinYu", "https://github.com/yehu-imei/linyu")
    ]

    var body: some View {
        let palette = HubPalette.resolve(theme: store.plan.theme, scheme: scheme)
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                VStack(alignment: .leading, spacing: 4) {
                    Text("关于与开源致谢")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundColor(palette.fg)
                    Text("江夏校园通 (by @25lwww)")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(palette.fg)
                    Text("版本 \(AppMeta.version)  ·  Apache-2.0")
                        .font(.system(size: 12))
                        .foregroundColor(palette.secondary)
                    Button(action: { LifeLinks.openUri(AppMeta.repo) }) {
                        Text("GitHub 仓库").font(.system(size: 13))
                    }
                    .foregroundColor(palette.accent)
                    .padding(.top, 4)
                    ForEach(credits, id: \.0) { name, url in
                        Button(action: { LifeLinks.openUri(url) }) {
                            Text(name).font(.system(size: 12))
                        }
                        .foregroundColor(palette.accent)
                    }
                }
                .padding(15)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(palette.surface)
                .cornerRadius(21)

                VStack(alignment: .leading, spacing: 8) {
                    Text("声明与隐私边界")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundColor(palette.fg)
                    Text("本软件非福建江夏学院官方作品，仅由个人开发与维护，与学校官方及校内任何机构不存在隶属、合作、授权或赞助关系；软件中出现的学校名称、系统入口仅用于说明兼容对象，相关校园系统的知识产权归其权利人所有。")
                        .font(.system(size: 12))
                        .foregroundColor(palette.secondary)
                        .lineSpacing(4)
                    Text("安全与本地化：课表导入通过应用内置网页直接访问学校教务系统，不在第三方服务器中继或保存账号密码；课表、提醒、偏好及备份数据均保存在手机本地，APP 不进行云端上传，备份与恢复只通过本地文件完成。账号、密码、验证码等敏感信息不会写入日志。")
                        .font(.system(size: 12))
                        .foregroundColor(palette.secondary)
                        .lineSpacing(4)
                    Text("透明开源：本应用以 Apache-2.0 许可开源，源代码及第三方开源项目的许可信息见项目仓库与 NOTICE 文件。趣智校园、快递、缴费、教务等第三方功能仅在你主动点击后与对应服务通信。")
                        .font(.system(size: 12))
                        .foregroundColor(palette.secondary)
                        .lineSpacing(4)
                    Text("使用提示：学校教务、缴费、水控等第三方系统可能调整接口或规则，相关功能以实际可用为准；因使用第三方服务产生的账号、费用及数据风险由用户自行承担。")
                        .font(.system(size: 12))
                        .foregroundColor(palette.secondary)
                        .lineSpacing(4)
                }
                .padding(15)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(palette.surface)
                .cornerRadius(21)
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 16)
        }
        .background(palette.bg.ignoresSafeArea())
        .navigationTitle("关于")
        .navigationBarTitleDisplayMode(.inline)
    }
}
