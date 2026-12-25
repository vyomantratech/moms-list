# Voice calls: alpha06 troubleshooting and verification

## What changed
- Supabase still carries the one-off offer/answer, not the voice stream. Its existing 30-second incoming offer and daily call allowance are unchanged.
- WebRTC now waits for ICE gathering completion where possible, rather than using the old 5-second partial-SDP fallback. A bounded fallback allows up to 12 seconds; an incoming answer reserves time inside the existing offer expiry. A description without an audio candidate fails explicitly.
- The caller sees a separate 30-second media connection window after the answer is acknowledged. The connected timer starts after the WebRTC peer connection (ICE and DTLS) is established, not merely when Supabase acknowledges the answer. Microphone/audio-output errors and connection failures now have separate messages. A transient disconnection gets a short grace period.
- The call signaling queue is separated from chat/file uploads. No schema or call allowance changes are needed for these foreground call fixes. Optional push is a separate integration. The outgoing sound is two short platform ringback bursts with a pause; incoming remains whatever ringtone the receiver selected.

## Two-phone validation (no additional service or cost)
1. Install the same updated APK on two phones, sign into two accepted contacts, and grant microphone permission on each. Keep the app visible on both devices. Use an ordinary shared Wi-Fi network (not guest Wi-Fi with device isolation), turn off VPNs for this test, and initially avoid Bluetooth accessories.
2. Call in both directions. Verify incoming ring, answer, outgoing sound stopping on answer, "Connecting audio" becoming an elapsed timer, audio both ways, mute/unmute, speaker/earpiece switching, and hangup on both devices.
3. Decline, cancel before answer, and let one call expire. No ringtone or ringback should continue. Answer one call near expiry; verify a clear expiration instead of a stuck call.
4. Start a chat photo upload before a call to check that call signaling is not delayed behind file transfers.
5. Repeat the call across independently connected networks (e.g. one Wi-Fi, one already available mobile data connection). Compare connection results. If it fails, note the visible message and whether each phone showed the connected timer. Do not share raw SDP, ICE addresses, access tokens, or audio recordings.
6. Confirm silent/vibrate/DND and the selected incoming device ringtone are unchanged, and that the repeating outgoing cadence stops on focus/lifecycle changes. Background call delivery requires the separate [FCM setup](FCM_SETUP.md) and device test.

## What STUN cannot fix
The app currently uses Google's public STUN endpoint. STUN discovers candidate addresses but does not relay a voice stream. If the phones are behind incompatible NATs, cellular CGNAT, network isolation, or a firewall, the offer and incoming ringtone can succeed while media fails. This is a known architectural limitation, not evidence that every failure has that cause. Same-network calls may also be blocked by an isolated Wi-Fi configuration.

Official references: [WebRTC peer connections](https://webrtc.org/getting-started/peer-connections), [TURN relays](https://webrtc.org/getting-started/turn-server).

For dependable calls beyond a shared Wi-Fi network, plan a company-operated TURN relay (such as coturn) on existing authorized public infrastructure or procure a relay only after approval. Open and test the necessary relay ports, use a valid TLS certificate and a firewall, and measure voice traffic/bandwidth. Provide short-lived TURN URLs, usernames and credentials through an authenticated company endpoint; the app can then add them to its WebRTC ICE server list. Never embed permanent TURN credentials in the APK, code repository or public settings, and do not use unknown public free relay credentials. This change does **not** provision TURN, add paid usage, or promise connectivity on every network. Android 36 still uses the existing foreground microphone permissions and service; the test does not require new broad permissions.

## Optional managed relay (staged)

The Android client can now request optional ephemeral Cloudflare TURN credentials from the company Edge Function and falls back to STUN within a bounded wait if not configured. See [staged relay activation and safeguards](../supabase/staged/README-turn.md). No provider credentials, billing changes or service activation are included. Real calls across networks still require an approved, configured relay and two-phone verification.
