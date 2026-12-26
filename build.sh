#!/bin/bash
set -e
export JAVA_HOME=$HOME/workspace/android-tools/jdk17
export PATH=$JAVA_HOME/bin:$PATH
SDK=$HOME/workspace/android-tools/sdk
BT=$SDK/build-tools/34.0.0
AJ=$SDK/platforms/android-34/android.jar
cd "$(dirname "$0")"
rm -rf build && mkdir -p build/classes build/apk
javac -encoding UTF-8 -source 8 -target 8 -classpath "$AJ" -d build/classes $(find src -name '*.java')
$BT/d8 --lib "$AJ" --output build/apk $(find build/classes -name '*.class')
RES_ARG=""
if [ -d res ]; then
  $BT/aapt2 compile --dir res -o build/res.zip
  RES_ARG="build/res.zip"
fi
$BT/aapt2 link -o build/app-unsigned.apk -I "$AJ" --manifest AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 34 $RES_ARG build/apk/classes.dex 2>/dev/null || {
  # aapt2 link with dex: use zip merge instead
  $BT/aapt2 link -o build/base.apk -I "$AJ" --manifest AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 34 $RES_ARG
  cd build && zip -q base.apk -j apk/classes.dex && cd ..
  cp build/base.apk build/app-unsigned.apk
}
# ensure dex inside
if ! unzip -l build/app-unsigned.apk | grep -q classes.dex; then
  (cd build/apk && zip -q ../app-unsigned.apk classes.dex)
fi
$BT/zipalign -f 4 build/app-unsigned.apk build/app-aligned.apk
if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -alias debug -keyalg RSA -keysize 2048 -validity 10000 -storepass android -keypass android -dname "CN=Debug,O=NovelReader,C=JP"
fi
$BT/apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android --out NovelReader.apk build/app-aligned.apk
$BT/apksigner verify --print-certs NovelReader.apk | head -3
ls -lh NovelReader.apk
