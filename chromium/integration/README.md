# Joy Browser — Chromium + Rust Hybrid Integration (`JB-RUST-CORE-001`)

## Architectural Responsibility Split
Joy Browser uses **Chromium (Android System WebView / AndroidX WebKit)** exclusively for web page rendering, DOM execution, Blink layout, and V8 JavaScript execution, paired with **Rust (`libjoy_core.so`)** as the native intelligence and orchestration layer:

| Layer | Technology | Target Scope | Responsibilities |
| :--- | :--- | :--- | :--- |
| Native Core | Rust (11 crates) | 50% | URL classification, security heuristics, redirect analysis, DoH/retry policy, download chunking & SHA-256 integrity verification, tab hibernation orchestration, performance capability tiers, bounded diagnostics with secret redaction, 7-tap developer mode state machine |
| Platform Bridge | Kotlin / Java | 20% | Android lifecycle (`ComponentActivity`, `ViewModel`), `CredentialManager`/notifications/system APIs, `JoyRustBridge` JNI loader & deterministic fallback mirror |
| Rendering Engine | Chromium WebView | 20% | Blink/V8 rendering, Safe Browsing (`API 26+`), `WebResourceRequest` interception, cookie/site storage isolation, dark content & WebView telemetry |
| UI & Presentation | Jetpack Compose M3 | 10% | Bento Grid screens, 15 theme engines, FiaAI companion studio, Developer Dashboard & Task Manager |

## WebView & Safe Browsing Rules
1. **No Fake Safe Browsing**: `joy-security` performs fast pre-flight URL validation, dangerous-scheme blocking (`javascript:`, `file:`, `data:`), and redirect loop/downgrade detection, while **Chromium Safe Browsing** (`WebSettingsCompat.setSafeBrowsingEnabled`) remains enabled on WebView instances for malware/phishing verdict enforcement.
2. **UI Thread Isolation**: `WebView` calls (`loadUrl`, `reload`, `saveState`, `evaluateJavascript`) stay strictly on the Android main thread inside `JoyWebViewFactory` / `BrowserViewModel`. Rust FFI calls run synchronously only for tiny O(1)/bounded payloads (`< 32 KB`) and never block Blink's network thread.
3. **Graceful Hybrid Fallback**: `JoyRustBridge` loads `libjoy_core.so` inside `runCatching` via `System.loadLibrary("joy_core")`. When built in environments without compiled `.so` ABIs, it preserves identical behavior using its synchronized Kotlin mirror without crashing (`UnsatisfiedLinkError`).
