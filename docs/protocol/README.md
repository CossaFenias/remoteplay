# Session and transport contract

M2.1 implements the Wi-Fi channel model over connected loopback sockets with synthetic payloads. The [contract tests](../../crates/transport/tests/contract.rs) use pre-authorised fixtures. The lifecycle below also describes future endpoint work. USB, discovery, identity management and real streams remain outside this milestone.

## M8.1 live Desktop attachment

Use the M6.1 fixed-length authenticated channel with request and acknowledgement type 8. It replaces the previous input slot. Type 7 never accepts a Desktop report through its reader. Validate video and Desktop (mask 9), active owner, source, peer, bridge, route, heartbeat, sequence and attachment identity. The reply to a normal heartbeat only advertises bit 3 after the current primary-monitor sender has delivered a frame. Existing peers without request type 8 cannot open a Desktop channel.

The 12-byte payload contains kind, held mouse buttons (left 1 and right 2), held modifiers (Ctrl 1, Alt 2 and Shift 4), Windows virtual key and two signed little-endian i32 fields X and Y. Kind 0 updates held state only. Kind 1 carries relative movement up to 4096 per axis. Kind 2 carries absolute positions in 0–65535 across the encoded image. Kind 3 is an allowlisted virtual key stroke. Kind 4 carries one Unicode scalar in X with no held controls. Kind 5 is vertical wheel movement in X, bounded to 1200. Unused fields must be zero. Never repeat movement, wheel, key strokes or text in a heartbeat. Reset on queue overflow and retire stale reports as in M6.1. The Windows sink releases held inputs on retirement.

## M6.1 live input attachment

Use a separate TCP connection over LAN or the current ADB reverse tunnel. This live path prioritises ordered button transitions over datagram loss tolerance. The M2.1 synthetic Postcard contract below remains separately tested. A fresh Noise NK handshake protects the connection. Request type 7 uses the 65-byte pairing request, with the 32-byte owner at offset 1 and remaining bytes zero. The host requires an approved lease, current route, matching peer, live video and effective permission bits 0 and 2. Only the newest attachment remains active. The authenticated response contains byte 7. Rejection closes this connection only.

Each subsequent encrypted record has 36 bytes, including 16 bytes of authentication overhead. Plaintext is a little-endian u64 sequence starting at one followed by a 12-byte Xbox snapshot. Offsets within the snapshot are 0 for u16 button mask, 2 and 3 for unsigned LT and RT, then 4, 6, 8 and 10 for signed i16 LX, LY, RX and RY. Y increases upwards. Button bits 0–3 are up, down, left and right. Bits 4–10 denote Start, Back, LS, RS, LB, RB and Guide. Bit 11 is reserved. Bits 12–15 are A, B, X and Y. Reject opposing directions and stale sequences.

Android submits changed reports immediately, refreshing unchanged state approximately every 48 ms. The 32-entry queue resets to neutral on overflow. A report aged 200 ms in that queue retires the writer. A 200 ms receive deadline covers complete reports including partial reads. Cancellation attempts a final neutral report. The device worker resets and removes the target on termination. TCP buffering and native driver execution preclude a hard end-to-end latency guarantee.

## Version 1 wire format

Each record starts with 20 authenticated bytes. Offsets 0–7 carry a big-endian session ID. Bytes 8–11 are revision 1, sender (host 0 or client 1), lane (control 0, input 1, video 2, audio 3) and reserved zero. Bytes 12–19 carry a big-endian per-direction, per-lane sequence starting at one. The RustCrypto ChaCha20-Poly1305 nonce is bytes 8–19. The full header is associated data. Ciphertext ends in a 16-byte tag. Use a fresh independent 32-byte session key for every attachment, including reconnects. Never restart a counter with the same key. Retire the session before exhaustion. The test keys have no identity value. Production pairing must establish both peer identity and new key material before attachment.

- TCP prefixes each encrypted record with its big-endian u16 length excluding the prefix. Cap plaintext at 4096 bytes. Require consecutive authenticated sequences. Close on any error including an incomplete frame. Socket timeouts are two seconds per blocking operation. They do not impose a whole-session deadline.
- Control plaintext starts with bootstrap revision 1 and one exact Postcard value. [Control](../../crates/protocol/src/lib.rs) fixes declaration order. Variant indices start at zero, unsigned values use base-128 varints except raw u8, signed axes use ZigZag varints, arrays have fixed length. Keyframe generation 300 encodes as hex `01 08 ac 02`. Reject trailing bytes, unknown variants and revisions. Statistics use microseconds since a local monotonic origin. Never subtract cross-device timestamps.
- UDP accepts only newer authenticated sequences per lane. Reject duplicates, reordered packets and oversized units. Input uses a separate socket and one absolute Postcard snapshot of up to 17 bytes. Media datagrams fit 1200 bytes including overhead. Each has a big-endian u32 generation, a keyframe byte and 1–1159 synthetic payload bytes. Audio continues through video changes. A new video generation starts with a fresh decoder. A gap before a dependent unit requires a reliable keyframe request. Coalesce further requests for 250 ms on a monotonic clock while waiting. FEC and selective retry await measurements.

