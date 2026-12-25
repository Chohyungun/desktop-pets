#!/bin/bash
# 맥 앱(.app)을 만든다. 사용법: bash build-mac.sh corgi|cat [결과 폴더]
# Apple Silicon과 Intel 맥 모두에서 돌아가는 유니버설 앱이다.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
case "${1:-}" in
  corgi) NAME=Corgi; ID=local.corgi.walk ;;
  cat)   NAME=YellowCat; ID=local.yellowcat.walk ;;
  *) echo "사용법: bash build-mac.sh corgi|cat [결과 폴더]"; exit 1 ;;
esac
SRC="$ROOT/$1"; OUT="${2:-$ROOT/dist}"; APP="$OUT/$NAME.app"
xcrun --find swiftc >/dev/null 2>&1 || { echo "먼저 'xcode-select --install' 을 실행해 주세요."; exit 1; }
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
for arch in arm64 x86_64; do
  xcrun --sdk macosx swiftc -swift-version 5 -O -target "$arch-apple-macos12.0" "$SRC/main.swift" -o "$TMP/$arch" \
    -framework Cocoa -framework WebKit -framework ServiceManagement
done
rm -rf "$APP"; mkdir -p "$APP/Contents/MacOS" "$APP/Contents/Resources"
lipo -create "$TMP/arm64" "$TMP/x86_64" -output "$APP/Contents/MacOS/$NAME"
cp "$SRC/index.html" "$APP/Contents/Resources/"
SET="$TMP/icon.iconset"; mkdir "$SET"
for s in 16 32 128 256; do
  sips -z $s $s "$SRC/icon.png" --out "$SET/icon_${s}x${s}.png" >/dev/null
  sips -z $((s*2)) $((s*2)) "$SRC/icon.png" --out "$SET/icon_${s}x${s}@2x.png" >/dev/null
done
iconutil -c icns "$SET" -o "$APP/Contents/Resources/icon.icns"
cat > "$APP/Contents/Info.plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0"><dict>
<key>CFBundleExecutable</key><string>$NAME</string>
<key>CFBundleIdentifier</key><string>$ID</string>
<key>CFBundleName</key><string>$NAME</string>
<key>CFBundleIconFile</key><string>icon</string>
<key>CFBundlePackageType</key><string>APPL</string>
<key>CFBundleShortVersionString</key><string>1.0</string>
<key>LSMinimumSystemVersion</key><string>12.0</string>
<key>LSUIElement</key><true/>
<key>NSHighResolutionCapable</key><true/>
</dict></plist>
PLIST
codesign --force --sign - "$APP"
echo "완성: $APP"
