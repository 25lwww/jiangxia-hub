import SwiftUI

enum JwxtDataMode: String, Identifiable {
    case grades, exams
    var id: String { rawValue }
    var title: String { self == .exams ? "考试安排" : "成绩查询" }
}

struct JwxtDataView: View {
    @EnvironmentObject var store: PlanStore
    @Environment(\.colorScheme) private var scheme
    let mode: JwxtDataMode
    @Environment(\.presentationMode) private var presentation

    @State private var loading = false
    @State private var message = ""
    @State private var grades: [JwxtApiIOS.Grade] = []
    @State private var exams: [JwxtApiIOS.Exam] = []
    @State private var term: Term = PlanStore.shared.plan.currentTerm()

    var body: some View {
        let palette = HubPalette.resolve(theme: store.plan.theme, scheme: scheme)
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Button("返回") { presentation.wrappedValue.dismiss() }
                        .font(.system(size: 15))
                        .foregroundColor(palette.accent)
                    Spacer()
                    Text(mode.title)
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundColor(palette.fg)
                    Spacer()
                    Button("刷新") { load() }
                        .font(.system(size: 15))
                        .foregroundColor(palette.accent)
                        .disabled(loading)
                }
                Text("\(term.title) · 数据来自正方教务")
                    .font(.system(size: 11))
                    .foregroundColor(palette.secondary)
                if loading {
                    ProgressView().frame(maxWidth: .infinity)
                }
                if !message.isEmpty {
                    Text(message)
                        .font(.system(size: 12))
                        .foregroundColor(message.contains("失败") || message.contains("失效") ? Color(hex: 0xD64545) : palette.secondary)
                }
                if mode == .grades {
                    ForEach(grades) { g in gradeCard(g, palette: palette) }
                } else {
                    ForEach(exams) { e in examCard(e, palette: palette) }
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
        }
        .background(palette.bg.ignoresSafeArea())
        .onAppear { term = store.plan.currentTerm(); load() }
    }

    private func gradeCard(_ g: JwxtApiIOS.Grade, palette: HubPalette) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(alignment: .top) {
                Text(g.title)
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(palette.fg)
                Spacer()
                Text(g.score.isEmpty ? "--" : g.score)
                    .font(.system(size: 20, weight: .bold))
                    .foregroundColor(palette.accent)
            }
            let meta = ["学分 \(g.credit.isEmpty ? "--" : g.credit)",
                        "绩点 \(g.gpa.isEmpty ? "--" : g.gpa)",
                        g.teacher.isEmpty ? "" : "教师 \(g.teacher)", g.time]
                .filter { !$0.isEmpty }.joined(separator: " · ")
            if !meta.isEmpty {
                Text(meta).font(.system(size: 11)).foregroundColor(palette.secondary)
            }
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(palette.surface)
        .cornerRadius(14)
    }

    private func examCard(_ e: JwxtApiIOS.Exam, palette: HubPalette) -> some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(e.title)
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(palette.fg)
            if !e.time.isEmpty {
                Text("时间：\(e.time)").font(.system(size: 12)).foregroundColor(palette.fg)
            }
            let place = [e.location.isEmpty ? "" : "地点 \(e.location)", e.seat.isEmpty ? "" : "座位 \(e.seat)"]
                .filter { !$0.isEmpty }.joined(separator: " · ")
            if !place.isEmpty { Text(place).font(.system(size: 12)).foregroundColor(palette.fg) }
            let meta = [e.examName, e.teacher.isEmpty ? "" : "教师 \(e.teacher)", e.note]
                .filter { !$0.isEmpty }.joined(separator: " · ")
            if !meta.isEmpty { Text(meta).font(.system(size: 11)).foregroundColor(palette.secondary) }
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(palette.surface)
        .cornerRadius(14)
    }

    private func load() {
        guard !loading else { return }
        loading = true
        message = "正在查询…"
        let t = term
        let done: (Result<[JwxtApiIOS.Grade], JwxtApiIOS.ApiError>) -> Void = { result in
            loading = false
            switch result {
            case .success(let list): grades = list; message = list.isEmpty ? "暂无成绩" : ""
            case .failure(.expired): message = "教务登录已失效，自动登录未成功，请先在教务系统重新登录"
            case .failure(.message(let msg)): message = "查询失败：\(msg)"
            }
        }
        let doneExam: (Result<[JwxtApiIOS.Exam], JwxtApiIOS.ApiError>) -> Void = { result in
            loading = false
            switch result {
            case .success(let list): exams = list; message = list.isEmpty ? "暂无考试安排" : ""
            case .failure(.expired): message = "教务登录已失效，自动登录未成功，请先在教务系统重新登录"
            case .failure(.message(let msg)): message = "查询失败：\(msg)"
            }
        }
        if mode == .exams { JwxtApiIOS.fetchExams(term: t, completion: doneExam) }
        else { JwxtApiIOS.fetchGrades(term: t, completion: done) }
    }
}
