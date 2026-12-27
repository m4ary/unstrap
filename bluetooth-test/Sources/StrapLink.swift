import CoreBluetooth
import Foundation

/// Finds the strap, connects, lists what it offers and opens its channel, then disconnects and finds it again by its
/// saved ID. CoreBluetooth only, so the same file runs on an iPhone.
///
/// It never logs in and changes nothing on the strap. The one thing it writes is the channel version question (`01` on
/// 0x0016), which unstrap and Zepp send on every connect.
final class StrapLink: NSObject, ObservableObject {
    /// Names the Zepp app accepts for the Helio Strap, as in unstrap's BleScanner.kt.
    private static let names = ["Amazfit Helio Strap", "Stuttgart"]
    private static let service = CBUUID(string: "FEE0")
    private static let deviceInfo = CBUUID(string: "180A")
    private static let channelOut = CBUUID(string: "00000016-0000-3512-2118-0009AF100700")
    private static let channelIn = CBUUID(string: "00000017-0000-3512-2118-0009AF100700")
    private static let savedID = "strapID"

    /// Adverts vary (some carry the name, some the manufacturer data), so listen this long before connecting.
    private static let listenSeconds = 8.0

    private enum Step { case scan, firstVisit, secondVisit, done }

    @Published private(set) var status = "Starting"
    @Published private(set) var lines: [String] = []

    private let log = LogFile()
    private var central: CBCentralManager!
    private var strap: CBPeripheral?
    private var step = Step.scan
    private var others = Set<UUID>()
    private var adverts = Set<String>()
    private var toDiscover = 0
    private var connectStarted = Date()
    private var versionAsked = false

    override init() {
        super.init()
        central = CBCentralManager(delegate: self, queue: .main)
    }

    private func say(_ text: String) {
        lines.append(text)
        log.write(text)
    }

    private func show(_ text: String) {
        status = text
        say("== \(text)")
    }

    private func after(_ seconds: Double, _ work: @escaping () -> Void) {
        DispatchQueue.main.asyncAfter(deadline: .now() + seconds, execute: work)
    }

    // MARK: Finding it

    private func scan() {
        let linked = central.retrieveConnectedPeripherals(withServices: [Self.service, Self.deviceInfo])
        if let known = linked.first(where: { Self.isStrap($0.name) }) {
            say("This Mac already holds a link to the strap")
            strap = known
            connect()
            return
        }
        show("Looking for the strap")
        // By service, because that is the only search iOS runs for an app in the background.
        central.scanForPeripherals(withServices: [Self.service], options: [CBCentralManagerScanOptionAllowDuplicatesKey: true])
        tick()
    }

    private func tick() {
        after(15) { [weak self] in
            guard let self, self.step == .scan, self.strap == nil else { return }
            self.say("Not seen yet, \(self.others.count) other devices with its service around")
            self.tick()
        }
    }

    private static func isStrap(_ name: String?) -> Bool {
        guard let name else { return false }
        return names.contains { name.hasPrefix($0) }
    }

    private func connect() {
        guard let strap else { return }
        central.stopScan()
        step = .firstVisit
        show("Connecting")
        connectStarted = Date()
        central.connect(strap)
    }

    /// What an iPhone app does after a restart: no scan, only the ID it saved.
    private func reconnect() {
        guard let text = UserDefaults.standard.string(forKey: Self.savedID), let id = UUID(uuidString: text),
              let known = central.retrievePeripherals(withIdentifiers: [id]).first
        else { return finish("The saved ID wasn't known any more") }
        strap = known
        known.delegate = self
        step = .secondVisit
        show("Connecting again by the saved ID")
        connectStarted = Date()
        central.connect(known)
    }

    private func finish(_ text: String) {
        step = .done
        show(text)
        if let strap, strap.state != .disconnected { central.cancelPeripheralConnection(strap) }
    }

    // MARK: After the services are in

    private func openChannel(_ peripheral: CBPeripheral) {
        let all = peripheral.services?.flatMap { $0.characteristics ?? [] } ?? []
        say("Longest write: \(peripheral.maximumWriteValueLength(for: .withoutResponse)) bytes without a reply, "
            + "\(peripheral.maximumWriteValueLength(for: .withResponse)) with one")
        for info in all where info.service?.uuid == Self.deviceInfo && info.properties.contains(.read) {
            peripheral.readValue(for: info)
        }
        guard let out = all.first(where: { $0.uuid == Self.channelOut }),
              let back = all.first(where: { $0.uuid == Self.channelIn })
        else { return finish("The strap's channel (0x0016 and 0x0017) is missing") }
        peripheral.setNotifyValue(true, for: back)
        peripheral.setNotifyValue(true, for: out)
        after(10) { [weak self] in
            guard let self, self.step == .firstVisit else { return }
            self.finish("The strap didn't answer on its channel")
        }
    }
}

