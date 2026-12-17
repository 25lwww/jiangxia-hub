import SwiftUI
import UniformTypeIdentifiers
import CryptoKit
import CommonCrypto

enum BackupError: LocalizedError {
    case shortPassword
    case badFile
    case decryptFailed

    var errorDescription: String? {
        switch self {
        case .shortPassword: return "备份密码至少8位"
        case .badFile: return "不是江夏校园通备份文件"
        case .decryptFailed: return "密码错误或文件损坏"
        }
    }
}

enum BackupCrypto {
    /// PBKDF2-HMAC-SHA256，240000 轮，32 字节（与 Android Backup.kt 一致）
    static func deriveKey(password: String, salt: Data) -> SymmetricKey {
        let pass = Array(password.utf8)
        var key = [UInt8](repeating: 0, count: 32)
        let saltBytes = Array(salt)
        _ = pass.withUnsafeBufferPointer { p -> Int32 in
            saltBytes.withUnsafeBufferPointer { s -> Int32 in
                CCKeyDerivationPBKDF(
                    CCPBKDFAlgorithm(kCCPBKDF2),
                    p.baseAddress?.withMemoryRebound(to: Int8.self, capacity: max(1, pass.count)) { $0 },
                    pass.count,
                    s.baseAddress,
                    saltBytes.count,
                    CCPseudoRandomAlgorithm(kCCPRFHmacAlgSHA256),
                    UInt32(240_000),
                    &key,
                    key.count)
            }
        }
        return SymmetricKey(data: Data(key))
    }

    static func randomBytes(_ count: Int) -> Data {
        var bytes = [UInt8](repeating: 0, count: count)
        _ = SecRandomCopyBytes(kSecRandomDefault, count, &bytes)
        return Data(bytes)
    }

    /// 导出：JXH1 + salt16 + nonce12 + AES-GCM(ciphertext + tag)
    static func exportEncrypted(_ text: String, password: String) throws -> Data {
        guard password.count >= 8 else { throw BackupError.shortPassword }
        let salt = randomBytes(16)
        let nonceData = randomBytes(12)
        let key = deriveKey(password: password, salt: salt)
        let nonce = try AES.GCM.Nonce(data: nonceData)
        let sealed = try AES.GCM.seal(Data(text.utf8), using: key, nonce: nonce)
        var out = Data("JXH1".utf8)
        out.append(salt)
        out.append(nonceData)
        out.append(sealed.ciphertext)
        out.append(sealed.tag)
        return out
    }

    static func importEncrypted(_ bytes: Data, password: String) throws -> String {
        guard bytes.count > 32, bytes.prefix(4) == Data("JXH1".utf8) else { throw BackupError.badFile }
        let salt = bytes.subdata(in: 4..<20)
        let nonceData = bytes.subdata(in: 20..<32)
        let payload = bytes.suffix(from: 32)
        guard payload.count > 16 else { throw BackupError.decryptFailed }
        let ciphertext = payload.prefix(payload.count - 16)
        let tag = payload.suffix(16)
        let key = deriveKey(password: password, salt: salt)
        do {
            let box = try AES.GCM.SealedBox(nonce: try AES.GCM.Nonce(data: nonceData),
                                            ciphertext: ciphertext, tag: tag)
            let plain = try AES.GCM.open(box, using: key)
            guard let text = String(data: plain, encoding: .utf8) else { throw BackupError.decryptFailed }
            return text
        } catch {
            throw BackupError.decryptFailed
        }
    }
}

struct BackupFile: FileDocument {
    static var readableContentTypes: [UTType] { [.data] }
    var data: Data

    init(data: Data) { self.data = data }

    init(configuration: ReadConfiguration) throws {
        data = configuration.file.regularFileContents ?? Data()
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: data)
    }
}

struct BackupPanel: View {
    @EnvironmentObject var store: PlanStore
    @Environment(\.colorScheme) private var scheme

    @State private var password = ""
    @State private var message = ""
    @State private var incoming: Plan?
    @State private var showExporter = false
    @State private var showJSONExporter = false
    @State private var showImporter = false
    @State private var exportDoc: BackupFile?

