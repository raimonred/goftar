#!/usr/bin/env bash
# Builds a debug APK without Gradle, using the Android SDK build-tools directly.
# Useful where Gradle cannot download dependencies. A standard Gradle project
# is also included (settings.gradle.kts / app/build.gradle.kts).
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
TOOLS_DIR="${TOOLS_DIR:-$PROJECT_DIR/../../tools}"
export JAVA_HOME="${JAVA_HOME:-$TOOLS_DIR/jdk17}"
export PATH="$JAVA_HOME/bin:$PATH"
ANDROID_HOME="${ANDROID_HOME:-$TOOLS_DIR/android-sdk}"
KOTLINC="${KOTLINC:-$TOOLS_DIR/kotlinc/bin/kotlinc}"
BUILD_TOOLS="$ANDROID_HOME/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_HOME/platforms/android-34/android.jar"
OUT_DIR="$PROJECT_DIR/build/manual"
mkdir -p "$OUT_DIR"

echo "==> Compiling resources"
"$BUILD_TOOLS/aapt2" compile --dir "$PROJECT_DIR/app/src/main/res" -o "$OUT_DIR/compiled.zip"

echo "==> Linking APK"
"$BUILD_TOOLS/aapt2" link \
  -o "$OUT_DIR/unsigned.apk" \
  -I "$ANDROID_JAR" \
  --manifest "$PROJECT_DIR/app/src/main/AndroidManifest.xml" \
  --min-sdk-version 29 \
  --target-sdk-version 34 \
  --version-code 15 \
  --version-name 1.3 \
  "$OUT_DIR/compiled.zip"

echo "==> Compiling Java (bundled JAAD AAC decoder, public domain)"
mkdir -p "$OUT_DIR/java-classes"
find "$PROJECT_DIR/app/src/main/java/net" -name '*.java' > "$OUT_DIR/java-sources.txt"
"$JAVA_HOME/bin/javac" -nowarn -source 17 -target 17 \
  -d "$OUT_DIR/java-classes" @"$OUT_DIR/java-sources.txt"
"$JAVA_HOME/bin/jar" --create --file "$OUT_DIR/jaad.jar" -C "$OUT_DIR/java-classes" .

echo "==> Compiling Kotlin"
"$KOTLINC" \
  -classpath "$ANDROID_JAR:$OUT_DIR/jaad.jar" \
  -jvm-target 17 \
  -include-runtime \
  -d "$OUT_DIR/classes.jar" \
  "$PROJECT_DIR"/app/src/main/java/ir/ammar/goftar/*.kt

echo "==> Dexing"
mkdir -p "$OUT_DIR/dex"
"$BUILD_TOOLS/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$OUT_DIR/dex" "$OUT_DIR/classes.jar" "$OUT_DIR/jaad.jar"

echo "==> Packaging"
python3 - "$OUT_DIR/unsigned.apk" "$OUT_DIR/dex/classes.dex" "$PROJECT_DIR" <<'PY'
import sys, zipfile, os
apk, dex, project = sys.argv[1], sys.argv[2], sys.argv[3]
with zipfile.ZipFile(apk, "a", zipfile.ZIP_DEFLATED) as z:
    z.write(dex, "classes.dex")
# Native library + model assets stored uncompressed (already compressed / mmap-friendly).
with zipfile.ZipFile(apk, "a", zipfile.ZIP_STORED) as z:
    z.write(os.path.join(project, "app/src/main/jniLibs/arm64-v8a/libtinyasr_jni.so"),
            "lib/arm64-v8a/libtinyasr_jni.so")
    for name in ("en-fa.tzf.gz", "silero_vad.onnx.gz"):
        z.write(os.path.join(project, "app/src/main/assets", name), "assets/" + name)
PY

"$BUILD_TOOLS/zipalign" -f -p 4 "$OUT_DIR/unsigned.apk" "$OUT_DIR/aligned.apk"

KEYSTORE="$OUT_DIR/debug.keystore"
if [ ! -f "$KEYSTORE" ]; then
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore "$KEYSTORE" -storepass android \
    -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US"
fi

echo "==> Signing (debug)"
"$BUILD_TOOLS/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android \
  --out "$OUT_DIR/goftar-v1.0.apk" "$OUT_DIR/aligned.apk"
"$BUILD_TOOLS/apksigner" verify "$OUT_DIR/goftar-v1.0.apk"
echo "APK: $OUT_DIR/goftar-v1.0.apk"