## Negotiation and ownership

Both endpoints must support the common bootstrap. Validate the advertised protocol ranges independently of the application version triples. Report local and peer builds plus required protocol 1 on mismatch. To update offline, transfer a compatible verified build to the incompatible endpoint, install it and repeat negotiation. Missing a required flag rejects the session. Intersect optional flags and discard unknown bits. Audio, logical gamepad and optional desktop input occupy bits 0–2. The synthetic game session requires audio and gamepad. Every session requires common selectable video.

Each H.264 or HEVC mask uses bits 0–4 for 720p30, 720p60, 1080p30, 1080p60 and 1440p60. Bit 5 is automatic 480p30 only. Supply codec preference from future measurements. Keep the requested mode when applying a lower mode. Source IDs and switch request IDs are opaque. The M9.2 extension below defines source enumeration and switching.

One [session owner](../../crates/core/src/session.rs) serialises reservation, approval, negotiation and shutdown. The adapter must cancel on denial or expiry, stop workers and drop sockets and queued inputs. Use fresh session IDs. [Transport](../../crates/transport/src/lib.rs) assigns separate socket owners to control, priority and media. Keep blocking calls off UI threads. A multiplexed writer can stage eight video payloads and one newest input snapshot. Input wins at the next record boundary. Already written TCP bytes cannot be overtaken.

## M4.1 Wi-Fi audio attachment

Use the authenticated media request type 4 with profile byte 35 set to 2 for audio or 1 for AVC. Issue separate ephemeral UDP sockets and keys. The authenticated heartbeat uses byte 34 for video subscription and byte 35 for audio subscription. Removing either subscription cancels only its sender. Check lease, peer, generation and effective permission bit 1 for audio. Pause or host lock drops both attachments. Mobile interruption masks out all resources. Opted-in background use requests only bit 1.

Each audio lane record carries generation 1, a zero key flag, a big-endian u64 timestamp in microseconds and one complete 10 ms Opus packet. Limit Opus payloads to 400 bytes. The current 128 kbit/s encoder emits 160 bytes. Both senders use the same host generation origin including after a surface replacement. JNI copies only a complete unit and packs timestamp and length as for video. Operations -7, -8 and -9 attach, read and detach audio respectively. Use matching internal builds. Earlier profiles have no Opus subscription.

## M5.1 ADB transport

The reverse mapping exposes device TCP 47985. The host sends its 32-byte public identity first. Probes close without sending a credential. On attachment, verify that key against the selected identity and use the existing Noise NK channel. Initial discovery relies on trusted local ADB. Never send a PIN on the LAN. The [decision record](../decisions/M5.1.md) describes the trust boundary and device selection.

In the encrypted 65-byte admission request, opcode 5 supplies the six ASCII PIN digits in bytes 36–41. Opcode 6 requests migration on the destination path using the current 32-byte owner. Request 1 refreshes only the selected path. Status 1 waits for confirmation, 2 accepts, 3 reports busy, 4 reports expiry or exhausted attempts and 5 rejects. Renewing the invitation invalidates outstanding attempts. A migration preserves the lease generation and invalidates old attachments. Dispatch is suspended until the next accepted heartbeat. Device trust, host pause and lock restrictions still apply.

Opcode 4 with zero media port selects a TCP attachment on the USB listener. Use the same fresh media key and profile fields as Wi-Fi. Reuse the accepted connection after the encrypted reply. Prefix each sealed media record with a big-endian u16 byte count capped at 1200. A partial frame failure requires a fresh attachment. JNI operations -10, -11 and -12 handle PIN admission, probe and migration respectively. A USB-only guest cannot supply an arbitrary fallback IP.

## Channel plan

### M3.2 temporary host restrictions

The three-byte encrypted admission reply keeps status and trust unchanged. In the second byte, bits 0–5 remain the effective resource mask. Bit 6 announces host pause on an approved session. Mask that bit out before testing permissions. A paused host retires the current video attachment and returns zero resources. The client removes the Surface and retains playback intent while paused. It may reattach only after the host clears pause and image access is still granted. Lock and revocation take priority. Mute removes bit 1 and input lock removes bits 2 and 3. Neither modifies saved trust.

### M3.1 internal Wi-Fi attachment

An approved client with image access opens a separate pinned Noise connection. Its encrypted 65-byte request carries opcode 4, the 32-byte owner, a big-endian UDP port, profile 1 (AVC 1280 × 720 at 60 Hz) and 29 reserved zero bytes. The 34-byte encrypted response plaintext contains the server UDP port and a new random 32-byte media key. The server takes the address from the authenticated TCP peer. A denied request closes the connection. The ordinary heartbeat uses byte 34 for active viewing. A cleared flag retires the attachment.

