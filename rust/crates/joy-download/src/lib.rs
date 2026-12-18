#![forbid(unsafe_code)]

use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use thiserror::Error;

#[derive(Debug, Error)]
pub enum DownloadError {
  #[error("expected hex sha256 mismatch: expected {expected}, actual {actual}")]
  ChecksumMismatch { expected: String, actual: String },
  #[error("invalid range request when server does not advertise Accept-Ranges: bytes")]
  RangeNotSupported,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum DownloadTaskState {
  Queued,
  Downloading,
  Paused,
  Verifying,
  Completed,
  Failed,
  Cancelled,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct ByteRangeChunk {
  pub index: u8,
  pub start_byte: u64,
  pub end_byte_inclusive: u64,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DownloadMetrics {
  pub progress_percent: u8,
  pub speed_bytes_per_sec: u64,
  pub eta_seconds: Option<u64>,
}

/// Only permits HTTP Range segmentation when server explicitly supports `Accept-Ranges: bytes`
/// and reports a known positive `Content-Length`.
pub fn plan_http_range_chunks(
  content_length: u64,
  accept_ranges_bytes: bool,
  desired_segments: u8,
) -> Result<Vec<ByteRangeChunk>, DownloadError> {
  if !accept_ranges_bytes || content_length == 0 {
    return Err(DownloadError::RangeNotSupported);
  }
  let segments = desired_segments.clamp(1, 6);
  let min_parallel_bytes = 512 * 1024; // Avoid wasteful multiple connections for small files
  let actual_segments = if content_length < min_parallel_bytes {
    1
  } else {
    segments
  };

  let chunk_size = content_length / u64::from(actual_segments);
  let mut out = Vec::with_capacity(usize::from(actual_segments));
  let mut offset = 0u64;

  for idx in 0..actual_segments {
    let end = if idx == actual_segments - 1 {
      content_length - 1
    } else {
      offset.saturating_add(chunk_size).saturating_sub(1)
    };
    out.push(ByteRangeChunk {
      index: idx,
      start_byte: offset,
      end_byte_inclusive: end,
    });
    offset = end.saturating_add(1);
  }
  Ok(out)
}

pub fn compute_download_metrics(
  downloaded_bytes: u64,
  total_bytes: u64,
  elapsed_ms: u64,
) -> DownloadMetrics {
  let progress_percent = if total_bytes == 0 {
    0
  } else {
    ((downloaded_bytes.min(total_bytes).saturating_mul(100)) / total_bytes) as u8
  };

  let speed_bytes_per_sec = if elapsed_ms == 0 {
    0
  } else {
    downloaded_bytes.saturating_mul(1_000) / elapsed_ms
  };

  let remaining = total_bytes.saturating_sub(downloaded_bytes);
  let eta_seconds = if total_bytes > 0 && speed_bytes_per_sec > 0 {
    Some((remaining + speed_bytes_per_sec - 1) / speed_bytes_per_sec)
  } else {
    None
  };

  DownloadMetrics {
    progress_percent,
    speed_bytes_per_sec,
    eta_seconds,
  }
}

pub fn sha256_hex(bytes: &[u8]) -> String {
  let digest = Sha256::digest(bytes);
  let mut out = String::with_capacity(digest.len() * 2);
  for b in digest {
    out.push_str(&format!("{b:02x}"));
  }
  out
}

pub fn verify_sha256_checksum(bytes: &[u8], expected_hex: &str) -> Result<(), DownloadError> {
  let actual = sha256_hex(bytes);
  let expected = expected_hex.trim().to_ascii_lowercase();
  if actual != expected {
    return Err(DownloadError::ChecksumMismatch { expected, actual });
  }
  Ok(())
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn rejects_range_chunks_when_server_does_not_support_ranges() {
    let err = plan_http_range_chunks(10_000_000, false, 4).unwrap_err();
    assert!(matches!(err, DownloadError::RangeNotSupported));
  }

  #[test]
  fn splits_large_file_into_contiguous_byte_ranges() {
    let chunks = plan_http_range_chunks(4_000_000, true, 4).unwrap();
    assert_eq!(chunks.len(), 4);
    assert_eq!(chunks[0].start_byte, 0);
    assert_eq!(chunks[3].end_byte_inclusive, 3_999_999);
    for w in chunks.windows(2) {
      assert_eq!(w[0].end_byte_inclusive + 1, w[1].start_byte);
    }
  }

  #[test]
  fn verifies_sha256_integrity() {
    let payload = b"joy-browser-download-test";
    let hex = sha256_hex(payload);
    assert!(verify_sha256_checksum(payload, &hex).is_ok());
    assert!(verify_sha256_checksum(payload, "0000").is_err());
  }

  #[test]
  fn computes_progress_and_eta() {
    let metrics = compute_download_metrics(500_000, 1_000_000, 2_000);
    assert_eq!(metrics.progress_percent, 50);
    assert_eq!(metrics.speed_bytes_per_sec, 250_000);
    assert_eq!(metrics.eta_seconds, Some(2));
  }
}
