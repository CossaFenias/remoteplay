# Session and transport contract

This is a behavioural contract. Define field encodings, message limits, units, timeouts and compatibility fixtures in M2.1 before implementing both endpoints.

| Channel | Wi-Fi | USB through authorised ADB |
|---|---|---|
| Session control | Reliable TCP | Reliable TCP tunnel |
| Video and audio | UDP media | Framed media over TCP |
| Input | Separate priority channel | Dedicated logical queue with priority |

Use established authenticated, encrypted channels bound to the same session. Keep discovery separate from authorisation. Do not rely on a discovered name or address as identity.

## Lifecycle

1. Advertise availability. First Wi-Fi access uses a one-time QR renewed every 120 seconds and Windows approval. USB uses a six-digit PIN valid for 120 seconds after ADB authorisation.
2. Reserve one session. Negotiate protocol compatibility, supported codecs and profiles, source, audio, controller and six permissions. Reject missing essentials and disable unavailable optional features.
3. Start media only after authorisation. Tag stream changes with a generation. Confirm source and quality actually applied. Ignore stale events. Distinguish desired quality from active quality and automatic 480p30 contingency.
4. During a handoff neutralise inputs, preserve preferences, authenticate the new transport and retire the old one. Ask before changing to USB. On cable loss prefer previously authorised Wi-Fi when enabled. Retry for at most 30 seconds.
5. Apply host pause, lock, call, critical heat and background restrictions independently. Never replay queued actions on resume. Revocation and emergency stop cancel reconnection and release resources.

## Required fixtures

Test cross-version compatibility, truncated input, expiry, host denial, second client, permission changes, competing source selections, stale media, input interruption and repeated shutdown. See [acceptance criteria](../testing/README.md).
