<p align="center">
  <img src="branding/momlist.png" width="104" height="104" alt="Mom’s List founder artwork">
</p>

<h1 align="center">Mom’s List</h1>

<p align="center">
  <em>Never forget what Mom said.</em><br>
  Android 7.0+ · v2.0.0-alpha06 · Vyomantra Technologies
</p>

<p align="center">
  <a href="https://momslist.vyomantratech.com/">Website</a> ·
  <a href="https://github.com/vyomantratech/moms-list/actions/workflows/moms-debug.yml">Android builds</a> ·
  <a href="https://momslist.vyomantratech.com/privacy">Privacy</a> ·
  <a href="https://momslist.vyomantratech.com/terms">Terms</a>
</p>

Mom’s List helps households plan a shop together. Keep a private list on your phone, share a new list with someone you trust, or shop from the same family basket while you talk. A photo or voice note can tell the shopper exactly which packet to pick up.

## Alpha06 preview

Alpha06 targets Android 16/API 36, and supports Android 7.0+ (the new messaging SDK minimum). It adds the founder’s launcher artwork, animated navigation, branded dialogs, Google profile setup, a palette carousel with system appearance, original-quality photos, group/contact info, opt-in chat avatars, in-app call tones, and account-deletion request and terms acceptance screens. Group management and opt-in shared chat avatars are live in the company Supabase project. Large shared original photos and account-deletion processing still need their separate reviewed backend setup. See [release checklist](PLAY-RELEASE-CHECKLIST.md). Alpha06 includes Firebase Cloud Messaging; the live Supabase sender was activated and a targeted notification was received on a locked Android phone on 25 December 2026. No paid plan was added. See [setup](android/FCM_SETUP.md).

Alpha06 incorporates the latest two-phone feedback: Berry by default, a cleaner Contacts tab, profile sharing in Profile, no redundant photo notices or persistent Undo, improved voice-call signaling and connection states, and optional background call/message push alerts. The polished alpha06 revision passed all three CI jobs. It adds the compact group index and Profile settings, call/voice-note motion, default notification preferences, fixed stale call-answer polling, locked-screen notification routing, optional relay support and corrected possessive logo.

## Try Mom’s List 2.0

**Android preview · v2.0.0-alpha06 · build 14 · 25 December 2026**

