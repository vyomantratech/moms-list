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

Mom’s List is a shared shopping list for Indian households. Add milk from home while a flatmate is at the shop, attach a photo of the right packet, and see who picked it up when the basket syncs.

## Try Mom’s List 2.0

**Alpha04** opens on Chats with your active list, a search bar and three filters. Choose **Profile → Berry theme** for the founder’s red and gold palette. The original green and mint theme remains the default. Both support light and dark mode.

**[Download the Android 2.0 alpha04 ZIP](https://github.com/vyomantratech/moms-list/actions/runs/51573765320/artifacts/17762262867)** · [Matching Hostinger files](https://github.com/vyomantratech/moms-list/actions/runs/51573765320/artifacts/17762662076) · [Phone screenshots](https://github.com/vyomantratech/moms-list/actions/runs/51573765320/artifacts/17762803252) · [Build and checks](https://github.com/vyomantratech/moms-list/actions/runs/51573765320)

**[Read the 2.0 product brief and two-phone guide](Moms-List-2.0.md)** for the roadmap, founder artwork and ₹0 pilot limits.

1. Sign into GitHub and extract `app-debug.apk` from the ZIP. Use test data. Debug signing keys may differ across builds. Uninstalling clears local baskets and history.
2. Tap **+ → My lists** and name a list. Enter `2 kg rice` and tap **+**. Tick the item and check the progress ring. Tap the pencil to attach a voice note.
3. For a shared test, use **Contacts → Choose a username** on two accounts. Choose **Add a contact** on one phone and accept the request on the other. Long-press the person in Contacts to save a nickname on this phone.
4. Tap **+**, select the accepted contact, name the new list and choose **Create and share**. Open **Lists → Received** on the second phone. The new list has its own membership. Both people can edit it.
5. From Chats, call an accepted contact or send a voice note. **Shopping list** opens the basket during the call. **Minimize** keeps a compact call bar while you use the rest of the app.

> [!IMPORTANT]
> Direct audio can fail on restricted networks. Background ringing requires the user-started live shopping session. Firebase push and a relay are not configured. App Links depend on the installed signature and the matching Hostinger package. See the [hosting guide](android/hostinger/README.md). If the browser opens instead, use the original link under Contacts → Groups or enter the username under Contacts.

## Choose how to share

| What you want | Action | What the recipient gets |
| --- | --- | --- |
| Create a list for one person | **+ → Accepted contact** | A fresh shared list and conversation. Earlier private lists stay on your phone. |
| Shop together | **Contacts → Groups → Share invitation** | Membership in the group and access to the same basket. The creator can restrict who sends invitations. |
| Send a shopping list once | **Open list → Share → One-use link** | An independent copy, including photos, added to the recipient’s personal basket. |
| Send plain text | **Open list → Share → Text only** | A plain-text list you can prepare offline and send through another app. |

Group invitations and list links work **once within 48 hours**. Anyone with the full link can redeem it. Keep links out of public issues and screenshots.

## Shopping and offline use

- **Chats** opens without a username prompt. Use All, Unread or Lists, or search by name, username or saved list name. Personal lists work before you set up chat.
- **Lists** shows active lists under To buy. Sent and Received are subsets of the shared lists, sorted by who created them. Finished shows trips saved on this phone. The clock icon opens local History.
- **Contacts** holds requests, QR codes, profile sharing and group administration. The app does not upload a whole address book. Matching a selected detail requires verification and opt-in.
- **The item field** shows up to five matches as you type. Search 4,024 catalogue entries across 93 categories, or enter your own item, quantity and unit.
- Use **Notes & photos** to attach a picture or leave instructions, such as which rice to buy. Pinch or double-tap to zoom. The app fits new uploads within the existing size limits. Earlier thumbnails retain their original detail.
- **Finish trip** saves a copy in **History** on your phone and clears the active basket. Finished named private lists move out of To buy. Open a saved trip to copy it to a new list. For a group, this also clears the list on other members’ phones when they sync.
- **Profile** lets you edit your shopping name and photo, switch themes and choose English, Tamil, Hindi, Kannada, Telugu or Malayalam. Some chat, settings and catalogue text remains in English. Profile counts include saved trips and checked items in the cached lists.

After signing in, you can edit your personal basket and previously synced group baskets offline. Reopen the group when connected to upload pending changes. Independent edits to different products merge using stable item IDs. When a conflict cannot be resolved safely, the app puts your copy in **History** for recovery.

### Group notifications

Turn on **Profile → Group notifications** and allow Android notifications. Private Supabase Realtime events prompt a refresh. Polling remains available when the socket disconnects. Firebase Cloud Messaging is pending team setup.

| Phone state | When the app checks for changes |
| --- | --- |
| App open | On a private update, with a fallback check about every 9 seconds |
| **Start live shopping · 1 hr** enabled | About every 9 seconds for up to an hour, including in the background. Tap **Stop** to end it early. |
| Regular background use | About every 15 minutes or longer, depending on connectivity and Android power settings |

Your own edits are silent. **Send test notification** checks local delivery. For a group alert, let the basket sync once, then have the other account add an item.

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

The [Android 11 and 15 checks](https://github.com/vyomantratech/moms-list/actions/runs/51573765320) use emulators and disposable test data. Before a Play release, test invitations, offline edits and background alerts on two phones. Replace the test fingerprint on Hostinger with the Play app signing fingerprint.

## Brand assets

Place the illustrated logo in [branding](branding/) as `momlist.webp` or `momlist.png`. Gradle bundles the original file for the launcher, welcome screen and sign-in. Checkouts without that file use the basket artwork. Individual product icons stay separate. Their filenames are in the manifest below.

## Project guide

| Task | Where to start |
| --- | --- |
| Set up sign-in, sync and local testing | [2.0 setup](Moms-List-2.0.md#engineering-handoff) · [Java source](android/app/src/main/java/com/vyomantra/momslist/) |
| Configure a fresh Supabase project | [Migrations in timestamp order](supabase/migrations/) · [Database tests](supabase/tests/) |
| Add product artwork | [Icon instructions](android/app/src/main/assets/product-icons/README.md) · [Product filenames](android/app/src/main/assets/product-icons/icon-manifest.csv) |
| Verify invite links or switch to Play signing | [Hostinger and Play guide](android/hostinger/README.md) · [Verification workflow](.github/workflows/verify-preview-links.yml) |
| Explore the original concept | [Web prototype](index.html) · [Original project plan](https://github.com/vyomantratech/moms-list/blob/3c65b0179c1962567cb182050182d3a69a86a2d6/Readme.md?plain=1#L35) |

**Project lead** · Roobin S., Head of Project Management, Vyomantra Technologies
