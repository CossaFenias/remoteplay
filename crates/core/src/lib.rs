//! Shared, platform-independent application identity.

/// Product name used by both endpoints.
pub const PRODUCT: &str = "RemotePlay-RS";

/// Application version, independent from the future wire protocol version.
pub const VERSION: &str = env!("CARGO_PKG_VERSION");
