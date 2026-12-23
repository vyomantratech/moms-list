# Mom’s List • Android family preview 0.4.1

A product of Vyomantra Technologies. Open this directory in Android Studio or use JDK 17, Gradle 8.11.1 and SDK 35 with `gradle :app:assembleDebug`. Java, Android 6+. [App source](app/src/main/java/com/vyomantra/momslist/) · [Founder artwork](app/src/main/assets/product-icons/) · [Supabase migration](../supabase/migrations/).

## Company configuration

Use only the publishable key from project `riwlqecorqkqlvzfenhq`. Set MOMS_SUPABASE_KEY in your user Gradle properties or local environment and as a GitHub Actions repository variable. Never use an admin or service key. Without this variable, CI only tests the offline UI. Apply the migration once on an empty target and verify authentication providers before distributing a build. Personal accounts and cached sessions are separate.

## Using the preview

1. Select Create account to enter your name, optional shopping name, email and password twice. Open the confirmation email on the same phone or use Continue with Google. Forgot password sends a recovery link. First login needs connectivity. A signed-in phone retains its account-specific basket offline. Sign out before passing the phone to someone else. Use Profile → Edit profile to update account names online. Shared lists use the shopping name or your first name. To change your picture, tap the avatar or photo button. Language, dark mode and group alerts are also in Profile.
2. Start typing in the basket. Tap a match or enter a custom item, check the unit, then tap Add. Quantity defaults to one. Use Notes & photos to post text, a compressed photo or both. Tap a thumbnail to expand it. New notes include the shopping name and posting time. The profile picture is private to your account.
3. Groups → New group starts a shared basket. Members may invite unless the creator disables it. Share invitation grants access to the live list. Basket → Share creates an independent copy or plain text. Select WhatsApp in the Android share sheet. One-use links are bearer credentials valid for 48 hours. Share privately. If Android opens a browser, copy the original link into Groups → Open link or share the text to the app.
4. Open the three-dot menu to switch lists, undo or clear items. Finish trip archives a local copy and clears the selected basket for everyone. History can restore a copy or permanently remove a local entry. History is per account per device. Uninstalling clears local data. Debug signing keys can differ between builds.

## Account setup

- Supabase Auth → URL Configuration → Redirect URLs must include `com.vyomantra.momslist://login/callback`. Email confirmation, password recovery and Google use PKCE. Open the latest email on the requesting phone.
- Google OAuth **Web application** callback: `https://riwlqecorqkqlvzfenhq.supabase.co/auth/v1/callback`. Set the client ID and secret in the Supabase Google provider only. Add testers to the Google consent screen while testing. Use a custom SMTP sender for non-team addresses. No private keys belong in the Android app.
- To move to another project, run the migration once and change the project URL and publishable key in Cloud.java and the provider check in CI. The key is for public clients. Table access is denied by default. An authenticated RPC checks membership and permissions before changing data. Run the SQL test only on a development database. It rolls back its fixtures.

## Limits and checks

- This is a debug preview. Use test data. Local app storage includes account tokens, shopping data and photos. Backups are disabled. History is local, active groups and issued copies are on Supabase. Expired shares cannot be redeemed and are pruned when another link is issued.
- Foreground sync checks the active group every nine seconds. Reopen a group after reconnecting to upload pending edits. If someone else saved first, the newer group version wins and the unsynced local version goes to History for manual recovery. Lists are limited to 600 rows and about 2.2 MB including compressed images.
- In Profile, enable Group notifications and allow Android notifications. Send test notification checks local delivery. Tap a group alert to open that basket. Signing out clears posted alerts and cancels background checks. Android may block individual channels, so use Open notification settings if prompted.
- Group checks use a network-constrained job that persists across restarts. Android schedules it at approximately 15-minute intervals or longer under battery restrictions. While the app is open it also checks roughly once a minute. The first successful check sets the baseline. Later checks skip your own changes and revisions already opened. Several edits can appear as a single update. This is periodic polling. WhatsApp handles delivery of invitation messages.
- Six interface languages cover navigation, core shopping controls and common search terms. The full catalogue, advanced settings and some messages are English. Product variants need editorial review. The same basket is the placeholder for all missing art.
- CI checks the sign-in, registration and password reset screens, then uses synthetic offline data on a disposable emulator for profile, search, notes, photos and list persistence. It does not sign into a real account. Test two phones before release, including invite restrictions, reconnects, photos, direct links, offline conflict recovery and account switching. The Android 15 notification check uses a separate instrumentation APK on a disposable emulator with synthetic memberships. Configure a verified links domain and stable private signing key before distribution.
