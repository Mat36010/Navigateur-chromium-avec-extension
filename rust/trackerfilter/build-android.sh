#!/usr/bin/env bash
# Build libtrackerfilter.so pour Android (arm64-v8a, armeabi-v7a, x86_64)
# Prerequis : Android NDK (ANDROID_NDK_HOME) + rustup targets android installés.
set -euo pipefail
cd "$(dirname "$0")"

NDK="${ANDROID_NDK_HOME:-/tmp/android/ndk/27.0.12077973}"
TC="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
OUT="../../app/src/rust/jniLibs"

if [ ! -d "$TC" ]; then
  echo "NDK introuvable : $NDK" >&2
  echo "Installe avec : sdkmanager \"ndk;27.0.12077973\"" >&2
  exit 1
fi

export PATH="$HOME/.cargo/bin:$PATH"
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$TC/aarch64-linux-android26-clang"
export CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_LINKER="$TC/armv7a-linux-androideabi26-clang"
export CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER="$TC/x86_64-linux-android26-clang"

mkdir -p "$OUT/arm64-v8a" "$OUT/armeabi-v7a" "$OUT/x86_64"

cargo build --release \
  --target aarch64-linux-android \
  --target armv7-linux-androideabi \
  --target x86_64-linux-android

cp target/aarch64-linux-android/release/libtrackerfilter.so "$OUT/arm64-v8a/"
cp target/armv7-linux-androideabi/release/libtrackerfilter.so "$OUT/armeabi-v7a/"
cp target/x86_64-linux-android/release/libtrackerfilter.so "$OUT/x86_64/"

ls -la "$OUT"/*/