extension StrapLink: CBCentralManagerDelegate {
    func centralManagerDidUpdateState(_ central: CBCentralManager) {
        switch central.state {
        case .poweredOn: if step == .scan { scan() }
        case .unauthorized: show("Bluetooth isn't allowed for this app")
        case .poweredOff: show("Bluetooth is off")
        default: say("Bluetooth state \(central.state.rawValue)")
        }
    }

    func centralManager(_ central: CBCentralManager, didDiscover peripheral: CBPeripheral,
                        advertisementData data: [String: Any], rssi: NSNumber) {
        let advertName = data[CBAdvertisementDataLocalNameKey] as? String
        guard Self.isStrap(advertName) || Self.isStrap(peripheral.name) else {
            // Other people's devices are counted and never written down.
            others.insert(peripheral.identifier)
            return
        }
        let advert = Advert(name: advertName, data: data)
        if adverts.insert(advert.text).inserted { say("Advert at \(rssi) dBm: \(advert.text)") }
        guard strap == nil else { return }
        strap = peripheral
        peripheral.delegate = self
        show("Found the strap")
        after(Self.listenSeconds) { [weak self] in self?.connect() }
    }

    func centralManager(_ central: CBCentralManager, didConnect peripheral: CBPeripheral) {
        let ms = Int(Date().timeIntervalSince(connectStarted) * 1000)
        show("Connected in \(ms) ms")
        peripheral.delegate = self
        UserDefaults.standard.set(peripheral.identifier.uuidString, forKey: Self.savedID)
        if step == .secondVisit { return finish("Done: found, connected, and connected again by the saved ID") }
        versionAsked = false
        peripheral.discoverServices(nil)
    }

    func centralManager(_ central: CBCentralManager, didFailToConnect peripheral: CBPeripheral, error: Error?) {
        finish("Couldn't connect: \(error?.localizedDescription ?? "no reason given")")
    }

    func centralManager(_ central: CBCentralManager, didDisconnectPeripheral peripheral: CBPeripheral, error: Error?) {
        say("Disconnected: \(error?.localizedDescription ?? "by us")")
        if step == .firstVisit {
            if error == nil { after(3) { [weak self] in self?.reconnect() } } else { finish("The strap ended the link") }
        }
    }
}

extension StrapLink: CBPeripheralDelegate {
    func peripheral(_ peripheral: CBPeripheral, didDiscoverServices error: Error?) {
        if let error { return finish("Couldn't list the services: \(error.localizedDescription)") }
        let services = peripheral.services ?? []
        toDiscover = services.count
        if services.isEmpty { return finish("The strap listed no services") }
        services.forEach { peripheral.discoverCharacteristics(nil, for: $0) }
    }

    func peripheral(_ peripheral: CBPeripheral, didDiscoverCharacteristicsFor service: CBService, error: Error?) {
        say("Service \(service.uuid.uuidString)")
        for item in service.characteristics ?? [] { say("  \(item.uuid.uuidString) \(item.properties.words)") }
        if let error { say("  \(error.localizedDescription)") }
        toDiscover -= 1
        if toDiscover == 0 { openChannel(peripheral) }
    }

    func peripheral(_ peripheral: CBPeripheral, didUpdateNotificationStateFor item: CBCharacteristic, error: Error?) {
        if let error { return say("Couldn't listen on \(item.uuid.uuidString): \(error.localizedDescription)") }
        guard item.uuid == Self.channelOut, item.isNotifying, !versionAsked else { return }
        versionAsked = true
        say("Asking for the channel version")
        peripheral.writeValue(Data([0x01]), for: item, type: .withoutResponse)
    }

    func peripheral(_ peripheral: CBPeripheral, didUpdateValueFor item: CBCharacteristic, error: Error?) {
        if let error { return say("\(item.uuid.uuidString): \(error.localizedDescription)") }
        let value = item.value ?? Data()
        if item.service?.uuid == Self.deviceInfo {
            // The serial number and the system ID (which holds the strap's address) name the owner's strap, so only
            // their length is written down.
            let isPrivate = [CBUUID(string: "2A25"), CBUUID(string: "2A23")].contains(item.uuid)
            return say("Info \(item.uuid.uuidString): \(isPrivate ? "\(value.count) bytes" : value.hexAndText)")
        }
        say("\(item.uuid.uuidString) says \(value.hex)")
        guard step == .firstVisit, item.uuid == Self.channelOut, value.first == 0x02, value.count > 1 else { return }
        show("The channel is open, version \(value[value.startIndex + 1])")
        // Leave time for the device info reads, then drop the link and come back.
        after(3) { [weak self] in
            guard let self, self.step == .firstVisit, let strap = self.strap else { return }
            self.central.cancelPeripheralConnection(strap)
        }
    }
}
