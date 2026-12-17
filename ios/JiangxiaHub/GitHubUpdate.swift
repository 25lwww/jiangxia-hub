import Foundation

struct GitHubReleaseInfo {
    let version: String
    let notes: String
    let ipaUrl: String
    let ipaName: String
    let pageUrl: String
}

struct GitHubUpdatePrompt: Identifiable {
    let id = UUID()
    let info: GitHubReleaseInfo
}

/// 从 GitHub 仓库的 latest Release 检查更新（iOS 取 .ipa 资源）。
enum GitHubUpdate {
    private static let api = "https://api.github.com/repos/25lwww/jiangxia-hub/releases/latest"

    static func fetch(completion: @escaping (GitHubReleaseInfo?) -> Void) {
        guard let url = URL(string: api) else { completion(nil); return }
        var req = URLRequest(url: url)
        req.timeoutInterval = 12
        req.setValue("application/vnd.github+json", forHTTPHeaderField: "Accept")
        req.setValue("JiangxiaHub/\(AppMeta.version)", forHTTPHeaderField: "User-Agent")
        URLSession.shared.dataTask(with: req) { data, _, _ in
            guard let data = data, let j = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
                  let tag = j["tag_name"] as? String else {
                DispatchQueue.main.async { completion(nil) }
                return
            }
            var version = tag.trimmingCharacters(in: .whitespaces)
            if version.hasPrefix("v") || version.hasPrefix("V") { version.removeFirst() }
            var ipaUrl = ""
            var ipaName = ""
            if let assets = j["assets"] as? [[String: Any]] {
                for a in assets {
                    guard let n = a["name"] as? String, n.lowercased().hasSuffix(".ipa") else { continue }
                    ipaName = n
                    ipaUrl = (a["browser_download_url"] as? String) ?? ""
                    break
                }
            }
            let info = GitHubReleaseInfo(version: version, notes: (j["body"] as? String) ?? "",
                                         ipaUrl: ipaUrl, ipaName: ipaName,
                                         pageUrl: (j["html_url"] as? String) ?? "")
            DispatchQueue.main.async { completion(info) }
        }.resume()
    }

    static func isNewer(_ remote: String, _ local: String) -> Bool {
        func parts(_ s: String) -> [Int] {
            var t = s.trimmingCharacters(in: .whitespaces)
            if t.hasPrefix("v") || t.hasPrefix("V") { t.removeFirst() }
            return t.split(separator: ".").map { Int($0) ?? 0 }
        }
        let a = parts(remote), b = parts(local)
        for i in 0..<max(a.count, b.count) {
            let x = i < a.count ? a[i] : 0
            let y = i < b.count ? b[i] : 0
            if x != y { return x > y }
        }
        return false
    }
}
