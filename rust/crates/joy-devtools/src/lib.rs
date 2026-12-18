#![forbid(unsafe_code)]

use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DevToolsSessionState {
  pub developer_mode_enabled: bool,
  pub webview_remote_debugging: bool,
  pub show_perf_overlay: bool,
  pub verbose_network_trace: bool,
}

impl Default for DevToolsSessionState {
  fn default() -> Self {
    Self {
      developer_mode_enabled: false,
      webview_remote_debugging: false,
      show_perf_overlay: false,
      verbose_network_trace: false,
    }
  }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DevCommandOutcome {
  pub accepted: bool,
  pub command: String,
  pub message: String,
}

pub fn execute_dev_command(state: &mut DevToolsSessionState, command: &str) -> DevCommandOutcome {
  if !state.developer_mode_enabled {
    return DevCommandOutcome {
      accepted: false,
      command: command.to_string(),
      message: "Developer Mode is locked".to_string(),
    };
  }
  match command.trim() {
    "enable_webview_debug" => {
      state.webview_remote_debugging = true;
      DevCommandOutcome {
        accepted: true,
        command: "enable_webview_debug".to_string(),
        message: "WebView remote debugging flag set".to_string(),
      }
    }
    "disable_webview_debug" => {
      state.webview_remote_debugging = false;
      DevCommandOutcome {
        accepted: true,
        command: "disable_webview_debug".to_string(),
        message: "WebView remote debugging flag cleared".to_string(),
      }
    }
    "toggle_perf_overlay" => {
      state.show_perf_overlay = !state.show_perf_overlay;
      DevCommandOutcome {
        accepted: true,
        command: "toggle_perf_overlay".to_string(),
        message: format!("Perf overlay {}", if state.show_perf_overlay { "ON" } else { "OFF" }),
      }
    }
    "lock_dev_mode" => {
      *state = DevToolsSessionState::default();
      DevCommandOutcome {
        accepted: true,
        command: "lock_dev_mode".to_string(),
        message: "Developer Mode locked and debug flags reset".to_string(),
      }
    }
    other => DevCommandOutcome {
      accepted: false,
      command: other.to_string(),
      message: "Unknown developer command".to_string(),
    },
  }
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn rejects_commands_when_developer_mode_is_locked() {
    let mut state = DevToolsSessionState::default();
    let res = execute_dev_command(&mut state, "enable_webview_debug");
    assert!(!res.accepted);
    assert!(!state.webview_remote_debugging);
  }

  #[test]
  fn lock_resets_all_debug_flags() {
    let mut state = DevToolsSessionState {
      developer_mode_enabled: true,
      webview_remote_debugging: true,
      show_perf_overlay: true,
      verbose_network_trace: true,
    };
    let res = execute_dev_command(&mut state, "lock_dev_mode");
    assert!(res.accepted);
    assert!(!state.developer_mode_enabled);
    assert!(!state.webview_remote_debugging);
  }
}
