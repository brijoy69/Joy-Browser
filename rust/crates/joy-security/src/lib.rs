#![forbid(unsafe_code)]

use serde::{Deserialize, Serialize};
use std::collections::HashSet;
use thiserror::Error;

#[derive(Debug, Error)]
pub enum SecurityError {
  #[error("url input cannot be empty")]
  EmptyInput,
  #[error("url exceeded safety length limit ({0} bytes)")]
  InputTooLong(usize),
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum DomainClassification {
  InternalJoy,
  TrustedHttps,
  CleartextHttp,
  SearchQuery,
  ExternalIntent,
  BlockedDangerousScheme,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum SecurityRiskLevel {
  Safe,
  Advisory,
  Warning,
  Blocked,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct UrlValidationResult {
  pub normalized_url: String,
  pub host: String,
  pub classification: DomainClassification,
  pub risk_level: SecurityRiskLevel,
  pub allow_navigation: bool,
  pub reason: String,
  /// Local policy check complements — and NEVER replaces — Chromium Safe Browsing.
  pub safe_browsing_delegated_to_chromium: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct RedirectAnalysis {
  pub safe_to_proceed: bool,
  pub hop_count: usize,
  pub has_loop: bool,
  pub has_https_downgrade: bool,
  pub reason: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DownloadSafetyReport {
  pub suspicious: bool,
  pub risk_level: SecurityRiskLevel,
  pub extension: String,
  pub has_double_extension: bool,
  pub reason: String,
}

const MAX_URL_BYTES: usize = 8_192;

const DANGEROUS_SCHEMES: &[&str] = &["javascript:", "data:", "vbscript:", "file:", "content:"];
const EXTERNAL_SCHEMES: &[&str] = &["tel:", "mailto:", "sms:", "geo:", "intent:", "market:"];
const EXECUTABLE_EXTENSIONS: &[&str] = &[
  "apk", "apks", "xapk", "exe", "msi", "bat", "cmd", "sh", "dex", "jar", "so", "elf", "vbs",
  "ps1", "scr",
];
const BENIGN_LEADING_EXTENSIONS: &[&str] = &["pdf", "doc", "docx", "jpg", "png", "txt", "zip"];

pub fn validate_and_classify_url(raw_input: &str) -> Result<UrlValidationResult, SecurityError> {
  let trimmed = raw_input.trim();
  if trimmed.is_empty() {
    return Err(SecurityError::EmptyInput);
  }
  if trimmed.len() > MAX_URL_BYTES {
    return Err(SecurityError::InputTooLong(trimmed.len()));
  }

  let lower = trimmed.to_ascii_lowercase();
  if lower == "joy://home" || lower.starts_with("joy://") {
    return Ok(UrlValidationResult {
      normalized_url: trimmed.to_string(),
      host: "joy.internal".to_string(),
      classification: DomainClassification::InternalJoy,
      risk_level: SecurityRiskLevel::Safe,
      allow_navigation: true,
      reason: "Internal Joy Browser route".to_string(),
      safe_browsing_delegated_to_chromium: false,
    });
  }

  if DANGEROUS_SCHEMES.iter().any(|s| lower.starts_with(s)) {
    return Ok(UrlValidationResult {
      normalized_url: trimmed.to_string(),
      host: String::new(),
      classification: DomainClassification::BlockedDangerousScheme,
      risk_level: SecurityRiskLevel::Blocked,
      allow_navigation: false,
      reason: "Blocked potentially unsafe script or local file URI scheme".to_string(),
      safe_browsing_delegated_to_chromium: false,
    });
  }

  if EXTERNAL_SCHEMES.iter().any(|s| lower.starts_with(s)) {
    return Ok(UrlValidationResult {
      normalized_url: trimmed.to_string(),
      host: String::new(),
      classification: DomainClassification::ExternalIntent,
      risk_level: SecurityRiskLevel::Advisory,
      allow_navigation: true,
      reason: "External application intent requires user confirmation".to_string(),
      safe_browsing_delegated_to_chromium: false,
    });
  }

  if lower.starts_with("https://") {
    let host = extract_host(trimmed);
    let risk = if host.is_empty() || has_suspicious_punycode(&host) {
      SecurityRiskLevel::Warning
    } else {
      SecurityRiskLevel::Safe
    };
    let reason = if risk == SecurityRiskLevel::Warning {
      "Suspicious IDN/host formatting detected; verify domain identity"
    } else {
      "Encrypted HTTPS transport (verified alongside Chromium Safe Browsing)"
    };
    return Ok(UrlValidationResult {
      normalized_url: trimmed.to_string(),
      host,
      classification: DomainClassification::TrustedHttps,
      risk_level: risk,
      allow_navigation: true,
      reason: reason.to_string(),
      safe_browsing_delegated_to_chromium: true,
    });
  }

  if lower.starts_with("http://") {
    let host = extract_host(trimmed);
    return Ok(UrlValidationResult {
      normalized_url: trimmed.to_string(),
      host,
      classification: DomainClassification::CleartextHttp,
      risk_level: SecurityRiskLevel::Warning,
      allow_navigation: true,
      reason: "Unencrypted HTTP connection — traffic is visible on local networks".to_string(),
      safe_browsing_delegated_to_chromium: true,
    });
  }

  let looks_like_domain = !trimmed.contains(' ') && trimmed.contains('.') && !trimmed.ends_with('.');
  if looks_like_domain {
    let normalized = format!("https://{trimmed}");
    let host = extract_host(&normalized);
    return Ok(UrlValidationResult {
      normalized_url: normalized,
      host,
      classification: DomainClassification::TrustedHttps,
      risk_level: SecurityRiskLevel::Safe,
      allow_navigation: true,
      reason: "Upgraded domain navigation to HTTPS".to_string(),
      safe_browsing_delegated_to_chromium: true,
    });
  }

  let encoded = percent_encode_query(trimmed);
  let search_url = format!("https://www.google.com/search?q={encoded}");
  Ok(UrlValidationResult {
    normalized_url: search_url,
    host: "www.google.com".to_string(),
    classification: DomainClassification::SearchQuery,
    risk_level: SecurityRiskLevel::Safe,
    allow_navigation: true,
    reason: "Normalized search query via HTTPS".to_string(),
    safe_browsing_delegated_to_chromium: true,
  })
}

pub fn analyze_redirect_chain(hops: &[String], max_hops: usize) -> RedirectAnalysis {
  let limit = max_hops.max(1);
  let mut seen = HashSet::with_capacity(hops.len());
  let mut has_loop = false;
  let mut has_https_downgrade = false;
  let mut saw_https = false;

  for hop in hops {
    let trimmed = hop.trim();
    if trimmed.is_empty() {
      continue;
    }
    let lower = trimmed.to_ascii_lowercase();
    if lower.starts_with("https://") {
      saw_https = true;
    } else if lower.starts_with("http://") && saw_https {
      has_https_downgrade = true;
    }
    if !seen.insert(lower) {
      has_loop = true;
    }
  }

  let hop_count = hops.len();
  let too_many = hop_count > limit;
  let safe_to_proceed = !has_loop && !has_https_downgrade && !too_many;

  let reason = if has_loop {
    "Redirect loop detected".to_string()
  } else if has_https_downgrade {
    "HTTPS-to-HTTP downgrade redirect detected".to_string()
  } else if too_many {
    format!("Redirect chain exceeded limit of {limit} hops")
  } else {
    "Redirect chain within safe bounds".to_string()
  };

  RedirectAnalysis {
    safe_to_proceed,
    hop_count,
    has_loop,
    has_https_downgrade,
    reason,
  }
}

pub fn analyze_download_safety(
  filename: &str,
  mime_type: &str,
  source_url: &str,
) -> DownloadSafetyReport {
  let clean_name = filename.trim().to_ascii_lowercase();
  let parts: Vec<&str> = clean_name.split('.').filter(|s| !s.is_empty()).collect();
  let ext = parts.last().copied().unwrap_or("").to_string();

  let is_executable_ext = EXECUTABLE_EXTENSIONS.contains(&ext.as_str());
  let has_double_extension = parts.len() >= 3
    && is_executable_ext
    && BENIGN_LEADING_EXTENSIONS.contains(&parts[parts.len() - 2]);

  let is_apk_mime = mime_type.contains("android.package-archive")
    || mime_type.contains("x-msdownload")
    || mime_type.contains("x-executable");

  let cleartext_executable =
    (is_executable_ext || is_apk_mime) && source_url.trim().to_ascii_lowercase().starts_with("http://");

  if has_double_extension {
    return DownloadSafetyReport {
      suspicious: true,
      risk_level: SecurityRiskLevel::Warning,
      extension: ext,
      has_double_extension: true,
      reason: "Masqueraded double-extension executable file detected".to_string(),
    };
  }

  if cleartext_executable {
    return DownloadSafetyReport {
      suspicious: true,
      risk_level: SecurityRiskLevel::Warning,
      extension: ext,
      has_double_extension: false,
      reason: "Executable or package downloaded over unencrypted HTTP".to_string(),
    };
  }

  if is_executable_ext || is_apk_mime {
    return DownloadSafetyReport {
      suspicious: true,
      risk_level: SecurityRiskLevel::Advisory,
      extension: ext,
      has_double_extension: false,
      reason: "Executable package requires user awareness before opening".to_string(),
    };
  }

  DownloadSafetyReport {
    suspicious: false,
    risk_level: SecurityRiskLevel::Safe,
    extension: ext,
    has_double_extension: false,
    reason: "No local file-type warning triggered".to_string(),
  }
}

fn extract_host(url: &str) -> String {
  let without_scheme = url
    .split_once("://")
    .map(|(_, rest)| rest)
    .unwrap_or(url);
  let authority = without_scheme.split('/').next().unwrap_or("");
  let host_port = authority.rsplit('@').next().unwrap_or("");
  host_port
    .split(':')
    .next()
    .unwrap_or("")
    .trim()
    .to_ascii_lowercase()
}

fn has_suspicious_punycode(host: &str) -> bool {
  host.split('.').any(|label| label.starts_with("xn--"))
}

fn percent_encode_query(input: &str) -> String {
  let mut out = String::with_capacity(input.len() * 2);
  for b in input.bytes() {
    match b {
      b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'~' => {
        out.push(b as char);
      }
      b' ' => out.push('+'),
      _ => {
        out.push_str(&format!("%{b:02X}"));
      }
    }
  }
  out
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn blocks_javascript_and_file_uris() {
    let js = validate_and_classify_url("javascript:alert(1)").unwrap();
    assert!(!js.allow_navigation);
    assert_eq!(js.classification, DomainClassification::BlockedDangerousScheme);

    let file = validate_and_classify_url("file:///etc/passwd").unwrap();
    assert!(!file.allow_navigation);
    assert_eq!(file.risk_level, SecurityRiskLevel::Blocked);
  }

  #[test]
  fn upgrades_bare_domain_to_https_and_flags_http() {
    let domain = validate_and_classify_url("example.com/docs").unwrap();
    assert_eq!(domain.normalized_url, "https://example.com/docs");
    assert_eq!(domain.classification, DomainClassification::TrustedHttps);
    assert!(domain.safe_browsing_delegated_to_chromium);

    let http = validate_and_classify_url("http://insecure.example.org").unwrap();
    assert_eq!(http.risk_level, SecurityRiskLevel::Warning);
  }

  #[test]
  fn detects_redirect_downgrade_and_loops() {
    let downgrade = analyze_redirect_chain(
      &[
        "https://bank.example".to_string(),
        "http://bank.example/login".to_string(),
      ],
      10,
    );
    assert!(!downgrade.safe_to_proceed);
    assert!(downgrade.has_https_downgrade);

    let loop_res = analyze_redirect_chain(
      &["https://a.test".to_string(), "https://a.test".to_string()],
      10,
    );
    assert!(!loop_res.safe_to_proceed);
    assert!(loop_res.has_loop);
  }

  #[test]
  fn detects_double_extension_malware_trick() {
    let report = analyze_download_safety("invoice.pdf.apk", "application/pdf", "https://cdn.test/f");
    assert!(report.suspicious);
    assert!(report.has_double_extension);
    assert_eq!(report.risk_level, SecurityRiskLevel::Warning);
  }
}
