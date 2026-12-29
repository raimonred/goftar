#!/usr/bin/env bash
# Build libtinyasr_jni.so (arm64-v8a): JNI bridge in native/jni linked with
# the tinyasr Rust static library. The built .so is a binary and is NOT
# committed to this repository, so run this script once before building
# the app (the model assets come from scripts/fetch-assets.sh).
#   1. git clone https://github.com/dkaraush/tinyasr
#   2. rustup target add aarch64-linux-android
#      (configure the NDK linker in ~/.cargo/config.toml)
#   3. cd tinyasr && cargo build --release --features c-api \
#        --target aarch64-linux-android
#   4. LIBTINYASR=/path/to/tinyasr/target/aarch64-linux-android/release/libtinyasr.a \
#      ANDROID_NDK_HOME=/path/to/ndk JAVA_HOME=/path/to/jdk17 ./native/build-native.sh
# tinyasr: https://github.com/dkaraush/tinyasr (Apache-2.0)
# models:  https://huggingface.co/TelegramMessenger/TinyASR
set -euo pipefail
PROJECT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
NDK="${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME to your Android NDK}"
JAVA_HOME="${JAVA_HOME:?Set JAVA_HOME to a JDK 17 installation}"
CLANG="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android29-clang"
LIBTINYASR="${LIBTINYASR:?Set LIBTINYASR to libtinyasr.a built for aarch64-linux-android}"
mkdir -p "$PROJECT_DIR/app/src/main/jniLibs/arm64-v8a"
"$CLANG" -O2 -shared -fPIC \
  -I "$PROJECT_DIR/native/include" \
  -I "$JAVA_HOME/include" -I "$JAVA_HOME/include/linux" \
  "$PROJECT_DIR/native/jni/tinyasr_jni.c" \
  "$LIBTINYASR" \
  -o "$PROJECT_DIR/app/src/main/jniLibs/arm64-v8a/libtinyasr_jni.so" \
  -lm -ldl -llog
"$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip" \
  "$PROJECT_DIR/app/src/main/jniLibs/arm64-v8a/libtinyasr_jni.so"
echo "Built app/src/main/jniLibs/arm64-v8a/libtinyasr_jni.so"
