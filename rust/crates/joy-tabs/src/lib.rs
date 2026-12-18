#![forbid(unsafe_code)]

use serde::{Deserialize, Serialize};
use thiserror::Error;

#[derive(Debug, Error)]
pub enum TabError {
  #[error("tab `{0}` not found")]
  NotFound(String),
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum TabLifecycleState {
  Active,
  Background,
  Hibernated,
  Private,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct TabRecord {
  pub id: String,
  pub title: String,
  pub url: String,
  pub group_id: Option<String>,
  pub state: TabLifecycleState,
  pub is_private: bool,
  pub last_active_ms: u64,
}

#[derive(Debug, Clone, Default)]
pub struct TabCoordinator {
  tabs: Vec<TabRecord>,
  active_tab_id: Option<String>,
}

impl TabCoordinator {
  pub fn add_tab(&mut self, mut tab: TabRecord, make_active: bool) {
    if tab.is_private {
      tab.state = TabLifecycleState::Private;
    } else if make_active {
      tab.state = TabLifecycleState::Active;
    }
    if make_active {
      self.demote_current_active();
      self.active_tab_id = Some(tab.id.clone());
    }
    self.tabs.push(tab);
  }

  pub fn activate_tab(&mut self, id: &str, now_ms: u64) -> Result<(), TabError> {
    if !self.tabs.iter().any(|t| t.id == id) {
      return Err(TabError::NotFound(id.to_string()));
    }
    self.demote_current_active();
    self.active_tab_id = Some(id.to_string());
    if let Some(tab) = self.tabs.iter_mut().find(|t| t.id == id) {
      tab.last_active_ms = now_ms;
      tab.state = if tab.is_private {
        TabLifecycleState::Private
      } else {
        TabLifecycleState::Active
      };
    }
    Ok(())
  }

  /// Selects background tabs to hibernate keeping at most `max_live_tabs` in memory.
  pub fn select_hibernation_candidates(&self, max_live_tabs: usize) -> Vec<String> {
    let keep = max_live_tabs.max(1);
    let mut live_background: Vec<&TabRecord> = self
      .tabs
      .iter()
      .filter(|t| {
        Some(t.id.as_str()) != self.active_tab_id.as_deref()
          && !matches!(t.state, TabLifecycleState::Hibernated)
      })
      .collect();

    if live_background.len() + 1 <= keep {
      return Vec::new();
    }

    live_background.sort_by_key(|t| t.last_active_ms);
    let excess = (live_background.len() + 1).saturating_sub(keep);
    live_background
      .into_iter()
      .take(excess)
      .map(|t| t.id.clone())
      .collect()
  }

  /// Private tabs are strictly excluded from persistent session restoration snapshots.
  pub fn export_restorable_tabs(&self) -> Vec<TabRecord> {
    self.tabs.iter().filter(|t| !t.is_private).cloned().collect()
  }

  fn demote_current_active(&mut self) {
    if let Some(prev_id) = &self.active_tab_id {
      if let Some(prev) = self.tabs.iter_mut().find(|t| &t.id == prev_id) {
        if !prev.is_private && prev.state == TabLifecycleState::Active {
          prev.state = TabLifecycleState::Background;
        }
      }
    }
  }
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn private_tabs_are_never_exported_to_persistent_restore_snapshot() {
    let mut coord = TabCoordinator::default();
    coord.add_tab(
      TabRecord {
        id: "t1".into(),
        title: "Docs".into(),
        url: "https://example.org".into(),
        group_id: None,
        state: TabLifecycleState::Active,
        is_private: false,
        last_active_ms: 100,
      },
      true,
    );
    coord.add_tab(
      TabRecord {
        id: "t2".into(),
        title: "Secret".into(),
        url: "https://private.test".into(),
        group_id: None,
        state: TabLifecycleState::Private,
        is_private: true,
        last_active_ms: 200,
      },
      false,
    );
    let exported = coord.export_restorable_tabs();
    assert_eq!(exported.len(), 1);
    assert_eq!(exported[0].id, "t1");
  }

  #[test]
  fn selects_oldest_inactive_tabs_for_hibernation() {
    let mut coord = TabCoordinator::default();
    for (id, ts, active) in [("t1", 10, false), ("t2", 5, false), ("t3", 30, true)] {
      coord.add_tab(
        TabRecord {
          id: id.into(),
          title: id.into(),
          url: "https://example.com".into(),
          group_id: None,
          state: TabLifecycleState::Background,
          is_private: false,
          last_active_ms: ts,
        },
        active,
      );
    }
    assert_eq!(coord.select_hibernation_candidates(1), vec!["t2", "t1"]);
  }
}
