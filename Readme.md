<p align="center">
  <img src="branding/Moms-List-Logo.png" width="104" height="104" alt="Mom’s List basket logo">
</p>

<h1 align="center">Mom’s List</h1>

<p align="center">
  <em>Never forget what Mom said.</em><br>
  Android 6.0+ · v2.0.0-alpha04 · Vyomantra Technologies
</p>

<p align="center">
  <a href="https://momslist.vyomantratech.com/">Website</a> ·
  <a href="https://github.com/vyomantratech/moms-list/actions/workflows/moms-debug.yml">Android builds</a> ·
  <a href="https://momslist.vyomantratech.com/privacy">Privacy</a> ·
  <a href="https://momslist.vyomantratech.com/terms">Terms</a>
</p>

Mom’s List helps households plan a shop together. Keep a private list on your phone, share a new list with someone you trust, or shop from the same family basket while you talk. A photo or voice note can tell the shopper exactly which packet to pick up.

## Alpha05 candidate (work in progress)

The Android motion-polish branch targets Android 16/API 36 and provides a fresh debug APK plus an **unsigned** AAB. The earlier alpha04 link below remains the last published preview until the new build is verified. New features include the founder's exact launcher artwork, sliding navigation, profile setup, system appearance and palette carousel, original-quality photo handling, contact/group information, in-app call tones, and account-deletion request/terms UI. Shared original photos, group management, chat avatars and account deletion need the accompanying reviewed backend setup before live use. See [release checklist](PLAY-RELEASE-CHECKLIST.md). No Firebase or billing changes are included.

## Try Mom’s List 2.0

**Android preview · v2.0.0-alpha04 · build 12 · 24 December 2026**

