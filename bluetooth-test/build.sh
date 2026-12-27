#!/bin/sh
# Builds the Mac test app into build/, signed for this Mac only: the shared strap code with a small window around it.
# Open it with the strap free (not linked to a phone). It logs to ~/Library/Logs/unstrap-bluetooth-test.log.
set -e
cd "$(dirname "$0")"
(cd .. && ${GRADLE:-./gradlew} :bluetooth-test:linkReleaseFrameworkMacosArm64)
app="build/unstrap Bluetooth test.app"
rm -rf "$app"
mkdir -p "$app/Contents/MacOS"
cp Info.plist "$app/Contents/Info.plist"
swiftc -O -swift-version 5 -warnings-as-errors -parse-as-library -target arm64-apple-macos14.0 \
    -F build/bin/macosArm64/releaseFramework -framework StrapTest -framework CoreBluetooth -framework Security -lz -lc++ \
    -o "$app/Contents/MacOS/BluetoothTest" Sources/*.swift
codesign --force --sign - "$app"
echo "Built $app"
