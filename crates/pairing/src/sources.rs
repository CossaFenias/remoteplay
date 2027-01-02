//! Source catalogue bound to the authenticated lease. No OS handles or titles on wire.
use super::*;

/// One header and at most 32 records.
pub const SIZE: usize = 396;
/// Lost selection. Zero is the explicit test pattern.
pub const LOST: u32 = u32::MAX;

/// Anonymous entry. Host-local keys are never reused within a session.
#[derive(Clone, Copy, Default, PartialEq, Eq)]
pub struct Source {
    /// Opaque positive number.
    pub id: u32,
    /// 1 monitor, 2 primary, 3 window.
    pub kind: u32,
    /// Physical image width.
    pub width: u16,
    /// Physical image height.
    pub height: u16,
    /// Host explicitly offered this entry for remote selection.
    pub allowed: bool,
}

/// Single selection with a monotonically changing video epoch.
#[derive(Default, Clone)]
pub struct Catalog {
    /// Current user choice.
    pub active: u32,
    /// Attachment epoch.
    pub epoch: u32,
    /// Local entries.
    pub rows: Vec<Source>,
}

impl Gate {
    fn change_source(&mut self, id: u32) {
        if self.sources.active != id {
            self.sources.active = id;
            self.sources.epoch = self.sources.epoch.wrapping_add(1);
            self.video = None;
            self.desktop_ready = false;
            self.pad = pad::Slot::default();
        }
    }

    pub(super) fn source_reply(&mut self, request: &[u8; 65]) -> [u8; SIZE] {
        let mut out = [0; SIZE];
        let rights = self.effective();
        if rights & 1 == 0 {
            return out;
        }
        let can_select = rights & 16 != 0;
        let wanted = u32::from_be_bytes(request[41..45].try_into().unwrap());
        let epoch = u32::from_be_bytes(request[45..49].try_into().unwrap());
        if can_select
            && epoch == self.sources.epoch
            && self
                .sources
                .rows
                .iter()
                .any(|s| s.allowed && s.id == wanted)
        {
            self.change_source(wanted);
        }
        out[..4].copy_from_slice(&self.sources.epoch.to_be_bytes());
        out[4..8].copy_from_slice(&self.sources.active.to_be_bytes());
        if let Some(video) = &self.video {
            out[8..10].copy_from_slice(&video.capture.to_be_bytes());
        }
        for (slot, s) in out[12..].chunks_exact_mut(12).zip(
            self.sources
                .rows
                .iter()
                .filter(|s| s.id == self.sources.active || (can_select && s.allowed)),
        ) {
            slot[..4].copy_from_slice(&s.id.to_be_bytes());
            slot[4..8].copy_from_slice(&s.kind.to_be_bytes());
            slot[8..10].copy_from_slice(&s.width.to_be_bytes());
            slot[10..12].copy_from_slice(&s.height.to_be_bytes());
        }
        out
    }
}

impl Host {
    /// Read a bounded copy for local UI or CLI.
    pub fn sources(&self) -> Catalog {
        self.gate.lock().unwrap().sources.clone()
    }

    /// Refresh enumeration without silently selecting a replacement.
    pub fn publish(&self, generation: u64, mut rows: Vec<Source>) {
        let mut g = self.gate.lock().unwrap();
        if generation != g.generation {
            return;
        }
        rows.truncate(32);
        for item in &mut rows {
            item.allowed = g.sources.rows.iter().any(|s| s.id == item.id && s.allowed);
        }
        if g.sources.active != 0 && !rows.iter().any(|s| s.id == g.sources.active) {
            g.change_source(LOST);
        }
        g.sources.rows = rows;
    }

    /// Select locally, or toggle permission for one listed item.
    pub fn choose(&self, generation: u64, id: u32, toggle: bool) -> bool {
        let mut g = self.gate.lock().unwrap();
        if generation != g.generation || g.effective() & 1 == 0 {
            return false;
        }
        if id != 0 || toggle {
            let Some(row) = g.sources.rows.iter_mut().find(|s| s.id == id) else {
                return false;
            };
            if toggle {
                row.allowed = !row.allowed;
                return true;
            }
        }
        g.change_source(id);
        true
    }

    /// Suspend only the failed epoch.
    pub fn lost_source(&self, generation: u64, epoch: u32) {
        let mut g = self.gate.lock().unwrap();
        if generation == g.generation && epoch == g.sources.epoch && g.sources.active != 0 {
            g.change_source(LOST);
        }
    }
}

impl Client {
    /// Read the last authenticated snapshot, and optionally schedule one selection.
    pub fn sources(&mut self, wanted: u32) -> &[u8; SIZE] {
        if wanted != 0 {
            self.selection = wanted;
        }
        &self.catalog
    }
}
