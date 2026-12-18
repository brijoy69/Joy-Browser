#![forbid(unsafe_code)]

use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum DeviceCapabilityTier {
  LowRam,
  Balanced,
  Flagship,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum RefreshRatePolicy {
  Battery60Hz,
  AutoAdaptive,
  PeakNative,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct AdaptivePerformancePlan {
  pub tier: DeviceCapabilityTier,
  pub max_live_webviews: u8,
  pub recommended_refresh_policy: RefreshRatePolicy,
  pub hibernate_background_after_ms: u64,
  pub trim_on_background: bool,
}

pub fn evaluate_device_capability_tier(total_ram_mb: u32, cpu_cores: u8) -> DeviceCapabilityTier {
  if total_ram_mb <= 4_200 || cpu_cores <= 4 {
    DeviceCapabilityTier::LowRam
  } else if total_ram_mb <= 8_200 {
    DeviceCapabilityTier::Balanced
  } else {
    DeviceCapabilityTier::Flagship
  }
}

pub fn build_adaptive_plan(
  total_ram_mb: u32,
  cpu_cores: u8,
  system_used_percent: u8,
  battery_saver: bool,
) -> AdaptivePerformancePlan {
  let tier = evaluate_device_capability_tier(total_ram_mb, cpu_cores);
  let under_pressure = system_used_percent >= 82;

  let max_live_webviews = match (tier, under_pressure || battery_saver) {
    (DeviceCapabilityTier::LowRam, _) => 1,
    (_, true) => 1,
    (DeviceCapabilityTier::Balanced, false) => 2,
    (DeviceCapabilityTier::Flagship, false) => 3,
  };

  let recommended_refresh_policy = if battery_saver || under_pressure {
    RefreshRatePolicy::Battery60Hz
  } else {
    RefreshRatePolicy::AutoAdaptive
  };

  let hibernate_background_after_ms = match tier {
    DeviceCapabilityTier::LowRam => 15_000,
    DeviceCapabilityTier::Balanced => 45_000,
    DeviceCapabilityTier::Flagship => 120_000,
  };

  AdaptivePerformancePlan {
    tier,
    max_live_webviews,
    recommended_refresh_policy,
    hibernate_background_after_ms,
    trim_on_background: tier == DeviceCapabilityTier::LowRam || under_pressure,
  }
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn detects_low_ram_device_and_caps_live_webviews_to_one() {
    let plan = build_adaptive_plan(4_096, 8, 60, false);
    assert_eq!(plan.tier, DeviceCapabilityTier::LowRam);
    assert_eq!(plan.max_live_webviews, 1);
    assert!(plan.trim_on_background);
  }

  #[test]
  fn battery_saver_forces_60hz_and_single_live_tab() {
    let plan = build_adaptive_plan(12_288, 8, 40, true);
    assert_eq!(plan.tier, DeviceCapabilityTier::Flagship);
    assert_eq!(plan.max_live_webviews, 1);
    assert_eq!(plan.recommended_refresh_policy, RefreshRatePolicy::Battery60Hz);
  }
}
