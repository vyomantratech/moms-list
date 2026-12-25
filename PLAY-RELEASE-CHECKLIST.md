# Mom’s List — Google Play release readiness

Reviewed 25 December 2026 for alpha06 (build 14). All three [CI jobs](https://github.com/vyomantratech/moms-list/actions/runs/51735360503) passed; this is a test candidate, not an approved Play release.

## Before testing

- [x] API 36 compile/target configured; AGP 8.10.1 with existing Gradle 8.11.1. Install platform 36 in CI. Keep Java 17 and min SDK 24.
- [x] Add a clearly labelled **Profile → Account → Delete account** request action, with a deliberate confirmation and server receipt. It must authenticate the signed-in owner, and the client never holds an admin secret.
- [x] Require explicit, per-account current Terms of Service and community-rules acceptance before normal signed-in posting features, including Google profile setup. Store the version locally; decline permits sign-out and account deletion. Add terms link in Profile. Bump the app revision when approved terms change. Older clients and direct API calls do not inherit this UI gate.
- [x] Add a separately accessible website path at `/delete-account/` with a direct request method to the existing privacy-page mailbox; add app privacy-policy link. The Cloudflare/hosting ZIP (historically named Hostinger-preview) includes the deletion page.
- [x] Build unsigned release AAB in CI; do not submit this artifact without the team's proper upload-key signing and a version code above the last uploaded version.
- [x] Check 64-bit native ELF segment alignment of the actual AAB and 16 KB zip alignment of the debug APK. This is critical with bundled WebRTC. Do not disable this check if it fails: update the affected dependency and retest.
- [ ] Apply account-deletion request migration to staging, then production only after testing/approval. Verify signed-in user can request once, repeated request has identical receipt, anonymous/cross-user access fails, cancellation sends nothing, offline failure doesn't show success.
- [ ] Deploy and verify public HTTPS /delete-account/ on the domain, without needing the app to request deletion. Check the support inbox is monitored. Update and review actual privacy/retention text at /privacy (current text covers account and lists, but chat, contact discovery, audio/call, report and storage changes must be audited against the shipped code). Link it from the listing and the app.
- [ ] Verify Android 16 insets/IME, rotation and tablets, active call microphone start/stop and live-shopping service timeout, permission refusal, notification visibility, network loss, app links and Google/email login. Run on 16 KB hardware/emulator in addition to alignment checks. Do not claim this passes until tested on these devices.

- [x] Activate the reviewed FCM backend with server-only credentials; verify authenticated webhook and one targeted locked-phone message push.
- [ ] Verify genuine locked-screen call ringing, answer/decline, expiry, permissions and real two-phone audio/delivery. See [FCM setup](android/FCM_SETUP.md). Google Play approval and cross-network audio are still unverified.

## Genuine deletion processing (mandatory operational release gate)

Both app and website are **requests**, not immediate deletions. A designated privacy operator must own both queues and confirm receipt, verify identity when needed, and fulfill requests promptly according to the published retention/deletion policy. Do not silently ignore requests. The app queues only verified signed-in account IDs using the server-side Auth identity; no password, token or personal data is in the receipt. Users requesting outside the app can email the verified published support address without installing the app. Confirm ownership via their registered email or another appropriate proof; never ask them for their password or OTP. Agree a real response and fulfillment time and publish it before launch.

For authorized operators only, use a read-only dashboard/query to check pending requests, e.g.:

```sql
select d.request_id, d.requested_at, d.user_id, u.email
from ml_private.account_deletion_requests as d
join auth.users as u on u.id=d.user_id
order by d.requested_at;
```

Handle one verified request at a time. Review associated data including user profile and directory, owned lists, membership, invite tickets, chat threads/posts/reactions/read markers, blocks/reports, call signaling records, and any new storage buckets/metadata. Data embedded in shared-room JSON documents, snapshots, forwarded content or copied records can outlive the account and needs a specific retention/removal decision, not just a cascade. Do not delete unrelated users' shared records; remove or anonymize the requesting user's personal contributions where appropriate. Identify and remove user-owned storage objects through the authenticated admin Storage API before deleting the Auth account as required; reconcile any in-progress shared-group ownership and transfers. Revoke sessions, then perform hard Auth deletion through the server-only admin API, with safeguards against stale JWT access and re-creation. Verify every intended target and cascade; communicate any legitimate exceptions and completion. The queue's foreign key removes its request row once the Auth user is deleted. Keep only approved minimal completion/retention records, not credential data. Tell users how to erase private data on other devices; copies recipients saved independently may remain. **No deletion, automated worker or production mutation was executed as part of this patch.** If team cannot operate this workflow, do not mark deletion compliant or submit to production.

## Play Console tasks (separate from code)

- [ ] Complete identity/account and developer verification; choose app signing enrollment and securely store upload credentials. Upload a properly signed, versioned AAB to a testing track.
- [ ] Enter public privacy URL and deletion URL; complete Data safety using actual data paths and SDK disclosures. Account identifiers, email/name, user-generated lists and messages, profile/list/chat photos, voice notes, call metadata, optional contact discovery, diagnostics/hosting logs Firebase Installation IDs, push preference/notification metadata and any other SDK/provider data are audit candidates. Distinguish data transmitted off device, required vs optional collection, purpose, retention, encryption, deletion and whether shared. Do not tick categories purely from permissions or this checklist.
- [ ] Complete App access with durable testing instructions and reviewer-accessible credentials for the signed-in features. Provide a working demo account and explain sign-in and invite flow. Never put a real user's password in the repo.
- [ ] Declare foreground service types used (microphone for voice calls and data sync for the retained live-shopping diagnostic/service path (not exposed in the normal Profile)). Show the actual user-initiated flow, persistent notifications and stop behavior, including required demonstration videos. Verify all merged permissions from the release AAB and remove only permissions not used; document microphone runtime permission and notifications consent.
- [ ] Complete content rating/target audience, ads, UGC declarations, and policy review for chatting/photos/voice. Review and approve the public Terms and in-app community rules, and keep the published policy consistent with the rules users actually accept. The updated UI gates posting before acceptance; validate sign-out/decline, changed version, account switching, Google onboarding, deep links and restoration. Maintain real block/report and staffed moderation workflows, escalation, triage and timely response; admission criteria and staffed moderation are not satisfied by buttons alone. Verify contact discovery doesn't upload address books unexpectedly. Verify no sensitive broad-storage, call log or SMS permissions are introduced.
- [ ] If the developer's account is subject to the closed testing gate for new personal accounts, fulfill the current tester/day requirement shown in Play Console and apply for production access; internal tests are not a substitute. Run the Play pre-launch report and fix all significant issues.
- [ ] Review store listing content, permissions, screenshots, accessibility, language, ratings, contact and policy/retention URLs; keep branding consistent. Confirm Play app signing certificate used for website App Links, not debug or upload key.

## Official references

- [Target API policy](https://support.google.com/googleplay/android-developer/answer/11926878)
- [Account deletion](https://support.google.com/googleplay/android-developer/answer/13327111) and [User data policy](https://support.google.com/googleplay/android-developer/answer/10144311)
- [App content / review declarations](https://support.google.com/googleplay/android-developer/answer/9859455)
- [Foreground service policy](https://support.google.com/googleplay/android-developer/answer/16559646)
- [16 KB memory page size](https://developer.android.com/guide/practices/page-sizes)
- [AGP 8.10 compatibility](https://developer.android.com/build/releases/agp-8-10-0-release-notes)

Temporary compatibility: MainActivity retains its existing custom back navigation using the Android 16 opt-out. Migrate to the predictive-back API and test gesture navigation before broader production rollout.
