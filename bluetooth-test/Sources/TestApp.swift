import SwiftUI

@main
struct TestApp: App {
    @StateObject private var link = StrapLink()

    var body: some Scene {
        WindowGroup("unstrap Bluetooth test") {
            VStack(alignment: .leading, spacing: 12) {
                Text(link.status).font(.title2).bold()
                ScrollView {
                    Text(link.lines.joined(separator: "\n"))
                        .font(.system(size: 12, design: .monospaced))
                        .textSelection(.enabled)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
            }
            .padding()
            .frame(minWidth: 560, minHeight: 420)
        }
    }
}
