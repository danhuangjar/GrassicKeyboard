#!/bin/bash
echo "=== Compiling Grassic Keyboard ==="

PROJECT="$(cd "$(dirname "$0")" && pwd)"
ANDROID_JAR="$PROJECT/android-sdk/android.jar"
BUILD="$PROJECT/build"

rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/obj" "$BUILD/apk" "$BUILD/compiled_res"

aapt2 compile --dir "$PROJECT/res" -o "$BUILD/compiled_res/res.zip"
aapt2 link -I "$ANDROID_JAR" --manifest "$PROJECT/AndroidManifest.xml" --java "$BUILD/gen" -o "$BUILD/apk/app-unaligned.apk" "$BUILD/compiled_res/res.zip"
javac -source 1.8 -target 1.8 -bootclasspath "$ANDROID_JAR" -classpath "$ANDROID_JAR" -d "$BUILD/obj" "$BUILD/gen/dev/pages/grassic/grassickeyboard/R.java" "$PROJECT/src/dev/pages/grassic/grassickeyboard/GrassicInputMethodService.java"
java -cp "$PROJECT/r8.jar" com.android.tools.r8.D8 --lib "$ANDROID_JAR" --output "$BUILD" "$BUILD/obj/dev/pages/grassic/grassickeyboard/"*.class
cd "$BUILD" && zip -j apk/app-unaligned.apk classes.dex && cd "$PROJECT"
$HOME/Android/Sdk/build-tools/36.0.0/zipalign -v 4 "$BUILD/apk/app-unaligned.apk" "$BUILD/apk/app.apk"
$HOME/Android/Sdk/build-tools/36.0.0/apksigner sign --ks "$PROJECT/GrassicKeyboard.keystore" --ks-key-alias grassic --ks-pass pass:Grassic2013_RLN --key-pass pass:Grassic2013_RLN "$BUILD/apk/app.apk"

echo "=== Build Successful ==="
cp "$BUILD/apk/app.apk" "$PROJECT/Grassic-Keyboard-v0.1.0.apk"
