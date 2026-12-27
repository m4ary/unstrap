import StrapTest
import SwiftUI

@main
struct TestApp: App {
    @StateObject private var model = TestModel()
    @State private var key = ""

    var body: some Scene {
        WindowGroup("unstrap Bluetooth test") {
            VStack(alignment: .leading, spacing: 12) {
                Text(model.status).font(.title2).bold()
                HStack {
                    SecureField("The strap's key, 32 letters and digits", text: $key)
                        .onSubmit { model.start(key) }
                        .disabled(model.running)
                    if model.running {
                        Button("Stop") { model.stop() }
                    } else {
                        Button("Start") { model.start(key) }.disabled(!model.isKey(key))
                    }
                }
                Text("The key is used for this test only and isn't saved.").foregroundStyle(.secondary)
                ScrollView {
                    Text(model.lines.joined(separator: "\n"))
                        .font(.system(size: 12, design: .monospaced))
                        .textSelection(.enabled)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
                .defaultScrollAnchor(.bottom)
            }
            .padding()
            .frame(minWidth: 640, minHeight: 480)
        }
    }
}

/// The window's side of the Kotlin test. All of it runs on the main thread, as the test does.
final class TestModel: ObservableObject, StrapTestScreen {
    @Published private(set) var status = "Disconnect the strap in unstrap on your phone, then paste its key"
    @Published private(set) var lines: [String] = []
    @Published private(set) var running = false

    private let log = LogFile()
    private lazy var test = StrapTest(screen: self)

    func isKey(_ key: String) -> Bool { test.isKey(key: key) }

    func start(_ key: String) {
        guard !running, isKey(key) else { return }
        running = true
        test.start(key: key)
    }

    func stop() { test.stop() }

    func show(status: String) { self.status = status }

    func say(line: String) {
        lines.append(line)
        log.write(line)
    }

    func ended() {
        say(line: "== ended: \(status)")
        running = false
    }
}
