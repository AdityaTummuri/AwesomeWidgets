#!/usr/bin/env bash
# Compiles app-src/ (the widget engine, updater and music access) into AAWidgets/classes4.dex,
# which apktool packs into the APK as it is. build-apk.sh runs this first.
set -euo pipefail
cd "$(dirname "$0")/../.."

JAVA_BIN=/opt/homebrew/opt/openjdk/bin
SDK=${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}
ANDROID_JAR=$SDK/platforms/android-35/android.jar
D8=$SDK/build-tools/35.0.0/d8
for f in "$ANDROID_JAR" "$D8"; do
  [ -e "$f" ] || { echo "missing $f (install: sdkmanager 'platforms;android-35' 'build-tools;35.0.0')"; exit 1; }
done
export PATH="$JAVA_BIN:$PATH"

OUT=build/java
rm -rf "$OUT" AAWidgets/smali_classes4 AAWidgets/classes4.dex
mkdir -p "$OUT/classes" "$OUT/dex"
find app-src -name '*.java' > "$OUT/sources.txt"
"$JAVA_BIN/javac" -nowarn --release 11 -encoding UTF-8 -classpath "$ANDROID_JAR" -d "$OUT/classes" @"$OUT/sources.txt"
find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
"$D8" --release --min-api 23 --lib "$ANDROID_JAR" --output "$OUT/dex" @"$OUT/classes.txt"
# apktool packs a .dex file found in the project folder as-is
cp "$OUT/dex/classes.dex" AAWidgets/classes4.dex
echo "compiled $(wc -l < "$OUT/sources.txt" | tr -d ' ') sources into AAWidgets/classes4.dex"
