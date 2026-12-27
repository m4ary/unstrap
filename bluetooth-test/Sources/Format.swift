import CoreBluetooth
import Foundation

/// One advert as text, with the address the strap may carry in it left out.
struct Advert {
    let text: String

    init(name: String?, data: [String: Any]) {
        var parts = ["name \(name ?? "none")"]
        if let maker = data[CBAdvertisementDataManufacturerDataKey] as? Data { parts.append(Self.describe(maker)) }
        if let services = data[CBAdvertisementDataServiceUUIDsKey] as? [CBUUID] {
            parts.append("services \(services.map(\.uuidString).joined(separator: " "))")
        }
        if let extra = data[CBAdvertisementDataServiceDataKey] as? [CBUUID: Data] {
            for (uuid, value) in extra.sorted(by: { $0.key.uuidString < $1.key.uuidString }) {
                parts.append("service data \(uuid.uuidString) \(value.hex)")
            }
        }
        if let power = data[CBAdvertisementDataTxPowerLevelKey] as? NSNumber { parts.append("power \(power)") }
        if let open = data[CBAdvertisementDataIsConnectable] as? NSNumber { parts.append("connectable \(open.boolValue)") }
        text = parts.joined(separator: ", ")
    }

    /// Zepp's layout: company 0x0157, a 17 byte block, one skipped byte, then the 6 byte address. Of the address only
    /// the first and last byte are shown, enough to tell whether it is there.
    private static func describe(_ maker: Data) -> String {
        let bytes = [UInt8](maker)
        let zepp = bytes.count >= 26 && bytes[0] == 0x57 && bytes[1] == 0x01
        guard zepp else { return "maker data (\(bytes.count) bytes) \(maker.hex)" }
        let rest = bytes.count > 26 ? " then \(Data(bytes[26...]).hex)" : ""
        return "maker data (\(bytes.count) bytes) \(Data(bytes[0..<20]).hex)"
            + " address \(Data([bytes[20]]).hex) ** ** ** ** \(Data([bytes[25]]).hex)\(rest)"
    }
}

extension Data {
    var hex: String { map { String(format: "%02x", $0) }.joined(separator: " ") }

    var hexAndText: String {
        let readable = !isEmpty && allSatisfy { (0x20...0x7e).contains($0) || $0 == 0 }
        guard readable, let text = String(data: self, encoding: .ascii) else { return hex }
        return "\"\(text.trimmingCharacters(in: .controlCharacters))\""
    }
}

extension CBCharacteristicProperties {
    var words: String {
        let named: [(CBCharacteristicProperties, String)] = [
            (.read, "read"), (.write, "write"), (.writeWithoutResponse, "write without reply"), (.notify, "notify"),
            (.indicate, "indicate"), (.notifyEncryptionRequired, "notify needs pairing"),
            (.indicateEncryptionRequired, "indicate needs pairing"),
        ]
        return named.filter { contains($0.0) }.map(\.1).joined(separator: ", ")
    }
}

/// The same lines as on screen, in ~/Library/Logs/unstrap-bluetooth-test.log. Started again on each run.
final class LogFile {
    private let handle: FileHandle?
    private let started = Date()

    init() {
        let logs = FileManager.default.urls(for: .libraryDirectory, in: .userDomainMask)[0].appendingPathComponent("Logs")
        let file = logs.appendingPathComponent("unstrap-bluetooth-test.log")
        try? FileManager.default.createDirectory(at: logs, withIntermediateDirectories: true)
        FileManager.default.createFile(atPath: file.path, contents: nil)
        handle = try? FileHandle(forWritingTo: file)
    }

    func write(_ text: String) {
        let time = String(format: "%7.2f", Date().timeIntervalSince(started))
        handle?.write(Data("\(time) \(text)\n".utf8))
    }
}
