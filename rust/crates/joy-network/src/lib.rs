#![forbid(unsafe_code)]

use serde::{Deserialize, Serialize};
use thiserror::Error;

#[derive(Debug, Error)]
pub enum NetworkError {
  #[error("DoH endpoint must use https://: {0}")]
  InvalidDohEndpoint(String),
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum NetworkTransport {
  Wifi,
  Cellular,
  Ethernet,
  Offline,
  Unknown,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct NetworkState {
  pub transport: NetworkTransport,
  pub is_metered: bool,
  pub is_validated: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DohConfig {
  pub enabled: bool,
  pub provider_id: String,
  pub endpoint_url: String,
  pub timeout_ms: u64,
}

impl DohConfig {
  pub fn validate(
    enabled: bool,
    provider_id: &str,
    endpoint_url: &str,
    timeout_ms: u64,
  ) -> Result<Self, NetworkError> {
    if enabled && !endpoint_url.trim().is_empty() && !endpoint_url.trim().starts_with("https://") {
      return Err(NetworkError::InvalidDohEndpoint(endpoint_url.to_string()));
    }
    Ok(Self {
      enabled,
      provider_id: provider_id.trim().to_string(),
      endpoint_url: endpoint_url.trim().to_string(),
      timeout_ms: timeout_ms.clamp(500, 15_000),
    })
  }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct RetryPolicy {
  pub max_attempts: u8,
  pub base_delay_ms: u64,
  pub max_delay_ms: u64,
}

impl Default for RetryPolicy {
  fn default() -> Self {
    Self {
      max_attempts: 4,
      base_delay_ms: 400,
      max_delay_ms: 12_000,
    }
  }
}

impl RetryPolicy {
  /// Computes capped exponential backoff in milliseconds for 0-indexed attempt.
  pub fn delay_ms_for_attempt(&self, attempt: u8, network: &NetworkState) -> Option<u64> {
    if network.transport == NetworkTransport::Offline || attempt >= self.max_attempts {
      return None;
    }
    let exp = 1u64.checked_shl(u32::from(attempt.min(10))).unwrap_or(u64::MAX);
    let raw = self.base_delay_ms.saturating_mul(exp);
    let metered_factor = if network.is_metered { 2 } else { 1 };
    Some(raw.saturating_mul(metered_factor).min(self.max_delay_ms))
  }
}

pub fn recommended_download_concurrency(network: &NetworkState, battery_saver: bool) -> u8 {
  if network.transport == NetworkTransport::Offline || !network.is_validated {
    return 0;
  }
  if battery_saver {
    return 1;
  }
  match network.transport {
    NetworkTransport::Wifi | NetworkTransport::Ethernet => 4,
    NetworkTransport::Cellular => {
      if network.is_metered {
        1
      } else {
        2
      }
    }
    NetworkTransport::Unknown => 2,
    NetworkTransport::Offline => 0,
  }
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn validates_doh_endpoint_scheme() {
    assert!(DohConfig::validate(true, "cloudflare", "https://cloudflare-dns.com/dns-query", 3000).is_ok());
    assert!(DohConfig::validate(true, "bad", "http://1.1.1.1/dns-query", 3000).is_err());
  }

  #[test]
  fn exponential_backoff_stops_when_offline_or_exhausted() {
    let policy = RetryPolicy::default();
    let wifi = NetworkState {
      transport: NetworkTransport::Wifi,
      is_metered: false,
      is_validated: true,
    };
    assert_eq!(policy.delay_ms_for_attempt(0, &wifi), Some(400));
    assert_eq!(policy.delay_ms_for_attempt(1, &wifi), Some(800));
    assert_eq!(policy.delay_ms_for_attempt(4, &wifi), None);

    let offline = NetworkState {
      transport: NetworkTransport::Offline,
      is_metered: false,
      is_validated: false,
    };
    assert_eq!(policy.delay_ms_for_attempt(0, &offline), None);
  }
}
