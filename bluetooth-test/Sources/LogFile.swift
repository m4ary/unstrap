import Foundation

/// The same lines as on screen, in ~/Library/Logs/unstrap-bluetooth-test.log. Started again on each launch.
final class LogFile {
    private let handle: FileHandle?
    private let started = Date()

    init() {
        let logs = FileManager.default.urls(for: .libraryDirectory, in: .userDomainMask)[0].appendingPathComponent("Logs")
        let file = logs.appendingPathComponent("unstrap-bluetooth-test.log")
        try? FileManager.default.createDirectory(at: logs, withIntermediateDirectories: true)
        // It holds the strap's readings, so nobody else on this Mac may read it.
        FileManager.default.createFile(atPath: file.path, contents: nil, attributes: [.posixPermissions: 0o600])
        handle = try? FileHandle(forWritingTo: file)
    }

    func write(_ text: String) {
        let time = String(format: "%7.2f", Date().timeIntervalSince(started))
        handle?.write(Data("\(time) \(text)\n".utf8))
    }
}
