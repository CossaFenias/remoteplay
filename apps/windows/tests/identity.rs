//! Verify that the executable links the workspace's shared identity.

use std::process::Command;

#[test]
fn server_reports_the_package_version_and_exits() {
    let output = Command::new(env!("CARGO_BIN_EXE_remoteplay"))
        .arg("--version")
        .output()
        .expect("start the server build probe");
    assert!(output.status.success());
    assert!(output.stderr.is_empty());
    assert_eq!(
        String::from_utf8(output.stdout).unwrap().trim(),
        format!("RemotePlay-RS Server {}", env!("CARGO_PKG_VERSION"))
    );
}
