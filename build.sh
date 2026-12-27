#!/usr/bin/env bash
# 天天跳绳 Android 包：不依赖 Gradle，直接用 build-tools 出签名 APK
set -euo pipefail
cd "$(dirname "$0")"

: "${ANDROID_HOME:?请先 export ANDROID_HOME}"
: "${JAVA_HOME:?请先 export JAVA_HOME（JDK 17）}"

BT="$ANDROID_HOME/build-tools/34.0.0"
AJ="$ANDROID_HOME/platforms/android-34/android.jar"
KS="${KS:-keys/tttz.keystore}"
KSPASS="${KSPASS:-$(cat keys/pass.txt)}"
VER="${VER:-1.2.0}"
VC="${VC:-4}"
OUT="tttz-$VER.apk"

[ -x "$BT/aapt2" ] || { echo "缺 build-tools 34.0.0"; exit 1; }
[ -f "$AJ" ] || { echo "缺 platforms/android-34"; exit 1; }
[ -f "$KS" ] || { echo "缺签名库 $KS（自建：keytool -genkeypair -keystore keys/tttz.keystore -alias tttz -keyalg RSA -keysize 2048 -validity 12000）"; exit 1; }

cd android
rm -rf build gen && mkdir -p build/dex build/classes gen

echo "[1/6] aapt2 compile"
"$BT/aapt2" compile --dir res -o build/res.zip

echo "[2/6] aapt2 link"
"$BT/aapt2" link -o build/base.apk -I "$AJ" --manifest AndroidManifest.xml -A assets \
  --java gen --min-sdk-version 24 --target-sdk-version 34 --version-code "$VC" --version-name "$VER" build/res.zip

echo "[3/6] javac"
"$JAVA_HOME/bin/javac" --release 8 -nowarn -classpath "$AJ" -d build/classes \
  src/com/lxy/tttz/MainActivity.java gen/com/lxy/tttz/R.java

echo "[4/6] d8"
"$BT/d8" --lib "$AJ" --min-api 24 --output build/dex build/classes/com/lxy/tttz/*.class

echo "[5/6] 打包 dex + zipalign"
cp build/base.apk build/app-unsigned.apk
(cd build/dex && zip -q -X ../app-unsigned.apk classes.dex)
"$BT/zipalign" -f -p 4 build/app-unsigned.apk build/app-aligned.apk

echo "[6/6] apksigner"
"$BT/apksigner" sign --ks "../$KS" --ks-key-alias tttz --ks-pass pass:"$KSPASS" --key-pass pass:"$KSPASS" \
  --v1-signing-enabled true --v2-signing-enabled true --out "../$OUT" build/app-aligned.apk
"$BT/apksigner" verify "../$OUT"
echo "完成：$(cd .. && pwd)/$OUT"
