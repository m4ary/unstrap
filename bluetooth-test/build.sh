#!/bin/sh
# Builds the Mac test app into build/, signed for this Mac only. Open it with the strap free (not linked to a phone).
# It logs to ~/Library/Logs/unstrap-bluetooth-test.log.
set -e
cd "$(dirname "$0")"
app="build/unstrap Bluetooth test.app"
rm -rf "$app"
mkdir -p "$app/Contents/MacOS"
cp Info.plist "$app/Contents/Info.plist"
swiftc -O -swift-version 5 -warnings-as-errors -parse-as-library -target arm64-apple-macos14.0 \
    -o "$app/Contents/MacOS/BluetoothTest" Sources/*.swift
codesign --force --sign - "$app"
echo "Built $app"
