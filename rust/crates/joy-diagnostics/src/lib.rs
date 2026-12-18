#![forbid(unsafe_code)]

use serde::{Deserialize, Serialize};
use std::collections::VecDeque;

pub const DEFAULT_LOG_RING_CAPACITY: usize = 200;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum DiagSeverity {
  Info,
  Warn,
  Error,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DiagnosticLogEntry {
  pub timestamp_ms: u64,
  pub subsystem: String,
  pub severity: DiagSeverity,
  pub message: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DiagnosticReport {
  pub patch_id: String,
  pub health_score: u8,
  pub redacted: bool,
  pub total_entries_logged: u64,
  pub recent_entries: Vec<DiagnosticLogEntry>,
  pub summary: String,
}

#[derive(Debug, Clone)]
pub struct DiagnosticRingBuffer {
  capacity: usize,
  total_logged: u64,
  entries: VecDeque<DiagnosticLogEntry>,
}

impl Default for DiagnosticRingBuffer {
  fn default() -> Self {
    Self::new(DEFAULT_LOG_RING_CAPACITY)
  }
}

impl DiagnosticRingBuffer {
  pub fn new(capacity: usize) -> Self {
    let cap = capacity.max(8);
    Self {
      capacity: cap,
      total_logged: 0,
      entries: VecDeque::with_capacity(cap.min(256)),
    }
  }

  /// Logs a message into the bounded ring buffer after redacting tokens, cookies, auth headers, and emails.
  pub fn push_redacted(
    &mut self,
    timestamp_ms: u64,
    subsystem: &str,
    severity: DiagSeverity,
    raw_message: &str,
  ) -> DiagnosticLogEntry {
    let entry = DiagnosticLogEntry {
      timestamp_ms,
      subsystem: sanitize_subsystem(subsystem),
      severity,
      message: redact_sensitive_text(raw_message),
    };
    if self.entries.len() >= self.capacity {
      self.entries.pop_front();
    }
    self.total_logged = self.total_logged.saturating_add(1);
    self.entries.push_back(entry.clone());
    entry
  }

  pub fn generate_report(&self, system_ram_used_percent: u8, active_tabs: usize) -> DiagnosticReport {
    let error_count = self
      .entries
      .iter()
      .filter(|e| e.severity == DiagSeverity::Error)
      .count();
    let warn_count = self
      .entries
      .iter()
      .filter(|e| e.severity == DiagSeverity::Warn)
      .count();

    let mut score: i32 = 100;
    if system_ram_used_percent >= 85 {
      score -= 20;
    } else if system_ram_used_percent >= 70 {
      score -= 8;
    }
    score -= (error_count.min(6) * 8) as i32;
    score -= (warn_count.min(5) * 3) as i32;
    let clamped_score = score.clamp(10, 100) as u8;

    DiagnosticReport {
      patch_id: "JB-RUST-CORE-001".to_string(),
      health_score: clamped_score,
      redacted: true,
      total_entries_logged: self.total_logged,
      recent_entries: self.entries.iter().rev().take(25).cloned().collect(),
      summary: format!(
        "Health {clamped_score}/100 · RAM {system_ram_used_percent}% · {active_tabs} tab(s) · {} redacted log(s)",
        self.entries.len()
      ),
    }
  }
}

/// Redacts Bearer tokens, cookie headers, query/key secrets, and email-like substrings before export or display.
pub fn redact_sensitive_text(raw: &str) -> String {
  let words: Vec<&str> = raw.split_whitespace().collect();
  if words.is_empty() {
    return String::new();
  }

  let mut out_tokens: Vec<String> = Vec::with_capacity(words.len());
  let mut mask_next_as_bearer = false;

  for word in words {
    let lower = word.to_ascii_lowercase();
    if mask_next_as_bearer {
      if lower == "bearer" || lower == "basic" {
        out_tokens.push(word.to_string());
        // Keep mask_next_as_bearer = true to mask the actual credential token next
      } else {
        out_tokens.push("[REDACTED_TOKEN]".to_string());
        mask_next_as_bearer = false;
      }
      continue;
    }
    if lower == "bearer" || lower == "authorization:" || lower == "cookie:" || lower == "set-cookie:" {
      out_tokens.push(word.to_string());
      mask_next_as_bearer = true;
      continue;
    }

    if lower.starts_with("http://") || lower.starts_with("https://") {
      out_tokens.push(redact_url_query_params(word));
      continue;
    }

    if let Some(masked) = redact_sensitive_kv(word) {
      out_tokens.push(masked);
      continue;
    }

    if looks_like_email(word) {
      out_tokens.push("[REDACTED_EMAIL]".to_string());
      continue;
    }

    out_tokens.push(word.to_string());
  }

  out_tokens.join(" ")
}

fn redact_url_query_params(url: &str) -> String {
  let Some((base, query)) = url.split_once('?') else {
    return url.to_string();
  };
  let mut parts: Vec<String> = Vec::new();
  for param in query.split('&') {
    if let Some(masked) = redact_sensitive_kv(param) {
      parts.push(masked);
    } else {
      parts.push(param.to_string());
    }
  }
  format!("{base}?{}", parts.join("&"))
}

fn redact_sensitive_kv(token: &str) -> Option<String> {
  const SENSITIVE_KEYS: &[&str] = &[
    "token",
    "access_token",
    "refresh_token",
    "auth",
    "authorization",
    "password",
    "passwd",
    "cookie",
    "session",
    "sessionid",
    "secret",
    "api_key",
    "apikey",
    "key",
  ];
  let (key, _val) = token.split_once('=')?;
  let clean_key = key.trim_start_matches(['?', '&', '"', '\'']).to_ascii_lowercase();
  if SENSITIVE_KEYS.iter().any(|s| clean_key == *s || clean_key.ends_with(&format!("_{s}"))) {
    Some(format!("{key}=[REDACTED]"))
  } else {
    None
  }
}

fn looks_like_email(word: &str) -> bool {
  let trimmed = word.trim_matches(|c: char| !c.is_alphanumeric() && c != '@' && c != '.' && c != '_' && c != '-');
  let Some((local, domain)) = trimmed.split_once('@') else {
    return false;
  };
  !local.is_empty() && domain.contains('.') && !domain.starts_with('.') && !domain.ends_with('.')
}

fn sanitize_subsystem(subsystem: &str) -> String {
  let clean: String = subsystem
    .trim()
    .chars()
    .filter(|c| c.is_ascii_alphanumeric() || *c == '_' || *c == '-')
    .take(32)
    .collect();
  if clean.is_empty() {
    "core".to_string()
  } else {
    clean
  }
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn redacts_tokens_cookies_passwords_and_emails() {
    let raw = "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9 user=alice@example.com https://app.test/auth?token=abc123&page=1 password=hunter2";
    let redacted = redact_sensitive_text(raw);
    assert!(!redacted.contains("eyJhbGciOiJIUzI1NiJ9"));
    assert!(!redacted.contains("alice@example.com"));
    assert!(!redacted.contains("abc123"));
    assert!(!redacted.contains("hunter2"));
    assert!(redacted.contains("[REDACTED_TOKEN]"));
    assert!(redacted.contains("token=[REDACTED]"));
    assert!(redacted.contains("password=[REDACTED]"));
    assert!(redacted.contains("page=1"));
  }

  #[test]
  fn ring_buffer_evicts_oldest_entries_and_computes_health_score() {
    let mut ring = DiagnosticRingBuffer::new(8);
    for i in 0..12 {
      ring.push_redacted(100 + i, "network", DiagSeverity::Info, "ok");
    }
    let report = ring.generate_report(55, 2);
    assert!(report.redacted);
    assert_eq!(report.total_entries_logged, 12);
    assert_eq!(report.recent_entries.len(), 8);
    assert_eq!(report.health_score, 100);
  }
}
