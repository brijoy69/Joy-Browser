#![forbid(unsafe_code)]

use serde::{Deserialize, Serialize};
use thiserror::Error;

#[derive(Debug, Error)]
pub enum FirebasePolicyError {
  #[error("prompt exceeded max length of {0} chars")]
  PromptTooLong(usize),
  #[error("API key or secret must never be embedded in AI payload")]
  SecretLeakDetected,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct AiLogicOrchestrationConfig {
  pub model_name: String,
  pub app_check_required: bool,
  pub max_context_chars: usize,
  pub redact_pii_before_send: bool,
}

impl Default for AiLogicOrchestrationConfig {
  fn default() -> Self {
    Self {
      model_name: "gemini-2.5-flash".to_string(),
      app_check_required: true,
      max_context_chars: 12_000,
      redact_pii_before_send: true,
    }
  }
}

pub fn sanitize_ai_request_context(
  config: &AiLogicOrchestrationConfig,
  raw_context: &str,
) -> Result<String, FirebasePolicyError> {
  if raw_context.len() > config.max_context_chars * 2 {
    return Err(FirebasePolicyError::PromptTooLong(config.max_context_chars * 2));
  }
  if raw_context.contains("AIzaSy") {
    return Err(FirebasePolicyError::SecretLeakDetected);
  }
  let truncated: String = raw_context.chars().take(config.max_context_chars).collect();
  Ok(truncated)
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn rejects_embedded_api_keys_in_context() {
    let cfg = AiLogicOrchestrationConfig::default();
    let err = sanitize_ai_request_context(&cfg, "key=AIzaSyDummyLeakedValue").unwrap_err();
    assert!(matches!(err, FirebasePolicyError::SecretLeakDetected));
  }

  #[test]
  fn truncates_to_configured_context_budget() {
    let cfg = AiLogicOrchestrationConfig::default();
    let input = "a".repeat(20_000);
    let out = sanitize_ai_request_context(&cfg, &input).unwrap();
    assert_eq!(out.chars().count(), cfg.max_context_chars);
  }
}