[**Download the APK ZIP**](https://github.com/vyomantratech/moms-list/actions/runs/51754951355/artifacts/17835543913) · [Preview the screens](https://github.com/vyomantratech/moms-list/actions/runs/51754951355/artifacts/17836438476) · [Unsigned AAB](https://github.com/vyomantratech/moms-list/actions/runs/51754951355/artifacts/17835478685) · [Two-phone test guide](Moms-List-2.0.md#test-the-alpha) · [Build results](https://github.com/vyomantratech/moms-list/actions/runs/51754951355)

All three CI jobs passed: Android 13 UI, Android 16 WebRTC offer/answer, real voice-note playback progress, call motion and notification checks, configured APK/AAB builds, native 16 KB alignment, private FCM queue and deletion-request authorization tests, and mocked FCM/TURN worker checks. The Android Firebase configuration was verified in CI. The live sender and one targeted locked-phone notification delivery were verified. The actual two-phone push/audio regression has been addressed in code; physical phone retesting is still required. The AAB is unsigned and requires the company’s upload-key signing. The team still needs to verify calls, Bluetooth, locked-screen alerts and invite links on two physical phones. Use test accounts and non-sensitive data.

Sign in to GitHub, download the ZIP and extract `app-debug.apk`. Install the same APK on both phones. If Android reports a signing conflict, **save a copy of important lists before uninstalling**. Removing the app erases local lists and trip history.

### First shopping trip

1. Sign in, accept the terms, and complete profile setup if prompted. Tap the centre **+ → My lists**. Name the list **For dinner**. New Google accounts choose a username during setup; existing accounts can use private lists without one.
2. Type `2 kg rice` and tap **+**. Tick the item to move it to **Bought**. The progress ring should show **1/1**.
3. Use the pencil beside an item to record a voice note. Open **Notes & photos** to add a picture or instructions for the trip.
4. To shop together, choose a username in **Contacts** on each phone. Send a contact request and accept it on the other phone. Tap **+**, choose that person and select **Create and share**. They’ll find the new list under **Lists → Received**.

### Where things moved

| Looking for | Open |
| --- | --- |
| Active basket | **Chats → progress card** or **Lists → To buy** |
| Private lists | **Chats → My lists** |
| Family groups and invitations | **+ → Groups → View groups**; each group’s information button or conversation header opens its settings |
| Trip history | **Lists → clock icon** |
| Contact nicknames | **Contacts → long-press a person → Name on this phone** |
| Color themes | **Profile → Theme carousel**: Berry (red and gold) by default, with Green / Mint optional. Light and dark follow your device automatically. |

## Choose how to share

| What you want | Action | What the recipient gets |
| --- | --- | --- |
| Create a list for one person | **+ → choose an accepted contact → Create and share** | A fresh shared list and conversation. Earlier private lists stay on your phone. |
| Shop together | **Group info → Share invitation** | Membership in the group and access to the same basket. The creator can restrict who sends invitations. |
| Send a shopping list once | **Open list → Share → One-use link** | An independent copy, including photos, added to the recipient’s personal basket. |
| Send plain text | **Open list → Share → Text only** | A plain-text list you can prepare offline and send through another app. |

Group invitations and list links work **once within 48 hours**. Anyone with the full link can redeem it. Keep links out of public issues and screenshots. [Help opening an invitation](SHARE.md) covers browser fallback and older GitHub links.

### Chat and call while shopping

Open an accepted contact in **Chats**. Play a voice note in the conversation, drag to seek or tap the speed control. To talk live, tap the phone icon. On the call screen choose **Shopping list** to open the basket or **Minimize** to keep the compact controls visible.

Incoming calls use your device ringtone in the open app; outgoing calls use a short repeating ringback cadence. Alpha06 waits for verified audio connectivity instead of starting the timer on answer alone; see the [call test guide](android/CALLING_TEST.md). Tap the conversation header for contact or group info. Owner member management and opt-in shared avatars use the installed chat-info migration.

The pilot allows **15 minutes of calls per person per UTC day**. Both participants use their allowance. Calls use direct WebRTC audio and may fail on restrictive networks. Keep both apps open for the first test. [See the pilot limits and privacy notes](Moms-List-2.0.md#cost-and-privacy).

## Shopping and offline use

- **Chats** lets you search by name, username or list title. Use **Unread** to catch up or **Lists** to narrow the results to shopping.
- **Lists** shows active lists under **To buy**. **Sent** and **Received** also show shared lists from that set. **Finished** shows trips saved on this phone.
- **Contacts** holds people, requests and Add Contact. Share your profile and show your own QR in Profile. Matching a selected contact detail requires verification and opt-in. The app does not upload a whole address book.
- **The item field** shows up to five matches as you type. Search 4,024 catalogue entries across 93 categories, or enter your own item, quantity and unit.
- Use **Notes & photos** to attach a picture or leave instructions, such as which rice to buy. Pinch or double-tap to zoom. Alpha06 keeps posted photo originals up to 10 MiB; large shared originals require the staged private Storage setup. Earlier attachments remain readable.
- **Finish trip** saves a copy in **History** on your phone and clears the active basket. Finished named private lists move out of To buy. Open a saved trip to copy it to a new list. For a group, this also clears the list on other members’ phones when they sync.
- **Profile** lets you edit your shopping name and photo, switch themes and choose English, Tamil, Hindi, Kannada, Telugu or Malayalam. Some chat, settings and catalogue text remains in English. Profile counts include saved trips and checked items in the cached lists.

After signing in, you can edit your personal basket and previously synced group baskets offline. Reopen the group when connected to upload pending changes. Independent edits to different products merge using stable item IDs. When a conflict cannot be resolved safely, the app puts your copy in **History** for recovery.

### Group notifications

Open **Profile → Notifications** and allow Android notifications. Group and message/call alerts default on for new signed-in accounts; explicit opt-outs are preserved. Private Supabase Realtime events prompt a refresh. Polling remains available when the socket disconnects. Alpha06 includes optional Firebase Cloud Messaging for group, message and incoming-call alerts; the APK includes the company Firebase configuration and the live Supabase sender and webhook are active. [FCM setup and testing](android/FCM_SETUP.md).

| Phone state | When the app checks for changes |
| --- | --- |
| App open | On a private update, with a fallback check about every 9 seconds |
| Regular background use | Push when configured and permitted; polling fallback about every 15 minutes or longer |

Your own edits are silent. To test a real update, let the shared basket sync on both phones, then add an item from the other account. Group notifications are the user-facing preference; internal test notification and foreground-service checks are exercised by instrumentation, not Profile controls.

## Preview links and deployment

Use the [matching website ZIP](https://github.com/vyomantratech/moms-list/actions/runs/51754951355/artifacts/17836216902) with the APK above. The team deployed the prior matching website ZIP, and live association, join and delete-account paths returned HTTP 200; the user confirmed invitations open the app. A replacement debug APK may need its matching site package deployed again. Follow the [Cloudflare/hosting guide](android/hostinger/README.md) before changing the site.

GitHub lists **25 March 2027** as the expiry date for these preview downloads. For a newer build, choose the APK and website files from the **same successful [Android debug run](https://github.com/vyomantratech/moms-list/actions/workflows/moms-debug.yml)**. The signing certificate can change between runs.

## Build from source

The Android app (`com.vyomantra.momslist`) uses Java 17 and native Android views. It stores local lists in `SharedPreferences` and uses Supabase for authentication and shared data in PostgreSQL.

1. Open the [Android project](android/) in Android Studio. For the command line, use JDK 17, Android SDK 36 and Gradle 8.11.1.
2. Set `MOMS_SUPABASE_KEY` to the project’s **publishable** key in your environment or user-level Gradle properties. Without it, the build supports only offline UI checks. Keep admin keys, OAuth secrets and signing credentials out of the app and repository.
3. Run these commands from the repository root with Gradle on your path.

```sh
cd android
gradle :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:bundleRelease
```

Find the APK at `android/app/build/outputs/apk/debug/app-debug.apk` from the repository root.

The [test coverage table](Moms-List-2.0.md#test-coverage) describes what the emulator and database checks cover. Before a Play release, test invitations, offline edits and background alerts on two phones. Replace the preview fingerprint on the website with the Play app signing fingerprint.

## Brand assets

**App logo.** The [transparent PNG](branding/momlist.png) refines the founder’s original [illustrated artwork](branding/momlist.webp), keeping the mother-and-child concept with berry and gold. The adaptive launcher uses a berry background instead of white.

**Product icons.** Each catalogue item has a reserved filename in the [icon manifest](android/app/src/main/assets/product-icons/icon-manifest.csv). Add the matching WebP beside the manifest. Items without artwork keep the basket placeholder.

## Project guide

| Task | Where to start |
| --- | --- |
| Read the product brief and review the release checklist | [Mom’s List 2.0](Moms-List-2.0.md) · [Pilot checklist](Moms-List-2.0.md#pilot-checklist) |
| Set up sign-in, sync and local testing | [2.0 setup](Moms-List-2.0.md#engineering-handoff) · [Java source](android/app/src/main/java/com/vyomantra/momslist/) |
| Configure a fresh Supabase project | [Migrations in timestamp order](supabase/migrations/) · [Database tests](supabase/tests/) |
| Add product artwork | [Icon instructions](android/app/src/main/assets/product-icons/README.md) · [Product filenames](android/app/src/main/assets/product-icons/icon-manifest.csv) |
| Configure background push and test voice calls | [FCM setup](android/FCM_SETUP.md) · [Calling tests](android/CALLING_TEST.md) |
| Verify invite links or switch to Play signing | [Website and Play guide](android/hostinger/README.md) · [Verification workflow](.github/workflows/verify-preview-links.yml) |
| Explore the original concept | [Web prototype](index.html) · [Original project plan](https://github.com/vyomantratech/moms-list/blob/3c65b0179c1962567cb182050182d3a69a86a2d6/Readme.md?plain=1#L35) |

**Project lead** · Roobin S., Head of Project Management, Vyomantra Technologies
