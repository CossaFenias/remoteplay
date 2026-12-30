#!/usr/bin/env bash
# Invoked only by the manual, GitHub-hosted core job.
set -euo pipefail
[[ "${GITHUB_ACTIONS:-}" == true && "${RUNNER_ENVIRONMENT:-}" == github-hosted ]]
tools="$(rustc --print sysroot)/lib/rustlib/x86_64-unknown-linux-gnu/bin"
mkdir -p target/coverage
export LLVM_PROFILE_FILE="$PWD/target/coverage/%p-%m.profraw"
RUSTFLAGS="-C instrument-coverage" cargo test --locked --lib --tests --no-run --message-format=json \
    -p remoteplay-core -p remoteplay-protocol -p remoteplay-transport > target/tests.json
mapfile -t files < <(jq -r 'select(.profile.test == true and .executable != null) | .executable' target/tests.json)
objects=()
(( ${#files[@]} >= 4 ))
for file in "${files[@]}"; do
    objects+=(-object "$file")
    "$file"
done
"$tools/llvm-profdata" merge -sparse target/coverage/*.profraw -o target/results.profdata
"$tools/llvm-cov" report "${objects[@]}" -instr-profile=target/results.profdata \
    -ignore-filename-regex='(/rustc/|/\.cargo/|/tests/|/tests.rs$)' crates/{core,protocol,transport}/src/*.rs | tee target/coverage.txt
awk '/^TOTAL/ { found=1 } /^TOTAL|session.rs/ && $10+0 < 80 { exit 1 } END { if (!found) exit 1 }' target/coverage.txt
