#![forbid(unsafe_code)]

use serde::{Deserialize, Serialize};
use thiserror::Error;

pub const CURRENT_SCHEMA_VERSION: u32 = 3;

#[derive(Debug, Error)]
pub enum StorageError {
  #[error("sensitive credential or cookie key `{0}` cannot be persisted in unencrypted DB")]
  ForbiddenSensitiveStorageKey(String),
  #[error("cannot downgrade schema from {from} to {to}")]
  InvalidMigrationOrder { from: u32, to: u32 },
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct SchemaMigration {
  pub version: u32,
  pub description: String,
  pub sql_statements: Vec<String>,
}

/// Validates preference/table keys to enforce zero-plaintext credential or cookie storage.
pub fn validate_storage_key_policy(key: &str) -> Result<(), StorageError> {
  let lower = key.trim().to_ascii_lowercase();
  const FORBIDDEN_PATTERNS: &[&str] = &[
    "password",
    "passwd",
    "cookie",
    "session_token",
    "auth_token",
    "refresh_token",
    "private_key",
  ];
  if FORBIDDEN_PATTERNS.iter().any(|p| lower.contains(p)) {
    return Err(StorageError::ForbiddenSensitiveStorageKey(key.to_string()));
  }
  Ok(())
}

pub fn migrations_from(current_version: u32) -> Result<Vec<SchemaMigration>, StorageError> {
  if current_version > CURRENT_SCHEMA_VERSION {
    return Err(StorageError::InvalidMigrationOrder {
      from: current_version,
      to: CURRENT_SCHEMA_VERSION,
    });
  }

  let all = vec![
    SchemaMigration {
      version: 1,
      description: "Create bookmarks, reading_list, and download_metadata tables".to_string(),
      sql_statements: vec![
        "CREATE TABLE IF NOT EXISTS schema_meta (version INTEGER PRIMARY KEY, updated_at INTEGER NOT NULL);".to_string(),
        "CREATE TABLE IF NOT EXISTS bookmarks (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, url TEXT NOT NULL, folder TEXT NOT NULL DEFAULT 'General', is_reading_list INTEGER NOT NULL DEFAULT 0, is_read INTEGER NOT NULL DEFAULT 0, sort_order INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL);".to_string(),
        "CREATE TABLE IF NOT EXISTS download_metadata (id INTEGER PRIMARY KEY AUTOINCREMENT, filename TEXT NOT NULL, url TEXT NOT NULL, sha256 TEXT, total_bytes INTEGER NOT NULL DEFAULT 0, received_bytes INTEGER NOT NULL DEFAULT 0, state TEXT NOT NULL, created_at INTEGER NOT NULL);".to_string(),
      ],
    },
    SchemaMigration {
      version: 2,
      description: "Add tab session restoration snapshots table".to_string(),
      sql_statements: vec![
        "CREATE TABLE IF NOT EXISTS tab_snapshots (tab_id TEXT PRIMARY KEY, group_id TEXT, title TEXT NOT NULL, url TEXT NOT NULL, state TEXT NOT NULL, sort_order INTEGER NOT NULL, last_active_at INTEGER NOT NULL);".to_string(),
      ],
    },
    SchemaMigration {
      version: 3,
      description: "Add safe key-value settings table with no credential storage".to_string(),
      sql_statements: vec![
        "CREATE TABLE IF NOT EXISTS safe_settings (setting_key TEXT PRIMARY KEY, setting_value TEXT NOT NULL, updated_at INTEGER NOT NULL);".to_string(),
      ],
    },
  ];

  Ok(
    all
      .into_iter()
      .filter(|m| m.version > current_version)
      .collect(),
  )
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn rejects_storing_passwords_or_cookies_in_storage() {
    assert!(validate_storage_key_policy("user_password_plain").is_err());
    assert!(validate_storage_key_policy("site_cookie_jar").is_err());
    assert!(validate_storage_key_policy("theme_id").is_ok());
  }

  #[test]
  fn computes_incremental_schema_migrations() {
    let pending = migrations_from(1).unwrap();
    assert_eq!(pending.len(), 2);
    assert_eq!(pending[0].version, 2);
    assert_eq!(pending[1].version, 3);
    assert!(migrations_from(99).is_err());
  }
}
