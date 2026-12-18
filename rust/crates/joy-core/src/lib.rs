#![forbid(unsafe_code)]

use serde::{Deserialize, Serialize};
use std::collections::VecDeque;
use thiserror::Error;

pub const DEFAULT_DEV_TAP_TARGET: u8 = 7;
pub const DEFAULT_DEV_TAP_WINDOW_MS: u64 = 2_500;
pub const DEFAULT_EVENT_BUS_CAPACITY: usize = 128;

#[derive(Debug, Error)]
pub enum CoreError {
  #[error("invalid configuration value: {0}")]
  InvalidConfig(String),
  #[error("lifecycle transition error: {0}")]
  InvalidLifecycleTransition(String),
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum EngineLifecycleState {
  Uninitialized,
  Initialized,
  Foreground,
  Background,
  ShuttingDown,
  Stopped,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct BrowserCoreConfig {
  pub patch_id: String,
  pub target_rust_contribution_percent: u8,
  pub max_live_webviews: u8,
  pub ultra_light_ram_mode: bool,
  pub doh_enabled: bool,
  pub adblock_enabled: bool,
}

impl Default for BrowserCoreConfig {
  fn default() -> Self {
    Self {
      patch_id: "JB-RUST-CORE-001".to_string(),
      target_rust_contribution_percent: 50,
      max_live_webviews: 1,
      ultra_light_ram_mode: true,
      doh_enabled: true,
      adblock_enabled: true,
    }
  }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub enum JoyEvent {
  CoreInitialized { abi: String },
  DeveloperModeEnabled { unlocked_at_ms: u64 },
  DeveloperModeLocked,
  SecurityAlert { domain: String, reason: String },
  MemoryPressure { level: u32 },
  DownloadIntegrityFailed { filename: String },
}

/// Bounded FIFO event bus preventing unbounded memory growth under bursty WebView/UI events.
#[derive(Debug, Clone)]
pub struct BoundedEventBus {
  capacity: usize,
  queue: VecDeque<JoyEvent>,
}

impl BoundedEventBus {
  pub fn new(capacity: usize) -> Self {
    Self {
      capacity: capacity.max(1),
      queue: VecDeque::with_capacity(capacity.min(256)),
    }
  }

  pub fn publish(&mut self, event: JoyEvent) {
    if self.queue.len() >= self.capacity {
      self.queue.pop_front();
    }
    self.queue.push_back(event);
  }

  pub fn drain(&mut self) -> Vec<JoyEvent> {
    self.queue.drain(..).collect()
  }

  pub fn len(&self) -> usize {
    self.queue.len()
  }

  pub fn is_empty(&self) -> bool {
    self.queue.is_empty()
  }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DeveloperTapOutcome {
  pub current_taps: u8,
  pub remaining_taps: u8,
  pub unlocked: bool,
  pub show_countdown_hint: bool,
  pub message: String,
}

/// Deterministic 7-tap developer mode state machine with sliding tap interval validation.
#[derive(Debug, Clone)]
pub struct DeveloperTapStateMachine {
  target_taps: u8,
  max_interval_ms: u64,
  tap_count: u8,
  last_tap_ms: Option<u64>,
  unlocked: bool,
}

impl DeveloperTapStateMachine {
  pub fn new(target_taps: u8, max_interval_ms: u64) -> Self {
    Self {
      target_taps: target_taps.max(1),
      max_interval_ms: max_interval_ms.max(250),
      tap_count: 0,
      last_tap_ms: None,
      unlocked: false,
    }
  }

  pub fn with_unlocked(mut self, unlocked: bool) -> Self {
    self.unlocked = unlocked;
    if unlocked {
      self.tap_count = 0;
    }
    self
  }

  pub fn set_unlocked(&mut self, unlocked: bool) {
    self.unlocked = unlocked;
    if !unlocked {
      self.tap_count = 0;
      self.last_tap_ms = None;
    }
  }

  pub fn is_unlocked(&self) -> bool {
    self.unlocked
  }

  pub fn register_tap(&mut self, now_ms: u64) -> DeveloperTapOutcome {
    if self.unlocked {
      return DeveloperTapOutcome {
        current_taps: self.target_taps,
        remaining_taps: 0,
        unlocked: true,
        show_countdown_hint: false,
        message: "Developer Mode is already enabled".to_string(),
      };
    }

    let interval_expired = match self.last_tap_ms {
      Some(prev) if now_ms >= prev => (now_ms - prev) > self.max_interval_ms,
      Some(_) => true,
      None => false,
    };

    if interval_expired {
      self.tap_count = 1;
    } else {
      self.tap_count = self.tap_count.saturating_add(1);
    }
    self.last_tap_ms = Some(now_ms);

    if self.tap_count >= self.target_taps {
      self.unlocked = true;
      self.tap_count = 0;
      return DeveloperTapOutcome {
        current_taps: self.target_taps,
        remaining_taps: 0,
        unlocked: true,
        show_countdown_hint: false,
        message: "Developer Mode unlocked!".to_string(),
      };
    }

    let remaining = self.target_taps - self.tap_count;
    let show_hint = self.tap_count >= 3;
    let message = if show_hint {
      format!("{remaining} step(s) away from Developer Mode")
    } else {
      String::new()
    };

    DeveloperTapOutcome {
      current_taps: self.tap_count,
      remaining_taps: remaining,
      unlocked: false,
      show_countdown_hint: show_hint,
      message,
    }
  }
}

impl Default for DeveloperTapStateMachine {
  fn default() -> Self {
    Self::new(DEFAULT_DEV_TAP_TARGET, DEFAULT_DEV_TAP_WINDOW_MS)
  }
}

#[derive(Debug, Clone)]
pub struct JoyCoreRuntime {
  pub config: BrowserCoreConfig,
  pub lifecycle: EngineLifecycleState,
  pub event_bus: BoundedEventBus,
  pub dev_tap_machine: DeveloperTapStateMachine,
}

impl JoyCoreRuntime {
  pub fn new(abi: impl Into<String>) -> Self {
    let mut event_bus = BoundedEventBus::new(DEFAULT_EVENT_BUS_CAPACITY);
    event_bus.publish(JoyEvent::CoreInitialized { abi: abi.into() });
    Self {
      config: BrowserCoreConfig::default(),
      lifecycle: EngineLifecycleState::Initialized,
      event_bus,
      dev_tap_machine: DeveloperTapStateMachine::default(),
    }
  }

  pub fn set_foreground(&mut self, foreground: bool) -> Result<(), CoreError> {
    if matches!(self.lifecycle, EngineLifecycleState::Stopped) {
      return Err(CoreError::InvalidLifecycleTransition(
        "cannot resume stopped core".to_string(),
      ));
    }
    self.lifecycle = if foreground {
      EngineLifecycleState::Foreground
    } else {
      EngineLifecycleState::Background
    };
    Ok(())
  }

  pub fn register_build_tap(&mut self, now_ms: u64) -> DeveloperTapOutcome {
    let outcome = self.dev_tap_machine.register_tap(now_ms);
    if outcome.unlocked && !outcome.message.contains("already") {
      self.event_bus.publish(JoyEvent::DeveloperModeEnabled {
        unlocked_at_ms: now_ms,
      });
    }
    outcome
  }

  pub fn shutdown(&mut self) {
    self.lifecycle = EngineLifecycleState::Stopped;
  }
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn seven_taps_within_window_unlocks_developer_mode() {
    let mut machine = DeveloperTapStateMachine::default();
    for i in 0..6 {
      let out = machine.register_tap(1_000 + i * 200);
      assert!(!out.unlocked);
      assert_eq!(out.current_taps, (i + 1) as u8);
      assert_eq!(out.show_countdown_hint, i >= 2);
    }
    let final_tap = machine.register_tap(2_400);
    assert!(final_tap.unlocked);
    assert_eq!(final_tap.remaining_taps, 0);
    assert!(machine.is_unlocked());
  }

  #[test]
  fn expired_interval_resets_tap_counter() {
    let mut machine = DeveloperTapStateMachine::new(7, 2_500);
    machine.register_tap(1_000);
    machine.register_tap(1_500);
    let after_gap = machine.register_tap(5_000);
    assert!(!after_gap.unlocked);
    assert_eq!(after_gap.current_taps, 1);
    assert_eq!(after_gap.remaining_taps, 6);
  }

  #[test]
  fn bounded_event_bus_evicts_oldest_when_full() {
    let mut bus = BoundedEventBus::new(2);
    bus.publish(JoyEvent::MemoryPressure { level: 1 });
    bus.publish(JoyEvent::MemoryPressure { level: 2 });
    bus.publish(JoyEvent::MemoryPressure { level: 3 });
    let drained = bus.drain();
    assert_eq!(
      drained,
      vec![
        JoyEvent::MemoryPressure { level: 2 },
        JoyEvent::MemoryPressure { level: 3 }
      ]
    );
  }
}
