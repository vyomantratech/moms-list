<p align="center">
  <img src="branding/Moms-List-Logo.png" width="104" height="104" alt="Mom’s List basket logo">
</p>

<h1 align="center">Mom’s List</h1>

<p align="center">
  <em>Never forget what Mom said.</em><br>
  Android 6.0+ · v2.0.0-alpha03 · Vyomantra Technologies
</p>

<p align="center">
  <a href="https://momslist.vyomantratech.com/">Website</a> ·
  <a href="https://github.com/vyomantratech/moms-list/actions/workflows/moms-debug.yml">Android builds</a> ·
  <a href="https://momslist.vyomantratech.com/privacy">Privacy</a> ·
  <a href="https://momslist.vyomantratech.com/terms">Terms</a>
</p>

Mom’s List is a shared shopping list for Indian households. Add milk from home while a flatmate is at the shop, attach a photo of the right packet, and see who picked it up when the basket syncs.

## Try Mom’s List 2.0

Use **alpha03** for this test. It supersedes all earlier 2.0 builds.

**[Download the Android 2.0 alpha03 ZIP](https://github.com/vyomantratech/moms-list/actions/runs/51545050101/artifacts/17750997292)** · [Matching Hostinger files](https://github.com/vyomantratech/moms-list/actions/runs/51545050101/artifacts/17751860033) · [Phone screenshots](https://github.com/vyomantratech/moms-list/actions/runs/51545050101/artifacts/17751476508) · [Build and checks](https://github.com/vyomantratech/moms-list/actions/runs/51545050101)

**[Read the 2.0 product brief and two-phone guide](Moms-List-2.0.md)** for the roadmap, founder artwork and ₹0 pilot limits.

1. Sign into GitHub and extract `app-debug.apk` from the ZIP. Use test data. Debug signing keys may differ across builds. Uninstalling clears local baskets and history.
2. Create a username in **Chats** on each phone. Find the other username or scan their QR. Have them accept your contact request.
3. In **Groups**, join the same household with a private one-use invite. The group conversation opens from the chat icon in that basket.
4. Record a voice note on a product. Call an accepted contact from the shared basket and keep shopping. Test with both apps open first.

> [!IMPORTANT]
> Direct audio can fail on restricted networks. Background ringing requires the user-started live shopping session. Firebase push and a relay are not configured. App Links depend on the installed signature and the matching Hostinger package. See the [hosting guide](android/hostinger/README.md). If the browser opens instead, use the original link in Groups or enter the username under Chats.

## Choose how to share

| What you want | Action | What the recipient gets |
| --- | --- | --- |
| Shop together | **Groups → Share invitation** | Membership in the group and access to the same basket. The creator can restrict who sends invitations. |
| Send a shopping list once | **Basket → Share → One-use link** | An independent copy, including photos, added to the recipient’s personal basket. |
| Send plain text | **Basket → Share → Text only** | A plain-text list you can prepare offline and send through another app. |

Group invitations and list links work **once within 48 hours**. Anyone with the full link can redeem it. Keep links out of public issues and screenshots.

## Shopping and offline use

- **Basket** shows up to five matches as you type. Search 4,024 catalogue entries across 93 categories, or enter your own item, quantity and unit.
- Use **Notes & photos** to attach a picture or leave instructions, such as which rice to buy.
- **Finish trip** saves a copy in **History** on your phone and clears the active basket. For a group, this also clears the list on other members’ phones when they sync.
- **Profile** lets you edit your shopping name and photo, switch themes and choose English, Tamil, Hindi, Kannada, Telugu or Malayalam. The full catalogue and some settings are in English.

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

The [Android 11 and 15 checks](https://github.com/vyomantratech/moms-list/actions/runs/51545050101) use emulators and disposable test data. Before a Play release, test invitations, offline edits and background alerts on two phones. Replace the test fingerprint on Hostinger with the Play app signing fingerprint.

## Project guide

| Task | Where to start |
| --- | --- |
| Set up sign-in, sync and local testing | [2.0 setup](Moms-List-2.0.md#engineering-handoff) · [Java source](android/app/src/main/java/com/vyomantra/momslist/) |
| Configure a fresh Supabase project | [Migrations in timestamp order](supabase/migrations/) · [Database tests](supabase/tests/) |
| Add product artwork | [Icon instructions](android/app/src/main/assets/product-icons/README.md) · [Product filenames](android/app/src/main/assets/product-icons/icon-manifest.csv) |
| Verify invite links or switch to Play signing | [Hostinger and Play guide](android/hostinger/README.md) · [Verification workflow](.github/workflows/verify-preview-links.yml) |
| Explore the original concept | [Web prototype](index.html) · [Original project plan](https://github.com/vyomantratech/moms-list/blob/3c65b0179c1962567cb182050182d3a69a86a2d6/Readme.md?plain=1#L35) |

**Project lead** · Roobin S., Head of Project Management, Vyomantra Technologies
