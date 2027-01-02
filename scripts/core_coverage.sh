#!/usr/bin/env bash
# Invoked only by the manual, GitHub-hosted core job.
set -euo pipefail
[[ "${GITHUB_ACTIONS:-}" == true && "${RUNNER_ENVIRONMENT:-}" == github-hosted ]]
tools="$(rustc --print sysroot)/lib/rustlib/x86_64-unknown-linux-gnu/bin"
mkdir -p target/coverage
export LLVM_PROFILE_FILE="$PWD/target/coverage/%p-%m.profraw"
RUSTFLAGS="-C instrument-coverage" cargo test --locked --lib --tests --no-run --message-format=json \
    -p remoteplay-core --features remoteplay-core/local-data -p remoteplay-protocol -p remoteplay-transport -p remoteplay-input -p remoteplay-pairing > target/tests.json
mapfile -t files < <(jq -r 'select(.profile.test == true and .executable != null) | .executable' target/tests.json)
objects=()
(( ${#files[@]} >= 5 ))
for file in "${files[@]}"; do
    objects+=(-object "$file")
    LLVM_PROFILE_FILE="$PWD/target/coverage/${file##*/}-%m.profraw" "$file"
    if [[ $(basename "$file") == remoteplay_core-* ]]; then
        "$tools/llvm-profdata" merge -sparse target/coverage/${file##*/}-*.profraw -o target/unit.profdata
        "$tools/llvm-cov" report "$file" -instr-profile=target/unit.profdata \
            -ignore-filename-regex='(/rustc/|/\.cargo/|/tests/|/tests.rs$)' | tee target/unit.txt
        awk '/^TOTAL/ { found=1; if ($10+0 < 80) exit 1 } END { if (!found) exit 1 }' target/unit.txt
    fi
done
test -s target/unit.txt
"$tools/llvm-profdata" merge -sparse target/coverage/*.profraw -o target/results.profdata
"$tools/llvm-cov" report "${objects[@]:1}" -instr-profile=target/results.profdata \
    -ignore-filename-regex='(/rustc/|/\.cargo/|/tests/|/tests.rs$)' | tee target/coverage.txt
awk '/^TOTAL/ { found=1 } /^TOTAL|session.rs/ && $10+0 < 80 { exit 1 } END { if (!found) exit 1 }' target/coverage.txt
