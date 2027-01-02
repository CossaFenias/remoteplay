//! Shared, platform-independent application identity.

/// Product name used by both endpoints.
pub const PRODUCT: &str = "RemotePlay-RS";

/// Application version, independent from the wire protocol version.
pub const VERSION: &str = env!("CARGO_PKG_VERSION");

pub mod quality;
pub mod session;

#[cfg(test)]
mod tests;

#[cfg(feature = "local-data")]
pub mod data;
