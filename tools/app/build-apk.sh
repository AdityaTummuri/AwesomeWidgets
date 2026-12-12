#!/bin/sh
# Builds the app from AAWidgets/ + app-src/ and signs it with keys/release.p12.
# Needs: Java, Python 3 with Pillow, and the Android SDK build tools (see build-java.sh).
# Output: dist/AwesomeWidgets-<version>.apk
set -e
cd "$(dirname "$0")/../.."

JAVA="${JAVA_HOME:+$JAVA_HOME/bin/}java"
[ -x /opt/homebrew/opt/openjdk/bin/java ] && JAVA=/opt/homebrew/opt/openjdk/bin/java
APKSIG=external/apksig-9.5.3.jar

[ -e keys/release.p12 ] || { echo "No keys/release.p12: run tools/app/make-release-key.sh first." >&2; exit 1; }

VERSION=$(sed -n 's/^  versionName: //p' AAWidgets/apktool.yml | tr -d "'\"" | cut -d' ' -f1)
mkdir -p build dist
OUT="dist/AwesomeWidgets-$VERSION.apk"

# widgets/*.kwgt -> app widgets, then compile app-src/ (engine, updater, music access)
python3 tools/app/gen-widgets.py
tools/app/build-java.sh
"$JAVA" -jar external/apktool.jar b AAWidgets -o build/unsigned.apk
"$JAVA" -cp "$APKSIG" tools/app/SignApk.java sign keys/release.p12 awesomewidgets build/unsigned.apk "$OUT"
rm -f build/unsigned.apk
echo
echo "Ready to upload: $OUT"
