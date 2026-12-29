#!/usr/bin/env bash
# Downloads the speech model + VAD assets into app/src/main/assets/.
#
# These binary files are intentionally NOT committed to this repository.
# Both files come from the official TelegramMessenger/TinyASR model repo on
# Hugging Face (Apache License 2.0):
#   https://huggingface.co/TelegramMessenger/TinyASR
#     models/en-fa.tzf.gz        English+Persian INT4 recognition pack (~30 MB)
#     models/silero_vad.onnx.gz  Silero VAD (MIT), as bundled by TinyASR
#
# Each download is verified against a pinned SHA-256 (the exact files this
# app version was built and tested with). If a file already exists with the
# correct hash, it is kept and nothing is downloaded.
#
# Usage: ./scripts/fetch-assets.sh
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
ASSETS_DIR="$PROJECT_DIR/app/src/main/assets"
BASE_URL="https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models"
mkdir -p "$ASSETS_DIR"

sha256_of() {
  if command -v sha256sum >/dev/null 2>&1; then
    sha256sum "$1" | awk '{print $1}'
  elif command -v shasum >/dev/null 2>&1; then
    shasum -a 256 "$1" | awk '{print $1}'
  else
    echo "error: need sha256sum or shasum to verify downloads" >&2
    exit 1
  fi
}

fetch() {
  local name="$1" expected="$2"
  local dest="$ASSETS_DIR/$name"
  if [ -f "$dest" ] && [ "$(sha256_of "$dest")" = "$expected" ]; then
    echo "OK (already present): app/src/main/assets/$name"
    return
  fi
  echo "Downloading $name from $BASE_URL/$name"
  local tmp="$dest.tmp"
  rm -f "$tmp"
  if command -v curl >/dev/null 2>&1; then
    curl -fL --retry 3 -o "$tmp" "$BASE_URL/$name"
  elif command -v wget >/dev/null 2>&1; then
    wget -O "$tmp" "$BASE_URL/$name"
  else
    echo "error: need curl or wget to download assets" >&2
    exit 1
  fi
  local actual
  actual="$(sha256_of "$tmp")"
  if [ "$actual" != "$expected" ]; then
    rm -f "$tmp"
    echo "error: SHA-256 mismatch for $name" >&2
    echo "  expected: $expected" >&2
    echo "  got:      $actual" >&2
    echo "The upstream file may have changed; not installing it." >&2
    exit 1
  fi
  mv "$tmp" "$dest"
  echo "OK: app/src/main/assets/$name"
}

fetch "en-fa.tzf.gz" \
  "026ec5da9f9eede7619f2c18e1fe2766a389dd6368f998572d2edc7cb9e36411"
fetch "silero_vad.onnx.gz" \
  "4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13"

echo "Assets ready in app/src/main/assets/"
echo "Note: the native library (libtinyasr_jni.so) is also not committed;"
echo "build it with native/build-native.sh (Rust + Android NDK) before building."
