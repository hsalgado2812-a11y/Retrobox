#!/bin/sh
# Compila y firma RetroBox-Lite.apk en Ubuntu sin Android Studio ni Gradle.
# Requiere: apt-get update && apt-get install -y aapt apksigner zipalign dalvik-exchange android-sdk-platform-23
set -eu
cd "$(dirname "$0")"
JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf out && mkdir -p out/gen out/classes out/test
javac -d out/test src/co/retrobox/lite/core/*.java test/CoreTest.java
java -cp out/test CoreTest
aapt package -f -m -J out/gen -M AndroidManifest.xml -S res -I "$JAR"
javac -source 7 -target 7 -encoding UTF-8 -bootclasspath "$JAR" -d out/classes \
    $(find src out/gen -name '*.java')
dalvik-exchange --dex --output=out/classes.dex out/classes
aapt package -f -M AndroidManifest.xml -S res -I "$JAR" -F out/unsigned.apk
(cd out && aapt add unsigned.apk classes.dex)
zipalign -f 4 out/unsigned.apk out/aligned.apk
[ -f retrobox.keystore ] || keytool -genkeypair -keystore retrobox.keystore -alias retrobox -keyalg RSA \
    -keysize 2048 -validity 10000 -storepass retrobox -keypass retrobox -dname "CN=RetroBox Lite"
apksigner sign --ks retrobox.keystore --ks-pass pass:retrobox --out RetroBox-Lite.apk out/aligned.apk
apksigner verify --verbose --print-certs RetroBox-Lite.apk
aapt dump badging RetroBox-Lite.apk
