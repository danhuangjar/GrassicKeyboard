#!/bin/bash
echo "=== Compiling Grassic Keyboard ==="

PROJECT="$(cd "$(dirname "$0")" && pwd)"
ANDROID_JAR="$PROJECT/android-sdk/android.jar"
BUILD="$PROJECT/build"

# 签名口令从环境变量读取，绝不再写死进脚本（历史明文口令请视为已泄露并轮换）。
# 可先 `source keystore.env` 或手动 export GRASSIC_KS_PASS / GRASSIC_KEY_PASS。
if [ -z "${GRASSIC_KS_PASS:-}" ] || [ -z "${GRASSIC_KEY_PASS:-}" ]; then
    echo "错误：未设置签名口令。请先 export GRASSIC_KS_PASS 和 GRASSIC_KEY_PASS" >&2
    echo "（可手动 export GRASSIC_KS_PASS / GRASSIC_KEY_PASS，或自建被 gitignore 的 keystore.env 后 source）" >&2
    exit 1
fi

rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/obj" "$BUILD/apk" "$BUILD/compiled_res"

aapt2 compile --dir "$PROJECT/res" -o "$BUILD/compiled_res/res.zip"
aapt2 link -I "$ANDROID_JAR" --manifest "$PROJECT/AndroidManifest.xml" --java "$BUILD/gen" -o "$BUILD/apk/app-unaligned.apk" "$BUILD/compiled_res/res.zip"
javac -source 1.8 -target 1.8 -bootclasspath "$ANDROID_JAR" -classpath "$ANDROID_JAR" -d "$BUILD/obj" "$BUILD/gen/dev/pages/grassic/grassickeyboard/R.java" "$PROJECT/src/dev/pages/grassic/grassickeyboard/GrassicInputMethodService.java"
java -cp "$PROJECT/r8.jar" com.android.tools.r8.D8 --lib "$ANDROID_JAR" --output "$BUILD" "$BUILD/obj/dev/pages/grassic/grassickeyboard/"*.class
cd "$BUILD" && zip -j apk/app-unaligned.apk classes.dex && cd "$PROJECT"
$HOME/Android/Sdk/build-tools/36.0.0/zipalign -v 4 "$BUILD/apk/app-unaligned.apk" "$BUILD/apk/app.apk"
$HOME/Android/Sdk/build-tools/36.0.0/apksigner sign --ks "$PROJECT/GrassicKeyboard.keystore" --ks-key-alias grassic --ks-pass env:GRASSIC_KS_PASS --key-pass env:GRASSIC_KEY_PASS "$BUILD/apk/app.apk"

# 产物名从 AndroidManifest 的 versionName 读取，避免与实际版本脱节
VERSION="$(grep -o 'android:versionName="[^"]*"' "$PROJECT/AndroidManifest.xml" | sed 's/.*"\(.*\)"/\1/')"
OUT="$PROJECT/Grassic-Keyboard-v${VERSION}.apk"

echo "=== Build Successful ==="
cp "$BUILD/apk/app.apk" "$OUT"
echo "输出：$OUT"