    var body: some View {
        let palette = HubPalette.resolve(theme: store.plan.theme, scheme: scheme)
        VStack(alignment: .leading, spacing: 8) {
            Text("备份与恢复")
                .font(.system(size: 15, weight: .bold))
                .foregroundColor(palette.fg)
            Text("备份文件与 Android 版互通（JXH1 加密格式），也可导出明文 JSON。")
                .font(.system(size: 12))
                .foregroundColor(palette.secondary)
            SecureField("备份密码（至少8位）", text: $password)
                .textFieldStyle(RoundedBorderTextFieldStyle())
                .autocapitalization(.none)
                .disableAutocorrection(true)
            HStack(spacing: 10) {
                Button("加密导出") { startEncryptedExport() }
                    .font(.system(size: 13))
                Button("导入备份") {
                    if password.isEmpty { message = "请输入备份密码" } else { showImporter = true }
                }
                .font(.system(size: 13))
                Button("导出 JSON") { startJSONExport() }
                    .font(.system(size: 13))
            }
            if !message.isEmpty {
                Text(message)
                    .font(.system(size: 12))
                    .foregroundColor(palette.secondary)
            }
        }
        .padding(15)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(palette.surface)
        .cornerRadius(21)
        .fileExporter(isPresented: $showExporter, document: exportDoc,
                      contentType: .data, defaultFilename: "jiangxia-hub-backup.jxh") { result in
            switch result {
            case .success: message = "加密备份已导出"
            case .failure(let e): message = "导出失败：\(e.localizedDescription)"
            }
        }
        .fileExporter(isPresented: $showJSONExporter, document: exportDoc,
                      contentType: .json, defaultFilename: "jiangxia-hub-backup.json") { result in
            switch result {
            case .success: message = "JSON 已导出"
            case .failure(let e): message = "导出失败：\(e.localizedDescription)"
            }
        }
        .fileImporter(isPresented: $showImporter, allowedContentTypes: [.data], allowsMultipleSelection: false) { result in
            handleImport(result)
        }
        .sheet(item: $incoming) { backup in
            BackupConflictView(plan: backup, localTerms: store.plan.terms.count,
                               localLessons: store.plan.lessonCount, palette: palette) { mode in
                incoming = nil
                switch mode {
                case .overwrite:
                    store.apply(backup, merge: false)
                    message = "备份已恢复（覆盖）"
                case .merge:
                    store.apply(backup, merge: true)
                    message = "备份已合并（同名学期采用备份）"
                case .cancel:
                    break
                }
            }
        }
    }

    private func startEncryptedExport() {
        guard password.count >= 8 else { message = "备份密码至少8位"; return }
        do {
            let data = try BackupCrypto.exportEncrypted(Plan.export(store.plan), password: password)
            exportDoc = BackupFile(data: data)
            showExporter = true
        } catch {
            message = error.localizedDescription
        }
    }

    private func startJSONExport() {
        exportDoc = BackupFile(data: Data(Plan.export(store.plan).utf8))
        showJSONExporter = true
    }

    private func handleImport(_ result: Result<[URL], Error>) {
        do {
            guard let url = try result.get().first else { return }
            let scoped = url.startAccessingSecurityScopedResource()
            defer { if scoped { url.stopAccessingSecurityScopedResource() } }
            let bytes = try Data(contentsOf: url)
            let text: String
            if bytes.prefix(4) == Data("JXH1".utf8) {
                text = try BackupCrypto.importEncrypted(bytes, password: password)
            } else {
                text = String(data: bytes, encoding: .utf8) ?? ""
            }
            let plan = try Plan.parse(text)
            incoming = plan
            message = "预览：备份中有 \(plan.lessonCount) 门课程；现有数据有 \(store.plan.lessonCount) 门"
        } catch {
            message = error.localizedDescription
        }
    }
}

extension Plan: Identifiable {
    var id: String { activeTerm + "|" + String(lessonCount) }
}

enum BackupImportMode {
    case overwrite, merge, cancel
}

struct BackupConflictView: View {
    let plan: Plan
    let localTerms: Int
    let localLessons: Int
    let palette: HubPalette
    let onPick: (BackupImportMode) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text("备份冲突预览")
                .font(.system(size: 18, weight: .semibold))
                .foregroundColor(palette.fg)
            Text("本地 \(localTerms) 个学期 / \(localLessons) 门课程\n备份 \(plan.terms.count) 个学期 / \(plan.lessonCount) 门课程\n选择覆盖本地，或以学期名称合并（同名学期采用备份）。")
                .font(.system(size: 13))
                .foregroundColor(palette.secondary)
                .lineSpacing(4)
            Button("全部覆盖") { onPick(.overwrite) }
                .foregroundColor(palette.accent)
            Button("合并") { onPick(.merge) }
                .foregroundColor(palette.accent)
            Button("取消") { onPick(.cancel) }
                .foregroundColor(palette.secondary)
            Spacer()
        }
        .padding(20)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .background(palette.bg.ignoresSafeArea())
    }

}
