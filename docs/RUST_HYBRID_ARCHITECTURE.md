# Joy Browser — Rust Hybrid Engine Architecture (`JB-RUST-CORE-001`)

## Overview
Patch `JB-RUST-CORE-001` introduces a modular 11-crate Rust workspace under `/rust/crates/` compiled to `libjoy_core.so` via `joy-ffi` and bound to Android Kotlin through `com.example.rust.JoyRustBridge`.

## Workspace Crates
1. **`joy-core`** (`#![forbid(unsafe_code)]`) — Core runtime lifecycle (`EngineLifecycleState`), configuration (`BrowserCoreConfig`), bounded FIFO event bus (`BoundedEventBus`), and sliding-window **7-Tap Developer Mode State Machine** (`DeveloperTapStateMachine`).
2. **`joy-security`** (`#![forbid(unsafe_code)]`) — URI scheme sanitization, domain classification (`DomainClassification`), redirect loop & HTTPS-downgrade detector, double-extension/HTTP-executable download warning heuristics, and explicit Chromium Safe Browsing delegation metadata.
3. **`joy-network`** (`#![forbid(unsafe_code)]`) — HTTPS DoH endpoint validation, metered/offline-aware exponential retry backoff (`RetryPolicy`), and download transport concurrency recommendations.
4. **`joy-download`** (`#![forbid(unsafe_code)]`) — Strict `Accept-Ranges: bytes` + known `Content-Length` range chunk planner, progress/speed/ETA metrics, and `sha2` integrity verification.
5. **`joy-storage`** (`#![forbid(unsafe_code)]`) — Versioned SQLite migration DDL (`v1..v3`) and storage-key policy enforcement rejecting plain credentials, passwords, or cookie jars.
6. **`joy-tabs`** (`#![forbid(unsafe_code)]`) — Tab lifecycle tracking (`Active`, `Background`, `Hibernated`, `Private`), LRU background hibernation candidate selection, and strict exclusion of Private tabs from persistent restore snapshots.
7. **`joy-performance`** (`#![forbid(unsafe_code)]`) — Device capability tiering (`LowRam <= 4.2GB`, `Balanced`, `Flagship`) and adaptive RAM / 60Hz–180Hz refresh policy recommendations.
8. **`joy-diagnostics`** (`#![forbid(unsafe_code)]`) — Bounded 200-entry log ring buffer (`DiagnosticRingBuffer`) with automatic sensitive redaction (`Bearer`, `Authorization:`, `Cookie:`, query secrets, `password=`, email addresses) and system health score calculation.
9. **`joy-devtools`** (`#![forbid(unsafe_code)]`) — Developer mode gate, WebView remote debugging flag coordination, and lock/reset state sanitization.
10. **`joy-firebase`** (`#![forbid(unsafe_code)]`) — Gemini model / App Check policy validation (`AiLogicOrchestrationConfig`) ensuring context budgets and zero embedded keys.
11. **`joy-ffi`** (`#![deny(clippy::undocumented_unsafe_blocks)]`) — Panic-shielded (`std::panic::catch_unwind`) JNI bridge for `com.example.rust.JoyRustBridge` with bounded string guards (`MAX_JNI_INPUT_BYTES = 32_768`).

## Building Native Binaries
Run on a workstation or CI runner with Rust (`cargo-ndk`) and Android NDK installed:
```bash
bash rust/build-android.sh
```
This validates formatting, workspace tests, Clippy, and builds `arm64-v8a`, `armeabi-v7a`, and `x86_64` `.so` libraries directly into `app/src/main/jniLibs/`.
