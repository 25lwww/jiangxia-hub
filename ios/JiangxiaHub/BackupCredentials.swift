import Foundation
import WebKit

/// 备份/恢复登录凭证（敏感）：趣智校园会话 + 内置 WebView（教务/统一身份认证等）的 Cookie。
enum BackupCredentials {
    /// 读取 WKWebView 共享 Cookie 存储里与学校域名相关的 Cookie。
    /// 内部用信号量等待异步回调，调用方不要在主线程阻塞等待（本函数由后台队列调用）。
    static func collectWebCookies() -> [[String: Any]] {
        let store = WKWebsiteDataStore.default().httpCookieStore
        let sem = DispatchSemaphore(value: 0)
        var out: [[String: Any]] = []
        store.getAllCookies { cookies in
            for c in cookies where c.domain.contains("fjjxu.edu.cn") {
                let host = c.domain.hasPrefix(".") ? String(c.domain.dropFirst()) : c.domain
                let path = c.path.isEmpty ? "/" : c.path
                var e: [String: Any] = [
                    "url": "https://\(host)\(path)",
                    "name": c.name,
                    "value": c.value,
                    "domain": c.domain,
                    "path": path,
                    "secure": c.isSecure,
                    "httpOnly": c.isHTTPOnly
                ]
                if let exp = c.expiresDate { e["expires"] = exp.timeIntervalSince1970 }
                out.append(e)
            }
            sem.signal()
        }
        _ = sem.wait(timeout: .now() + 4)
        return out
    }

    /// 恢复 Cookie（兼容双端写入的 {url,name,value,domain,path} 结构）。
    static func restoreWebCookies(_ entries: [[String: Any]]) {
        let store = WKWebsiteDataStore.default().httpCookieStore
        for e in entries {
            guard let name = e["name"] as? String, !name.isEmpty,
                  let value = e["value"] as? String else { continue }
            var domain = (e["domain"] as? String) ?? ""
            if domain.isEmpty, let urlStr = e["url"] as? String, let url = URL(string: urlStr) {
                domain = url.host ?? ""
            }
            guard !domain.isEmpty else { continue }
            let path = ((e["path"] as? String).flatMap { $0.isEmpty ? nil : $0 }) ?? "/"
            var props: [HTTPCookiePropertyKey: Any] = [
                .name: name,
                .value: value,
                .domain: domain,
                .path: path
            ]
            if (e["secure"] as? Bool) == true { props[.secure] = "TRUE" }
            if let exp = e["expires"] as? Double, exp > 0 {
                props[.expires] = Date(timeIntervalSince1970: exp)
            }
            if let cookie = HTTPCookie(properties: props) {
                store.setCookie(cookie, completionHandler: nil)
            }
        }
    }
}
