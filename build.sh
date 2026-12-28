#!/usr/bin/env bash
# Builds build/unreel.apk with the Android SDK tools only. Run from Git Bash.
# Signs with the debug key, or with your own: UNREEL_KEYSTORE=file.jks UNREEL_KEYSTORE_PASS_FILE=file.pass bash build.sh
set -euo pipefail
cd "$(dirname "$0")"
SDK="$(cygpath -m "${ANDROID_HOME:-$LOCALAPPDATA/Android/Sdk}")"
BT="$SDK/build-tools/36.0.0"
JAR="$SDK/platforms/android-36/android.jar"
SRC=io/github/hugolevacher/unreel
rm -rf build && mkdir -p build/classes
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml --java build/gen -o build/app.apk build/res.zip
javac --release 11 -Xlint:-options -cp "$JAR" -d build/classes src/$SRC/*.java build/gen/$SRC/R.java
"$BT/d8.bat" --release --min-api 34 --lib "$JAR" --output build build/classes/$SRC/*.class
(cd build && jar uf app.apk classes.dex)
"$BT/zipalign" -f 4 build/app.apk build/unreel.apk
if [ -n "${UNREEL_KEYSTORE:-}" ]; then
  "$BT/apksigner.bat" sign --ks "$UNREEL_KEYSTORE" --ks-pass "file:$UNREEL_KEYSTORE_PASS_FILE" build/unreel.apk
else
  "$BT/apksigner.bat" sign --ks "$(cygpath -m ~/.android/debug.keystore)" --ks-pass pass:android build/unreel.apk
fi
echo "Built build/unreel.apk"