Each fresh pair of connected sockets uses the M2.1 Video lane with fixed session and generation fields of 1 scoped to its single-use key. Every fragment carries a big-endian u64 monotonic presentation time in microseconds and u32 total unit length, followed by up to 1147 Annex B bytes. Only the first fragment of an IDR sets the key flag. Authenticated consecutive records within a frame supply fragment ordering. Discard stale or incomplete data. Cap assembly at 512 KiB and 90 ms. A reference gap requests a fresh attachment and IDR over TCP. This internal profile does not negotiate audio, HEVC, input or USB.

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

## M9.1 internal video extension

For the authenticated video offer and operation 1 heartbeat, bytes 36 through 39 carry an unsigned big-endian word. Other operations, especially invitations, audio and PIN, keep their existing layouts. The host scopes the word to the current video offer.

| Bits | Meaning |
|---|---|
| 0–5, 6–11 | AVC and HEVC decoder masks in the established profile order |
| 12–14 | Preferred profile index 0–4 |
| 15–19 | Manual Mb/s or zero for automatic |
| 20, 21 | Reference loss on reattachment, decoder limitation |
| 22–29 | Explicit retry counter modulo 256 |
| 30 | Extension advertised |

Only effective quality permission allows remote preference, manual rate or explicit retry changes. The host independently validates local overrides and caps rates. An unmarked peer receives legacy 720p60 AVC with no header change.

Each authenticated video fragment retains its 12-byte prefix. For negotiated video, the low 20 bits of the length word hold the bounded byte count. The upper 12 bits hold the applied tag. Bits 0–2 of the tag are mode 0–5, bit 3 selects HEVC, bits 4–8 carry target Mb/s and bits 9–11 carry the reason (0 normal, 1 local, 2 network, 3 decoder, 4 unsupported mode). All fragments in an access unit must agree. A zero tag represents legacy 720p60 AVC. JNI operation -17 updates the next offer and heartbeat. Operation -18 reads the last tag on the sole video consumer after -5 returns a complete unit. The PTS, audio stream and packet capacity stay unchanged.

## M10.2 diagnostic extension

With a matching internal build, JNI operation -20 performs a synchronous authenticated heartbeat on the client worker. Request byte 49 is zero normally, one for a probe and two for a probe with a host visual marker. Require an approved operation 1 with the catalogue extension and effective image permission. No coordinates or key codes travel on this path. The host sets trust-byte bit 6 only when sending the extra diagnostic record. Clear that bit and the catalogue marker before interpreting trust.

After the usual catalogue send one encrypted 32768-byte plaintext (32784 bytes on the wire). Its first big-endian u16 is the latest attachment worker time in whole milliseconds plus one, zero for unknown. All remaining bytes are synthetic zeros. JNI returns zero on unavailable probes. A positive result packs RTT plus one in bits 0–15, useful kb/s in 16–39 and the host word in 40–55. No persistent identifiers are added. See [measurement limits](../decisions/M10.2.md).

## M9.2 source catalogue and video epochs

Use matching internal builds. The authenticated heartbeat (operation 1) advertises extension 1 in byte 40. Bytes 41–44 carry a requested positive ID or zero for a query. Bytes 45–48 contain the last observed source epoch. All integers in this extension are big-endian. One synchronous exchange is outstanding per client. The exchange, expected epoch and target identify the request. Only accept offered IDs with both image and source rights. A stale or denied request receives the authoritative snapshot.

On approval the host marks bit 7 of the trust byte and follows the usual encrypted response with an encrypted 396-byte body (412 bytes with authentication). Mask out the marker before reading trust. Return zeros without image access. Header words are epoch, selection and the M10.1 metrics slot (previously zero). Bytes 8–9 carry fresh capture FPS. The host leaves bytes 10–11 zero. After authentication the client places its local heartbeat RTT p95 in milliseconds at 10–11 for JNI only. Both are big-endian u16 values encoded as one plus the measurement capped at 65534. Zero means unavailable. See [sampling rules](../decisions/M10.1.md). Zero selects the counter and 0xffffffff suspends capture. Up to 32 records follow. Each contains a u32 ID, u32 kind (1 display, 2 primary, 3 window), u16 width and u16 height. Zero ID pads unused slots. Never transmit titles, handles or process IDs. JNI -19 copies the latest snapshot and can queue one selection for the next heartbeat.

Every changed selection or loss increments the epoch and retires the previous video and input slots. Audio retains its independent attachment. The video offer echoes the epoch in bytes 45–48 and requires an exact match. Never accept an attachment for a lost source. The new slot has a fresh key. A selection reply confirms host choice. A decoded frame on that attachment confirms actual playback. Android polls at 300 ms during streaming and discards earlier epochs. Desktop permission is effective only after a monitor has produced video.
