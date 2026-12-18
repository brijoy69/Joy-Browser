#![deny(clippy::undocumented_unsafe_blocks)]

use jni::objects::{JClass, JObjectArray, JString};
use jni::sys::{jboolean, jint, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;
use joy_core::{DeveloperTapOutcome, JoyCoreRuntime};
use joy_devtools::{execute_dev_command, DevToolsSessionState};
use joy_diagnostics::{redact_sensitive_text, DiagSeverity, DiagnosticRingBuffer};
use joy_download::compute_download_metrics;
use joy_firebase::AiLogicOrchestrationConfig;
use joy_network::{NetworkState, NetworkTransport, RetryPolicy};
use joy_performance::build_adaptive_plan;
use joy_security::{analyze_download_safety, analyze_redirect_chain, validate_and_classify_url};
use joy_storage::CURRENT_SCHEMA_VERSION;
use joy_tabs::TabCoordinator;
use serde::Serialize;
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::sync::{Mutex, OnceLock};

const MAX_JNI_INPUT_BYTES: usize = 32_768;

struct BridgeState {
  core: JoyCoreRuntime,
  diagnostics: DiagnosticRingBuffer,
  devtools: DevToolsSessionState,
  tabs: TabCoordinator,
  firebase: AiLogicOrchestrationConfig,
}

impl BridgeState {
  fn new(abi: &str) -> Self {
    Self {
      core: JoyCoreRuntime::new(abi),
      diagnostics: DiagnosticRingBuffer::default(),
      devtools: DevToolsSessionState::default(),
      tabs: TabCoordinator::default(),
      firebase: AiLogicOrchestrationConfig::default(),
    }
  }
}

static ENGINE_STATE: OnceLock<Mutex<BridgeState>> = OnceLock::new();

#[derive(Debug, Serialize)]
struct EngineInitResponse {
  patch_id: String,
  rust_version: String,
  abi: String,
  storage_schema_version: u32,
  firebase_model: String,
  crate_count: usize,
  crates: [&'static str; 11],
}

fn read_bounded_string(env: &mut JNIEnv<'_>, input: &JString<'_>) -> Result<String, &'static str> {
  if input.is_null() {
    return Ok(String::new());
  }
  let jstr = env.get_string(input).map_err(|_| "invalid JNI string")?;
  let s = jstr.to_str().map_err(|_| "non-UTF8 JNI string")?;
  if s.len() > MAX_JNI_INPUT_BYTES {
    return Err("JNI string exceeded safety limit");
  }
  Ok(s.to_owned())
}

fn to_jstring(env: &mut JNIEnv<'_>, value: &str) -> jstring {
  env
    .new_string(value)
    .map(|s| s.into_raw())
    .unwrap_or(std::ptr::null_mut())
}

fn json_error(message: &str) -> String {
  serde_json::json!({ "error": message }).to_string()
}

#[no_mangle]
pub extern "system" fn Java_com_example_rust_JoyRustBridge_nativeInitCore(
  mut env: JNIEnv<'_>,
  _class: JClass<'_>,
  abi: JString<'_>,
  initial_dev_unlocked: jboolean,
) -> jstring {
  let result = catch_unwind(AssertUnwindSafe(|| {
    let abi_str = read_bounded_string(&mut env, &abi).unwrap_or_else(|_| "unknown".to_string());
    let unlocked = initial_dev_unlocked == JNI_TRUE;
    let state = ENGINE_STATE.get_or_init(|| Mutex::new(BridgeState::new(&abi_str)));
    if let Ok(mut guard) = state.lock() {
      guard.core.dev_tap_machine.set_unlocked(unlocked);
      guard.devtools.developer_mode_enabled = unlocked;
      let _ = guard.core.set_foreground(true);
      guard.diagnostics.push_redacted(
        0,
        "joy-ffi",
        DiagSeverity::Info,
        &format!("Initialized Joy Rust Hybrid Core ABI={abi_str}"),
      );
    }

    let resp = EngineInitResponse {
      patch_id: "JB-RUST-CORE-001".to_string(),
      rust_version: env!("CARGO_PKG_VERSION").to_string(),
      abi: abi_str,
      storage_schema_version: CURRENT_SCHEMA_VERSION,
      firebase_model: AiLogicOrchestrationConfig::default().model_name,
      crate_count: 11,
      crates: [
        "joy-core",
        "joy-security",
        "joy-network",
        "joy-download",
        "joy-storage",
        "joy-tabs",
        "joy-performance",
        "joy-diagnostics",
        "joy-devtools",
        "joy-firebase",
        "joy-ffi",
      ],
    };
    serde_json::to_string(&resp).unwrap_or_else(|_| json_error("serialization failure"))
  }));

  let payload = result.unwrap_or_else(|_| json_error("panic caught at FFI boundary"));
  to_jstring(&mut env, &payload)
}

#[no_mangle]
pub extern "system" fn Java_com_example_rust_JoyRustBridge_nativeProcessDevTap(
  mut env: JNIEnv<'_>,
  _class: JClass<'_>,
  now_ms: jlong,
  already_unlocked: jboolean,
) -> jstring {
  let result = catch_unwind(AssertUnwindSafe(|| {
    let unlocked_flag = already_unlocked == JNI_TRUE;
    let state = ENGINE_STATE.get_or_init(|| Mutex::new(BridgeState::new("unknown")));
    let outcome: DeveloperTapOutcome = match state.lock() {
      Ok(mut guard) => {
        if guard.core.dev_tap_machine.is_unlocked() != unlocked_flag {
          guard.core.dev_tap_machine.set_unlocked(unlocked_flag);
          guard.devtools.developer_mode_enabled = unlocked_flag;
        }
        let ts = now_ms.max(0) as u64;
        let out = guard.core.register_build_tap(ts);
        if out.unlocked {
          guard.devtools.developer_mode_enabled = true;
          guard.diagnostics.push_redacted(
            ts,
            "joy-core",
            DiagSeverity::Info,
            "Developer mode enabled via 7-tap state machine",
          );
        }
        out
      }
      Err(_) => DeveloperTapOutcome {
        current_taps: 0,
        remaining_taps: 7,
        unlocked: unlocked_flag,
        show_countdown_hint: false,
        message: "State lock unavailable".to_string(),
      },
    };
    serde_json::to_string(&outcome).unwrap_or_else(|_| json_error("serialization failure"))
  }));

  let payload = result.unwrap_or_else(|_| json_error("panic caught in nativeProcessDevTap"));
  to_jstring(&mut env, &payload)
}

#[no_mangle]
pub extern "system" fn Java_com_example_rust_JoyRustBridge_nativeResetDevTapState(
  _env: JNIEnv<'_>,
  _class: JClass<'_>,
  unlocked: jboolean,
) {
  let _ = catch_unwind(AssertUnwindSafe(|| {
    if let Some(state) = ENGINE_STATE.get() {
      if let Ok(mut guard) = state.lock() {
        let is_unlocked = unlocked == JNI_TRUE;
        guard.core.dev_tap_machine.set_unlocked(is_unlocked);
        if !is_unlocked {
          let _ = execute_dev_command(&mut guard.devtools, "lock_dev_mode");
        } else {
          guard.devtools.developer_mode_enabled = true;
        }
      }
    }
  }));
}

#[no_mangle]
pub extern "system" fn Java_com_example_rust_JoyRustBridge_nativeValidateUrl(
  mut env: JNIEnv<'_>,
  _class: JClass<'_>,
  raw_url: JString<'_>,
) -> jstring {
  let result = catch_unwind(AssertUnwindSafe(|| {
    let url = match read_bounded_string(&mut env, &raw_url) {
      Ok(u) => u,
      Err(err) => return json_error(err),
    };
    match validate_and_classify_url(&url) {
      Ok(verdict) => serde_json::to_string(&verdict).unwrap_or_else(|_| json_error("encode error")),
      Err(err) => json_error(&err.to_string()),
    }
  }));
  let payload = result.unwrap_or_else(|_| json_error("panic caught in nativeValidateUrl"));
  to_jstring(&mut env, &payload)
}

#[no_mangle]
pub extern "system" fn Java_com_example_rust_JoyRustBridge_nativeAnalyzeDownload(
  mut env: JNIEnv<'_>,
  _class: JClass<'_>,
  filename: JString<'_>,
  mime_type: JString<'_>,
  source_url: JString<'_>,
) -> jstring {
  let result = catch_unwind(AssertUnwindSafe(|| {
    let name = read_bounded_string(&mut env, &filename).unwrap_or_default();
    let mime = read_bounded_string(&mut env, &mime_type).unwrap_or_default();
    let url = read_bounded_string(&mut env, &source_url).unwrap_or_default();
    let report = analyze_download_safety(&name, &mime, &url);
    serde_json::to_string(&report).unwrap_or_else(|_| json_error("encode error"))
  }));
  let payload = result.unwrap_or_else(|_| json_error("panic caught in nativeAnalyzeDownload"));
  to_jstring(&mut env, &payload)
}

#[no_mangle]
pub extern "system" fn Java_com_example_rust_JoyRustBridge_nativeCheckRedirectChain(
  mut env: JNIEnv<'_>,
  _class: JClass<'_>,
  hops_array: JObjectArray<'_>,
  max_hops: jint,
) -> jstring {
  let result = catch_unwind(AssertUnwindSafe(|| {
    let len = env.get_array_length(&hops_array).unwrap_or(0).clamp(0, 32);
    let mut hops = Vec::with_capacity(len as usize);
    for idx in 0..len {
      if let Ok(obj) = env.get_object_array_element(&hops_array, idx) {
        let jstr = JString::from(obj);
        if let Ok(s) = read_bounded_string(&mut env, &jstr) {
          hops.push(s);
        }
      }
    }
    let analysis = analyze_redirect_chain(&hops, max_hops.max(1) as usize);
    serde_json::to_string(&analysis).unwrap_or_else(|_| json_error("encode error"))
  }));
  let payload = result.unwrap_or_else(|_| json_error("panic caught in nativeCheckRedirectChain"));
  to_jstring(&mut env, &payload)
}

#[no_mangle]
pub extern "system" fn Java_com_example_rust_JoyRustBridge_nativeComputeRetryDelayMs(
  _env: JNIEnv<'_>,
  _class: JClass<'_>,
  attempt: jint,
  is_offline: jboolean,
  is_metered: jboolean,
) -> jlong {
  let result = catch_unwind(AssertUnwindSafe(|| {
    let state = NetworkState {
      transport: if is_offline == JNI_TRUE {
        NetworkTransport::Offline
      } else {
        NetworkTransport::Wifi
      },
      is_metered: is_metered == JNI_TRUE,
      is_validated: is_offline == JNI_FALSE,
    };
    let delay = RetryPolicy::default()
      .delay_ms_for_attempt(attempt.clamp(0, 255) as u8, &state)
      .map(|ms| ms as i64)
      .unwrap_or(-1);
    delay
  }));
  result.unwrap_or(-1)
}

#[no_mangle]
pub extern "system" fn Java_com_example_rust_JoyRustBridge_nativeComputeDownloadProgress(
  mut env: JNIEnv<'_>,
  _class: JClass<'_>,
  downloaded_bytes: jlong,
  total_bytes: jlong,
  elapsed_ms: jlong,
) -> jstring {
  let result = catch_unwind(AssertUnwindSafe(|| {
    let metrics = compute_download_metrics(
      downloaded_bytes.max(0) as u64,
      total_bytes.max(0) as u64,
      elapsed_ms.max(0) as u64,
    );
    serde_json::to_string(&metrics).unwrap_or_else(|_| json_error("encode error"))
  }));
  let payload = result.unwrap_or_else(|_| json_error("panic caught in download metrics"));
  to_jstring(&mut env, &payload)
}

#[no_mangle]
pub extern "system" fn Java_com_example_rust_JoyRustBridge_nativeEvaluateDeviceTier(
  mut env: JNIEnv<'_>,
  _class: JClass<'_>,
  total_ram_mb: jint,
  cpu_cores: jint,
  used_percent: jint,
  battery_saver: jboolean,
) -> jstring {
  let result = catch_unwind(AssertUnwindSafe(|| {
    let plan = build_adaptive_plan(
      total_ram_mb.max(512) as u32,
      cpu_cores.clamp(1, 64) as u8,
      used_percent.clamp(0, 100) as u8,
      battery_saver == JNI_TRUE,
    );
    serde_json::to_string(&plan).unwrap_or_else(|_| json_error("encode error"))
  }));
  let payload = result.unwrap_or_else(|_| json_error("panic caught in evaluateDeviceTier"));
  to_jstring(&mut env, &payload)
}

#[no_mangle]
pub extern "system" fn Java_com_example_rust_JoyRustBridge_nativeRedactDiagnosticLog(
  mut env: JNIEnv<'_>,
  _class: JClass<'_>,
  timestamp_ms: jlong,
  subsystem: JString<'_>,
  severity_code: jint,
  raw_message: JString<'_>,
) -> jstring {
  let result = catch_unwind(AssertUnwindSafe(|| {
    let sub = read_bounded_string(&mut env, &subsystem).unwrap_or_else(|_| "core".to_string());
    let msg = read_bounded_string(&mut env, &raw_message).unwrap_or_default();
    let severity = match severity_code {
      2 => DiagSeverity::Error,
      1 => DiagSeverity::Warn,
      _ => DiagSeverity::Info,
    };

    let redacted = if let Some(state) = ENGINE_STATE.get() {
      if let Ok(mut guard) = state.lock() {
        guard
          .diagnostics
          .push_redacted(timestamp_ms.max(0) as u64, &sub, severity, &msg)
          .message
      } else {
        redact_sensitive_text(&msg)
      }
    } else {
      redact_sensitive_text(&msg)
    };
    redacted
  }));
  let payload = result.unwrap_or_else(|_| "[REDACTION_ERROR]".to_string());
  to_jstring(&mut env, &payload)
}

#[no_mangle]
pub extern "system" fn Java_com_example_rust_JoyRustBridge_nativeBuildDiagnosticReportJson(
  mut env: JNIEnv<'_>,
  _class: JClass<'_>,
  ram_used_percent: jint,
  active_tabs: jint,
) -> jstring {
  let result = catch_unwind(AssertUnwindSafe(|| {
    let state = ENGINE_STATE.get_or_init(|| Mutex::new(BridgeState::new("unknown")));
    let json = match state.lock() {
      Ok(guard) => {
        let _ = (&guard.tabs, &guard.firebase);
        let report = guard.diagnostics.generate_report(
          ram_used_percent.clamp(0, 100) as u8,
          active_tabs.max(0) as usize,
        );
        serde_json::to_string(&report).unwrap_or_else(|_| json_error("encode error"))
      }
      Err(_) => json_error("diagnostic lock poisoned"),
    };
    json
  }));
  let payload = result.unwrap_or_else(|_| json_error("panic caught in diagnostic report"));
  to_jstring(&mut env, &payload)
}

#[no_mangle]
pub extern "system" fn Java_com_example_rust_JoyRustBridge_nativeShutdown(
  _env: JNIEnv<'_>,
  _class: JClass<'_>,
) {
  let _ = catch_unwind(AssertUnwindSafe(|| {
    if let Some(state) = ENGINE_STATE.get() {
      if let Ok(mut guard) = state.lock() {
        guard.core.shutdown();
      }
    }
  }));
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn bridge_state_coordinates_crates_safely() {
    let mut state = BridgeState::new("arm64-v8a");
    let out = state.core.register_build_tap(1_000);
    assert_eq!(out.current_taps, 1);
    let log = state.diagnostics.push_redacted(
      1_000,
      "auth",
      DiagSeverity::Warn,
      "Authorization: Bearer super_secret_token",
    );
    assert!(!log.message.contains("super_secret_token"));
  }
}
