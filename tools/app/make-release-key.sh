#!/bin/sh
# Creates your private release key: keys/release.p12 (password protected).
# Run it once, in your own terminal. Back the file and the password up somewhere safe:
# without them you can never ship an update to the app again.
set -e
cd "$(dirname "$0")/../.."

KEYTOOL="${JAVA_HOME:+$JAVA_HOME/bin/}keytool"
[ -x /opt/homebrew/opt/openjdk/bin/keytool ] && KEYTOOL=/opt/homebrew/opt/openjdk/bin/keytool

if [ -e keys/release.p12 ]; then
  echo "keys/release.p12 already exists. Refusing to overwrite it." >&2
  exit 1
fi
mkdir -p keys

"$KEYTOOL" -genkeypair \
  -keystore keys/release.p12 -storetype PKCS12 \
  -alias awesomewidgets \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=AdityaTummuri, O=AwesomeWidgets"

chmod 600 keys/release.p12
echo
echo "Created keys/release.p12 (ignored by git). Back it up together with its password."
