# Mom’s List 2.0 · Talk while you shop

**Vyomantra Technologies · Android 2.0.0-alpha06 · Build 14 · 25 December 2026**

Amma adds tomatoes to the family basket and leaves a voice note describing how ripe they should be. At the shop, you call her from the conversation. She adds milk while you tick off the tomatoes. Both of you can keep shopping during the call.

[README](Readme.md) · [Test the alpha](#test-the-alpha) · [Pilot checklist](#pilot-checklist) · [Test coverage](#test-coverage) · [Engineering handoff](#engineering-handoff)

## Test the alpha

All three CI jobs passed for the polished alpha06 revision (build 14). The artifacts below are the latest verified build and include Firebase configuration.

[**Download the Android ZIP**](https://github.com/vyomantratech/moms-list/actions/runs/51754951355/artifacts/17835543913) · [Emulator screenshots](https://github.com/vyomantratech/moms-list/actions/runs/51754951355/artifacts/17836438476) · [Matching website files](https://github.com/vyomantratech/moms-list/actions/runs/51754951355/artifacts/17836216902) · [Unsigned AAB](https://github.com/vyomantratech/moms-list/actions/runs/51754951355/artifacts/17835478685) · [Build results](https://github.com/vyomantratech/moms-list/actions/runs/51754951355)

Use two phones, two test accounts and the same `app-debug.apk` from the ZIP. Sign in to GitHub to download it. If a different debug certificate prevents an update, save any important lists before removing an older build. Uninstalling clears local data.

### Two-phone walkthrough

Start with both apps open. Use a disposable list called **For dinner** so no existing household loses a shopping list.

1. **Keep a list private.** On phone A, tap **+ → My lists**. Create **Private test** and add `2 kg rice`. Check that A shows rice with quantity 2 and unit kg. The list should stay off phone B.
2. **Connect the accounts.** On each phone, choose a username in **Contacts**. On A, select **Add a contact → Username or profile link** and enter B’s username. On B, accept under **Contacts → Requests**. Both accounts should be able to start a chat. Check that B still cannot see A’s private list.
3. **Start a shared list.** On A, tap **+**, choose B, enter **For dinner** and tap **Create and share**. Add tomatoes. On B, open **Lists → Received → For dinner** and add milk. Both phones should show two items after sync. A can find the list under **Sent**.
4. **Check progress.** Tick tomatoes on A. Leave milk unchecked. Both phones should show **1/2**, with tomatoes under **Bought**.
5. **Try voice and photos.** Send a short voice note and a photo from A in chat. On B, play, pause, seek and change speed inside the conversation. Open the photo, zoom in and close it.
6. **Shop during a call.** On A, tap the phone icon in the shared list and choose B. Answer on B, tap **Shopping list** and add bread while talking. Check that both people hear each other and see the new item. Try mute and **Minimize**, then hang up.
7. **Test a background alert.** On B, enable **Group notifications** in Profile and allow Android notifications. Sync the shared list and lock the screen. Add a new product on A. Record whether B gets an alert and how long it takes. Regular background checks depend on Android and may take 15 minutes or longer. The company Firebase sender is live; one targeted generic push was confirmed on a locked phone. Use two phones to verify every alert type and call ringing.

For a separate invite test, create a temporary group in **+ → Groups → New group** and send B a new invitation. B should see a prompt before joining through the app link. Try the same link again to check one-use behaviour. See [invitation help](SHARE.md) if the browser opens.

> [!WARNING]
> **Finish trip** saves a copy on the phone that finishes the trip. It clears a shared basket for everyone after sync. Use only the disposable list for this check. Look for the saved copy in **Lists → Finished** or open the clock icon for History.

## What carries forward

The app keeps the original Android package, `com.vyomantra.momslist`, along with email and Google sign-in, shopping profiles, welcome quotes, notes, photos and trip history. The catalogue appears only as you type. The interface supports English, Tamil, Hindi, Kannada, Telugu and Malayalam. Some labels and product names still need translation.

## Alpha06 layout

- **Chats** opens with your shopping name, the current list and its progress. The conversation list shows timestamps and unread indicators. People can shop privately without choosing a username.
- **Lists** groups active, sent, received and locally finished lists. Add a new list with the centre **+**. Check off an item to move it to Bought. Finish the trip to archive it on this phone.
- **Contacts** holds accepted contacts and requests; create or manage groups from the plus menu or a group conversation. Share your profile and QR from Profile. A local nickname changes how a contact appears on this phone only. Use Profile to manage discovery.
- **Profile** shows your picture and cached shopping activity. Berry red and gold is the default; Green / Mint is optional. Cycle between the available colour themes in Profile; the device controls light and dark appearance.

## What we’re building

The team can use these behaviours to evaluate the preview. The [test coverage](#test-coverage) section separates automated results from checks that still need physical phones.

| Area | Experience |
| --- | --- |
| Shopping | Keep personal lists usable offline. Show changes to an open shared basket promptly. Merge edits to different products and preserve a recovery copy for conflicting changes. |
| Chats | Private conversations and group chats with replies, reactions, forwarding, read receipts, typing indicators, pictures and links back to a shared list. |
| People | Find a username, share a profile link or QR code, or opt into contact discovery. Review requests, block unwanted contact and report abuse. Keep unverified phone numbers out of discovery. |
| Voice notes | In chat, hold to record for up to 45 seconds. Slide left to cancel or up to lock. Play at 1×, 1.5× or 2×. To attach audio to a product, tap its pencil and choose **Record a voice note**. |
| Calls | Call one accepted contact over the internet. Answer or decline, mute, change audio output, see missed calls and keep shopping with compact call controls. |
| Motion | Rounded panels, circular progress, a central create button, tactile feedback and short transitions. Prioritise legibility, reduced motion and low-memory devices. |

## How lists and conversations fit together

The centre **+** opens **New list for…**. Choosing **My lists** keeps the new list on this device. Choosing an accepted contact starts a separate shared list. A contact request alone grants no access to an existing household. To share an existing household basket, use **Group info → Share invitation**.

**To buy** includes active private and shared lists. **Sent** and **Received** are filters on shared lists, so adding all four counters will double-count some lists. **Finished** shows trips archived on this phone. A one-use copy link adds items to the recipient’s personal basket without joining them to the original group.

## Cost and privacy

- Target **₹0 in additional service charges** for the prototype. Keep existing Supabase authentication and avoid paid SMS login. Calls use Wi-Fi or mobile data. No paid upgrades are authorised.
- Each participant has **15 minutes per UTC day** for internet calls. A call can use only the smaller remaining allowance of the two people. The final allowance is open for review.
- New Google accounts choose a permanent username during their first profile setup; existing accounts keep their usernames. Use 3–24 letters, digits or underscores, starting with a letter. Long-press a contact and choose **Name on this phone** for a private nickname.
- Contact discovery is optional. Matching sends a hash of one selected detail and requires a verified email address or phone number. Treat that hash as sensitive. The app does not upload the full address book.
- The app asks for microphone access when recording or calling. It saves voice messages for playback and does not record calls.
- Calls use direct WebRTC with STUN. Restrictive networks can prevent a connection. Optional TURN support is included but disabled without authorized relay configuration. Retest the fixed direct-call polling first; restrictive networks may still require the relay. Alpha06 includes optional FCM push, subject to [FCM setup](android/FCM_SETUP.md). While the app is open, incoming calls can ring and outgoing calls have a short repeating ringback cadence. The audio timer begins only on connected media; see [calling tests](android/CALLING_TEST.md). Online locked-screen/closed-app calls are a required physical-phone test once push is configured. It cannot guarantee delivery when force-stopped, offline or permissions are denied. Regular Android background checks can take 15 minutes or longer.
- Keep private keys and server tokens out of the APK, repository and logs. Use test data during the pilot.

## Founder artwork

| Asset | Where to put it | What to check after rebuilding |
| --- | --- | --- |
| Illustrated momlist logo | [branding/](branding/) as `momlist.webp`, `image(20261224-104329).webp` or `momlist.png` | Launcher, welcome screen and sign-in. Alpha06 prefers the transparent PNG refinement, with a berry adaptive-icon background; the original founder artwork remains in the repository. |
| Product artwork | [product-icons/](android/app/src/main/assets/product-icons/) using the exact [manifest filename](android/app/src/main/assets/product-icons/icon-manifest.csv) | Search suggestions, list previews and item rows. Missing images use the basket. |

The manifest reserves 4,024 product filenames. Follow the [export instructions](android/app/src/main/assets/product-icons/README.md) for individual icons. The app logo and product icons are independent.

## Pilot checklist

- [ ] Run the two-phone walkthrough on a low-cost Android phone and a second device. Check email and Google sign-in, offline edits, restart, dark mode and account switching.
- [ ] Repeat the call across Wi-Fi and mobile data. Check the earpiece, speaker, Bluetooth, lock screen and microphone release after hang-up.
- [ ] Test declined and missed calls, exhausted allowance, blocked contacts and expired invitations. Check that a stalled call leaves shopping available.
- [ ] Verify the deployed invitation link with the correct signing certificate. Test both joining a household and importing a separate copy.
- [ ] Review artwork, translations, privacy disclosures, media retention, usage and support before inviting 10–20 families to a wider pilot.

When reporting a defect, include the build, Android version, device, network, app state, steps, expected behaviour and actual result. Remove real messages, email addresses, invitation codes and account details from screenshots.

Group calls, video, budget tracking and paid infrastructure are deferred.

## Test coverage

| Check | Result | Scope |
| --- | --- | --- |
| [Android 13 emulator](https://github.com/vyomantratech/moms-list/actions/runs/51754951355) | Passed | Sign-in screens, terms, shopping and note UI, system light/dark and palette selection, local persistence and Tamil |
| Android 16 emulator | Passed | Original photo byte/rotation/size tests, terms and profile setup, branded dialogs, info headers, sliding indicator, invitation handoff, offline notifications, one-shot push actions, default alert preferences, compact Profile/Groups, call motion, real voice-note playback progress/pause/completion, no persistent Undo, and separate networked candidate-bearing WebRTC offer/answer |
| APK and unsigned AAB | Passed | Build 14, API 36, Firebase client configuration verified, 16 KB native library and ZIP alignment checks |
| [Database checks](supabase/tests/) | Passed in rollback tests | Contact consent, member access, list boundaries, replies, reactions, unread state, private media, blocking and daily call limits; staged private FCM queue and authorization |
| Live invitation domain | Passed for prior APK | Team deployed the matching web bundle, HTTP 200 returned for association, join and delete-account, and user confirmed invite links work. New debug builds may have a different signer. |
| FCM live sender | Passed targeted test | Private queue, service credential, webhook HTTP 200 and one locked-screen message alert verified 25 December. Genuine call alerts remain to be tested. |
| Two physical phones | Pending | Two-way audio quality, Bluetooth routing, real background delivery and cross-network syncing |

The [tested app source](https://github.com/vyomantratech/moms-list/tree/c7e3e234e7166f518845f5b33a1606128a25fa7a) and [preview artifacts](https://github.com/vyomantratech/moms-list/actions/runs/51754951355) belong together. If you use a later build, take its website package from the same run. Preserve other required certificate fingerprints.

## Engineering handoff

1. Open the [Android project](android/) with Java 17, Android SDK 36 and Gradle 8.11.1. See [Android setup](android/README.md) for sign-in callbacks.
2. Set the publishable key through `MOMS_SUPABASE_KEY`. For a different Supabase project, update the base URL in [Cloud.java](android/app/src/main/java/com/vyomantra/momslist/Cloud.java) and the [provider check](.github/workflows/moms-debug.yml).
3. On a fresh test project, apply the [database migrations](supabase/migrations/) in filename order. The existing Vyomantra project already has the household, family, inbox and list dashboard migrations. Do not repeat the household setup.
4. Run `gradle :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:bundleRelease` from the Android directory. Use a disposable Supabase-compatible database for the [rollback SQL checks](supabase/tests/).

### Data and access

- The private inbox function accepts `lists` to return membership-scoped summaries and `new_list` for a fresh shared room between accepted contacts. [Rollback tests](supabase/tests/lists.sql) check access boundaries, list counts, timestamps and note exclusion.
- The Android client uses native Java views, WebRTC audio, ZXing QR codes and an OkHttp WebSocket. The private channel carries refresh events. The app retrieves protected content through authenticated SQL functions. The nine-second fallback is still available.
- Stable product IDs and an optional AAC voice payload follow the original eight fields in each basket row. Use the same app generation on both phones. A 0.4.x edit can drop fields it does not recognise. Each basket accepts up to 600 entries and approximately 2.2 MB of list metadata, legacy inline photos and audio. Original posted photos up to 10 MiB are stored separately on the device; large shared originals require the staged private Storage migration and test deployment.
- The conversation view loads 40 messages at a time. Text, media, reports and call metadata live on Supabase. This pilot has no end-to-end encrypted chat or automatic media retention policy. Use non-sensitive data and review retention, abuse handling and storage before wider release.
- Calling is internet only. Both participants consume the daily allowance. The server uses the smaller remaining allowance and expires unanswered offers after 30 seconds. The first pilot uses 900 seconds per UTC day in `ml_private.call_settings`. The app does not provision paid services.
- Reports are stored for manual review. Blocking ends direct contact. It does not remove either member from an existing household.

**Project lead** · Roobin S. · Head of Project Management, Vyomantra Technologies

## Alpha06 changes & release gates

The main branch targets smoother interactions on Android 12 and 13 onward without intentionally excluding older Android devices.

- Bottom navigation uses a persistent yellow selection indicator that moves between tabs; transitions, dialogs and progress indicators are eased and respect animation preferences.
- New Google accounts choose their own display name, optional shopping nickname and unique username before using the app. Existing accounts and email registration are preserved.
- Original-quality list photos, group/contact information, profile-photo sharing and call ringing should be tested with two disposable accounts. Any new private database or storage setup must be verified in a separate test environment before production rollout.
- The profile hides developer diagnostic controls. Terms acceptance, account deletion request, and privacy link are included; the [Play checklist](PLAY-RELEASE-CHECKLIST.md) covers deployment and review.
- Firebase Cloud Messaging support and a private push worker are included. The company Firebase client JSON is verified in CI; the private queue, server-only credentials, sender and webhook are live. A locked-screen test message arrived. Test screen-off calls with both phones registered. No plan or billing changes have been made. No existing notification backend is replaced by this preview. [FCM setup](android/FCM_SETUP.md)
