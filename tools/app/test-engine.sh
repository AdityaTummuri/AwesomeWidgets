#!/usr/bin/env bash
# Renders every widgets/*.kwgt with the app's engine (on your computer, using Java2D)
# next to KWGT's own preview, into build/engine-test/. Needs Java and Python 3 with Pillow.
set -euo pipefail
cd "$(dirname "$0")/../.."
J=/opt/homebrew/opt/openjdk/bin
OUT=build/engine-test
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/thumbs"
# KWGT stores its previews as WebP; Java can't read those, so convert them first
python3 - "$OUT/thumbs" <<'PY'
import io, sys, zipfile, glob, os
from PIL import Image
for f in glob.glob("widgets/*.kwgt"):
    b = zipfile.ZipFile(f).read("preset_thumb_portrait.jpg")
    Image.open(io.BytesIO(b)).convert("RGBA").save(os.path.join(sys.argv[1], os.path.basename(f)[:-5] + ".png"))
PY
"$J/javac" -nowarn -d "$OUT/classes" app-src/com/adityatummuri/awesomewidgets/kw/*.java tools/app/enginetest/*.java
"$J/java" -Djava.awt.headless=true -cp "$OUT/classes" Main widgets "$OUT/renders" "${1:-light}" "${2:-}"
echo "Open $OUT/renders/: left is the app, right is KWGT's preview."
