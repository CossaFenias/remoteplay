# Acceptance plan

Run the task-specific AT-M tests in the [roadmap](../ROADMAP.md) and trace results to the [requirements](../REQUIREMENTS.md). For AT-DOC inspect the nine prompt sections, roadmap links, requirement coverage, progress log and Git policy. Check agent behaviour again at each delivery.

AT-M0.0 verifies the [observed baseline](../design/AUDIT.md). For subsequent UI tasks follow [visual acceptance](../design/VISUAL_ACCEPTANCE.md) and record each exception separately.

## Execution boundary

Follow the [remote build policy](../COMPILACAO.md). All compilation, including test binaries, runs exclusively on GitHub-hosted Actions runners. The commands below are full-build CI steps. Use only prebuilt artefacts for local device tests. AT-DOC checks explicit commit and push approval and the 100 MB local download threshold. A missing CI run stays pending.

## Automated and manual checks

- Run `cargo fmt --all -- --check`, `cargo clippy --workspace --all-targets --locked` and `cargo test --workspace --locked` on applicable targets. Split platform-only checks by target. Audit dependencies and licences. Compiler warnings block Beta and Stable.
- Require at least 80% unit-test coverage of the Rust core. Use line coverage as the initial reporting convention and document tooling, numerator, denominator and exclusions. Include protocol, lifecycle, authorisation, transport, input, native buffers and migration error paths.
- Run integration and end-to-end checks, Compose tests, Android instrumentation and physical device tests, Windows state/navigation checks and visual regression checks. Record real hardware separately from simulations.
- Use Windows 10 x64 and the reference Windows 11 machine, both Android ABIs at API 21 and the Galaxy A03 Core. Record versions, supported codecs, touch capacity and display refresh rate. Missing hardware stays pending with the required equipment listed.

## Measurement contract

Measure each supported profile and transport in a controlled moving scene. Record network conditions and warm-up. Ten-minute profile runs supplement the endurance tests. Preserve raw counts and the method used to derive percentiles.

| Decision | Pass condition | Measurement |
|---|---|---|
| Q254 | Geometry deviation ≤2 logical pixels | Compare matched reference sizes after density normalisation and inspect typography manually. |
| Q258–259 | ≥1 h continuous, plus 4 h before Stable | Record disconnects, sustained load, memory and thermal events. |
| Q260 | ≥58 average displayed FPS for a 60 FPS profile | Count distinct presented frames per elapsed second on suitable hardware and network. |
| Q261 | Visual median <40 ms and p95 <60 ms | Film the two displays together showing an advancing counter. Report camera frequency, sample size and uncertainty. RTT and input response are separate measurements. |
| Q262 | Frame loss <1% on a stable network | Compare expected transmitted frame IDs with distinct presented IDs over the same interval. Also report capture drops separately. |
| Q263 | ≤3 s | Authorisation complete to first displayed frame. |
| Q264 | ≤1 s | Monitor selection to first valid frame of the new source. |
| Q265 | ≤2 s | Quality request to first displayed frame with the applied profile. |
| Q266–267 | Memory stabilises after warm-up | Plot usage over time. Establish idle CPU and RAM baselines before setting budgets. |
| Q271–272 | At least five simultaneous touches where supported and 50 consecutive reconnect cycles | Exercise maximum hardware touch count and verify neutral state after each interruption. |

Exercise loss, latency, jitter, throughput drops, outages and transport changes. On Windows remove displays, change resolution, close a captured window, lock, sleep, switch audio devices and induce load. On Android test calls, rotations, lock, power saving, network transitions, memory pressure and simulated thermal states. Verify permission and pause precedence in every recovery path.

Copy [REPORT.md](REPORT.md) to a version-specific Markdown report. Record each failed, blocked or unmeasured criterion explicitly. Review performance, memory, concurrency and maintenance before closing a milestone.
