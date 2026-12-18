#!/usr/bin/env bash
set -euo pipefail

# Joy Browser — Rust Hybrid Engine Android Build Script (JB-RUST-CORE-001)
# Builds libjoy_core.so for Android ABIs using cargo-ndk and verifies quality gates.

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
JNI_LIBS_DIR="${ROOT_DIR}/app/src/main/jniLibs"

cd "${SCRIPT_DIR}"

echo "==> [1/5] Checking Rust formatting..."
cargo fmt --all -- --check

echo "==> [2/5] Running Rust workspace unit tests..."
cargo test --workspace

echo "==> [3/5] Running Clippy strict lints..."
cargo clippy --workspace --all-targets -- -D warnings

if command -v cargo-audit >/dev/null 2>&1; then
  echo "==> [4/5] Running cargo-audit vulnerability scan..."
  cargo audit || true
else
  echo "==> [4/5] Skipping cargo-audit (not installed)"
fi

if ! command -v cargo-ndk >/dev/null 2>&1; then
  echo "ERROR: cargo-ndk is required to cross-compile Android .so libraries."
  echo "Install via: cargo install cargo-ndk"
  echo "And ensure Android targets are added:"
  echo "  rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android"
  exit 1
fi

echo "==> [5/5] Cross-compiling libjoy_core.so into ${JNI_LIBS_DIR}..."
mkdir -p "${JNI_LIBS_DIR}"
cargo ndk \
  -t arm64-v8a \
  -t armeabi-v7a \
  -t x86_64 \
  -p 24 \
  -o "${JNI_LIBS_DIR}" \
  build --release -p joy-ffi

echo "Done! Built native libraries:"
find "${JNI_LIBS_DIR}" -name "libjoy_core.so" -print
