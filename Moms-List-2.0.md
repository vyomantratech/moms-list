# Mom’s List 2.0 · Talk while you shop

**Vyomantra Technologies · Android prototype · Product brief, 24 December 2026**

You’re at the shop. Amma adds tomatoes to the family basket and leaves a voice note saying how ripe they should be. You call her from the conversation. She adds milk while you tick off the tomatoes. You both stay in the same list throughout the call.

That’s the experience we’re building.

[Android builds](https://github.com/vyomantratech/moms-list/actions/workflows/moms-debug.yml) · [Product icon filenames](android/app/src/main/assets/product-icons/icon-manifest.csv) · [Android setup](android/README.md)

## Test the alpha

**[Download the Android 2.0 alpha04 ZIP](https://github.com/vyomantratech/moms-list/actions/runs/51573765320/artifacts/17762262867)** · [Matching Hostinger files](https://github.com/vyomantratech/moms-list/actions/runs/51573765320/artifacts/17762662076) · [Build and checks](https://github.com/vyomantratech/moms-list/actions/runs/51573765320)

Sign in to GitHub to download the ZIP. Extract `app-debug.apk`. Use two test phones and separate accounts. Keep important local baskets backed up. A different debug signature can prevent an in-place update. Uninstalling erases local data.

1. Open **Contacts** and choose a username on each phone. On the first, choose **Add a contact → Username or profile link**. On the second, accept the request. The QR code and profile link offer another way to request contact.
2. Open a conversation, send a message and long-press it to reply, react or forward. Use **+** for photos. Tap the microphone, grant access and hold the record button. Slide left to cancel or up to lock. Release to send. Notes can be up to 45 seconds. Play it in the conversation, seek and change speed.
3. Tap **+** to create a shared list for the other account. Alternatively join a household through **Contacts → Groups**. Add tomatoes, tap the pencil and choose **Record a voice note**. The same editor lets you remove the note.
4. Keep both apps open and tap the phone icon in the shared basket. Select an accepted member. Answer on the other phone, then choose **Shopping list** on the call screen. Add milk on one phone and tick tomatoes on the other.
5. Test locked-screen alerts separately with **Profile → Group notifications → Start live shopping**. This is a temporary session. Mobile OS restrictions and connectivity can delay it.

**Pilot limitations.** Audio is direct WebRTC with STUN. No paid relay or Firebase push is configured. Restrictive networks may prevent a call. Leave the apps open for initial call tests. A receiver with only an email or Google account can opt into verified email discovery. Phone matching needs a verified number. The picker processes a single contact detail. A match request sends its hash, which still requires privacy protection. The current limit is 15 minutes per participant per UTC day. The team can change it in the private server settings.

## What carries forward

The starting point is Vyomantra’s **v0.4.3** Android app. We’re keeping the app ID `com.vyomantra.momslist`, the green and mint palette, dark mode, rotating welcome quotes, email and Google sign-in, profiles, shared baskets, one-use invites, notes, photos and trip history. The catalogue stays hidden until someone types. English and Tamil come first, followed by Hindi, Kannada, Telugu and Malayalam. Some labels and product names still need translation.

## Alpha04 layout

- **Chats** opens with your shopping name, the current list and its progress. The conversation list shows timestamps and unread indicators. People can shop privately without choosing a username.
- **Lists** groups active, sent, received and locally finished lists. Add a new list with the centre **+**. To buy includes active shared lists, so the four counts need not add up. Check off an item to move it to Bought. Finish the trip to archive it on this phone.
- **Contacts** holds accepted contacts, requests, invitations, QR codes and household management. A local nickname changes how a contact appears on this phone only. Use Profile to manage discovery.
- **Profile** shows your picture and cached shopping activity. Green and mint are the defaults. Choose Berry to try the founder’s colours and use Replay intro to see the welcome screen again.

## What we’re building

The table describes the intended experience. The alpha is for testing and feedback. See the limits above before distributing it.

| Area | Experience |
| --- | --- |
| Shopping | Keep personal lists usable offline. Show changes to an open shared basket promptly. Merge edits to different products and preserve a recovery copy for conflicting changes. |
| Chats | Private conversations and group chats with replies, reactions, forwarding, read receipts, typing indicators, pictures and links back to a shared list. |
| People | Find a username, share a profile link or QR code, or opt into contact discovery. Review requests, block unwanted contact and report abuse. Keep unverified phone numbers out of discovery. |
| Voice notes | Hold to record, slide to cancel or lock, then play at different speeds. Attach a message directly to a product or send it in chat. |
| Calls | Call one accepted contact over the internet. Answer or decline, mute, change audio output, see missed calls and keep shopping with compact call controls. |
| Motion | Rounded panels, circular progress, a central create button, tactile feedback and short transitions. Prioritise legibility, reduced motion and low-memory devices. |

## How lists and conversations fit together

A conversation should take you back to the right household. A direct chat should never give someone silent access to a group. A stalled call should never prevent you from buying groceries. The first test is two people on separate phones adding and ticking different items at the same time.

## Cost and privacy

- Target **₹0 in additional service charges** for the prototype. Keep existing Supabase authentication and avoid paid SMS login. Calls use Wi-Fi or mobile data. No paid upgrades are authorised.
- Apply a configurable per-person calling allowance. The team will decide the final limit after testing. Protect shopping access when a call reaches its limit.
- Ask for microphone access when recording or calling. Calls are never recorded. Voice messages are intentionally saved for playback. Contact discovery must be optional.
- Firebase push delivery requires team setup. Test with locked phones and real mobile data before claiming reliable background ringing. Direct voice connections can fail on restrictive networks without a relay.
- Keep private keys and server tokens out of the APK, repository and logs. Use test data during the pilot.

## Founder artwork

Keep one placeholder basket per product until the artwork is ready. The [icon folder](android/app/src/main/assets/product-icons/) already has a [filename manifest](android/app/src/main/assets/product-icons/icon-manifest.csv) covering 4,024 products. Drop the matching artwork there, rebuild and check it in search and the shopping list. No code edit is needed for each icon.

## Pilot checklist

1. Verify existing login, offline lists, dark mode, group links, local history and search on a low-cost Android phone.
2. With two accounts, test accepting and declining requests, group access, replies, forwarding, photos, voice notes, blocked contacts and account switching.
3. Start a call between Wi-Fi and mobile data. Open the same basket, edit different items, check mute and Bluetooth, lock the phone, hang up and check the call log.
4. Test a declined call, a missed call, an expired invite, poor connectivity and an exhausted allowance. Verify the microphone is released.
5. Pilot with 10–20 families before a wider release. Review usage, translations, privacy disclosures, signing and support with the team.

Group calls, video, budget tracking and paid infrastructure are deferred.

**Project lead** · Roobin S. · Head of Project Management, Vyomantra Technologies

## Test coverage

Alpha04 passed the Android 11 and Android 15 emulator checks. [See the phone screenshots](https://github.com/vyomantratech/moms-list/actions/runs/51573765320/artifacts/17762803252). The Android 11 checks start with a synthetic household, exercise inbox filtering, conversation navigation, contacts, the new-list sheet, received lists, a photo note, shopping, Profile, palette switching and Tamil persistence. Android 15 checks the inline voice control, named list isolation, quantity parsing, contact links, local WebRTC negotiation and product alerts during an active background session.

The [build and emulator run](https://github.com/vyomantratech/moms-list/actions/runs/51573765320) includes basket merge tests, synthetic Android shopping flows and a local audio-only WebRTC offer/answer exchange. The database checks cover contact consent, member access, message replies, reactions, unread state, private media, blocking and daily call limits. None of these tests establish two-way sound quality or background delivery on real phones.

Web requests from the build runner received HTTP 403 at the Hostinger site. The tested local handoff script and JSON are packaged together for the alpha04 signing certificate. A previous certificate is insufficient for this build. Keep any other required fingerprints when updating the site's association file.

## Engineering handoff

Use the [Android project](android/) with Java 17, Android SDK 35 and Gradle 8.11.1. The 2.0 instructions here supersede the earlier 0.4.x setup notes. Apply every [database migration](supabase/migrations/) in filename order on a fresh test project. The existing Vyomantra project has the household, family, inbox and list dashboard migrations applied. Do not run the household setup a second time. Set the publishable key through `MOMS_SUPABASE_KEY`. For a different project update the base URL in [Cloud.java](android/app/src/main/java/com/vyomantra/momslist/Cloud.java) and the CI provider check as well.

- The private inbox function accepts `lists` to return membership-scoped summaries and `new_list` for a fresh shared room between accepted contacts. [Rollback tests](supabase/tests/lists.sql) check access boundaries, list counts, timestamps and note exclusion.
- The Android client uses native Java views, WebRTC audio, ZXing QR codes and an OkHttp WebSocket. The private channel carries refresh events. The app retrieves protected content through authenticated SQL functions. The nine-second fallback is still available.
- Stable product IDs and an optional AAC voice payload follow the original eight fields in each basket row. Use the same app generation on both phones. A 0.4.x edit can drop fields it does not recognise. Each basket accepts up to 600 entries and approximately 2.2 MB, including photos and audio. An independent copy can include those attachments.
- The conversation view loads 40 messages at a time. Text, media, reports and call metadata live on Supabase. This pilot has no end-to-end encrypted chat or automatic media retention policy. Use non-sensitive data and review retention, abuse handling and storage before wider release.
- Calling is internet only. Both participants consume the daily allowance. The server uses the smaller remaining allowance and expires unanswered offers after 30 seconds. The first pilot uses 900 seconds per UTC day in `ml_private.call_settings`. The app does not provision paid services.
- Reports are stored for manual review. Blocking ends direct contact. It does not remove either member from an existing household.
- Run `gradle :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` from the Android directory. The [rollback SQL checks](supabase/tests/) require a disposable Supabase-compatible test database. Never put test user data or service credentials in the public repository.