[**Download the APK ZIP**](https://github.com/vyomantratech/moms-list/actions/runs/51573765320/artifacts/17762262867) · [Preview the screens](https://github.com/vyomantratech/moms-list/actions/runs/51573765320/artifacts/17762803252) · [Two-phone test guide](Moms-List-2.0.md#test-the-alpha) · [Build results](https://github.com/vyomantratech/moms-list/actions/runs/51573765320)

The Android 11 and 15 emulator checks passed. The team still needs to verify calls, Bluetooth, locked-screen alerts and invite links on two physical phones. Use test accounts and non-sensitive data.

Sign in to GitHub, download the ZIP and extract `app-debug.apk`. Install the same APK on both phones. If Android reports a signing conflict, **save a copy of important lists before uninstalling**. Removing the app erases local lists and trip history.

### First shopping trip

1. Sign in and tap the centre **+ → My lists**. Name the list **For dinner**. A username is optional for private shopping.
2. Type `2 kg rice` and tap **+**. Tick the item to move it to **Bought**. The progress ring should show **1/1**.
3. Use the pencil beside an item to record a voice note. Open **Notes & photos** to add a picture or instructions for the trip.
4. To shop together, choose a username in **Contacts** on each phone. Send a contact request and accept it on the other phone. Tap **+**, choose that person and select **Create and share**. They’ll find the new list under **Lists → Received**.

### Where things moved

| Looking for | Open |
| --- | --- |
| Active basket | **Chats → progress card** or **Lists → To buy** |
| Private lists | **Chats → My lists** |
| Family groups and invitations | **Contacts → Groups** or **+ → Groups** |
| Trip history | **Lists → clock icon** |
| Contact nicknames | **Contacts → long-press a person → Name on this phone** |
| Color themes | **Profile → Theme carousel**: Green / Mint or Berry (red and gold). Light and dark follow your device automatically. |

## Choose how to share

| What you want | Action | What the recipient gets |
| --- | --- | --- |
| Create a list for one person | **+ → choose an accepted contact → Create and share** | A fresh shared list and conversation. Earlier private lists stay on your phone. |
| Shop together | **Contacts → Groups → Share invitation** | Membership in the group and access to the same basket. The creator can restrict who sends invitations. |
| Send a shopping list once | **Open list → Share → One-use link** | An independent copy, including photos, added to the recipient’s personal basket. |
| Send plain text | **Open list → Share → Text only** | A plain-text list you can prepare offline and send through another app. |

Group invitations and list links work **once within 48 hours**. Anyone with the full link can redeem it. Keep links out of public issues and screenshots. [Help opening an invitation](SHARE.md) covers browser fallback and older GitHub links.

### Chat and call while shopping

Open an accepted contact in **Chats**. Play a voice note in the conversation, drag to seek or tap the speed control. To talk live, tap the phone icon. On the call screen choose **Shopping list** to open the basket or **Minimize** to keep the compact controls visible.

The pilot allows **15 minutes of calls per person per UTC day**. Both participants use their allowance. Calls use direct WebRTC audio and may fail on restrictive networks. Keep both apps open for the first test. [See the pilot limits and privacy notes](Moms-List-2.0.md#cost-and-privacy).

## Shopping and offline use

- **Chats** lets you search by name, username or list title. Use **Unread** to catch up or **Lists** to narrow the results to shopping.
- **Lists** shows active lists under **To buy**. **Sent** and **Received** also show shared lists from that set. **Finished** shows trips saved on this phone.
- **Contacts** holds requests, QR codes and profile sharing. Matching a selected contact detail requires verification and opt-in. The app does not upload a whole address book.
- **The item field** shows up to five matches as you type. Search 4,024 catalogue entries across 93 categories, or enter your own item, quantity and unit.
- Use **Notes & photos** to attach a picture or leave instructions, such as which rice to buy. Pinch or double-tap to zoom. Alpha05 keeps posted photo originals up to 10 MiB; large shared originals require the staged private Storage setup. Earlier attachments remain readable.
- **Finish trip** saves a copy in **History** on your phone and clears the active basket. Finished named private lists move out of To buy. Open a saved trip to copy it to a new list. For a group, this also clears the list on other members’ phones when they sync.
- **Profile** lets you edit your shopping name and photo, switch themes and choose English, Tamil, Hindi, Kannada, Telugu or Malayalam. Some chat, settings and catalogue text remains in English. Profile counts include saved trips and checked items in the cached lists.

After signing in, you can edit your personal basket and previously synced group baskets offline. Reopen the group when connected to upload pending changes. Independent edits to different products merge using stable item IDs. When a conflict cannot be resolved safely, the app puts your copy in **History** for recovery.

### Group notifications

Turn on **Profile → Group notifications** and allow Android notifications. Private Supabase Realtime events prompt a refresh. Polling remains available when the socket disconnects. Firebase Cloud Messaging is pending team setup.

| Phone state | When the app checks for changes |
| --- | --- |
| App open | On a private update, with a fallback check about every 9 seconds |
| Regular background use | About every 15 minutes or longer, depending on connectivity and Android power settings |

Your own edits are silent. To test a real update, let the shared basket sync on both phones, then add an item from the other account. Group notifications are the user-facing preference; internal test notification and foreground-service checks are exercised by instrumentation, not Profile controls.

## Preview links and deployment

Use the [matching Hostinger ZIP](https://github.com/vyomantratech/moms-list/actions/runs/51573765320/artifacts/17762662076) with the APK above. The build runner received HTTP 403 from the live site, so the team still needs to verify the association on a phone. Follow the [Hostinger guide](android/hostinger/README.md) before changing the site.

GitHub lists **24 March 2027** as the expiry date for these preview downloads. For a newer build, choose the APK and Hostinger files from the **same successful [Android debug run](https://github.com/vyomantratech/moms-list/actions/workflows/moms-debug.yml)**. The signing certificate can change between runs.

## Build from source

The Android app (`com.vyomantra.momslist`) uses Java 17 and native Android views. It stores local lists in `SharedPreferences` and uses Supabase for authentication and shared data in PostgreSQL.

1. Open the [Android project](android/) in Android Studio. For the command line, use JDK 17, Android SDK 35 and Gradle 8.11.1.
2. Set `MOMS_SUPABASE_KEY` to the project’s **publishable** key in your environment or user-level Gradle properties. Without it, the build supports only offline UI checks. Keep admin keys, OAuth secrets and signing credentials out of the app and repository.
3. Run these commands from the repository root with Gradle on your path.

```sh
cd android
gradle :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
```

Find the APK at `android/app/build/outputs/apk/debug/app-debug.apk` from the repository root.

The [test coverage table](Moms-List-2.0.md#test-coverage) describes what the emulator and database checks cover. Before a Play release, test invitations, offline edits and background alerts on two phones. Replace the preview fingerprint on Hostinger with the Play app signing fingerprint.

## Brand assets

**App logo.** The linked alpha04 APK uses the basket artwork. To include the illustrated momlist logo, add `momlist.webp` or `momlist.png` to [branding](branding/). The original name `image(20261224-104329).webp` also works. Committing the file to `main` triggers a new build. Check the launcher, welcome screen and sign-in screen in that APK.

**Product icons.** Each catalogue item has a reserved filename in the [icon manifest](android/app/src/main/assets/product-icons/icon-manifest.csv). Add the matching WebP beside the manifest. Items without artwork keep the basket placeholder.

## Project guide

| Task | Where to start |
| --- | --- |
| Read the product brief and review the release checklist | [Mom’s List 2.0](Moms-List-2.0.md) · [Pilot checklist](Moms-List-2.0.md#pilot-checklist) |
| Set up sign-in, sync and local testing | [2.0 setup](Moms-List-2.0.md#engineering-handoff) · [Java source](android/app/src/main/java/com/vyomantra/momslist/) |
| Configure a fresh Supabase project | [Migrations in timestamp order](supabase/migrations/) · [Database tests](supabase/tests/) |
| Add product artwork | [Icon instructions](android/app/src/main/assets/product-icons/README.md) · [Product filenames](android/app/src/main/assets/product-icons/icon-manifest.csv) |
| Verify invite links or switch to Play signing | [Hostinger and Play guide](android/hostinger/README.md) · [Verification workflow](.github/workflows/verify-preview-links.yml) |
| Explore the original concept | [Web prototype](index.html) · [Original project plan](https://github.com/vyomantratech/moms-list/blob/3c65b0179c1962567cb182050182d3a69a86a2d6/Readme.md?plain=1#L35) |

**Project lead** · Roobin S., Head of Project Management, Vyomantra Technologies
