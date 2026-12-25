# Mom’s List web files (Cloudflare or other HTTPS hosting)

Use the **MomsList-debug** and **Hostinger-preview** ZIPs from the same [Android debug run](https://github.com/vyomantratech/moms-list/actions/workflows/moms-debug.yml). Extract the APK for your phone. The separate website ZIP contains only the three files below. No Firebase or DNS changes are needed for an existing HTTPS site.

## Test with the team

1. Identify the Cloudflare Pages project or Worker with static assets currently serving **momslist.vyomantratech.com**. Cloudflare DNS alone is not hosting: if another origin actually serves the site, update that origin. Use the existing deployment pipeline and do not create a second site or change DNS.
2. Check for existing files at all destinations and keep a backup. If there is an existing association file, merge only the intended statement and preserve all other entries. If the site uses a deployment pipeline, add the files to its static public directory so future deploys keep them.
3. Extract the **Hostinger-preview** ZIP into the existing deployment’s static public directory (the ZIP name is historical). Publish those files under the existing domain. For Pages, add them to the output directory; for a Worker with static assets, use its configured assets directory and ensure the Worker routes them to the assets binding. Preserve the leading dot on `.well-known`. Check that these paths work without login, redirects or a catch-all HTML rewrite.
   - [/.well-known/assetlinks.json](https://momslist.vyomantratech.com/.well-known/assetlinks.json) must return HTTP 200 and `application/json`. The package is `com.vyomantra.momslist`. The matching SHA-256 certificate is in the build log.
   - [/join/index.html](https://momslist.vyomantratech.com/join/) must render at `/join/`. Without a code it tells visitors to open the original invitation. Keep this page free of trackers and third-party scripts.
   - [/delete-account/](https://momslist.vyomantratech.com/delete-account/) must display the public account deletion request instructions. Verify that the support mailbox is monitored and configured before public release.
4. Install the matching preview APK after publishing the files. If the old APK has a different signer, preserve any local lists before removing it. Uninstalling erases local app data.
5. Use two test accounts. Share a new group invitation through WhatsApp, open it on the other phone, sign in if required and tap **Accept**. Verify the correct basket opens. Test a shared copy separately. Reusing a redeemed ticket should fail. The browser fallback offers **Open Mom’s List** and **Copy invitation link**. A preview or link scanner cannot redeem the link by requesting the page.

The ticket after the # stays in the URL fragment. Keep the full link private. It expires after 48 hours and works once. Opening a link still requires confirmation before changing membership or importing items.

## Check verification on Android 12+

With USB debugging enabled and the preview installed, run these commands. Allow time for the phone to fetch the association before the second command.

```sh
adb shell pm verify-app-links --re-verify com.vyomantra.momslist
adb shell pm get-app-links com.vyomantra.momslist
```

Check for `momslist.vyomantratech.com: verified`. Also check Settings → Apps → Mom’s List → Open by default → Open supported links. Embedded browsers may keep a link in their own window.

## Move to Play

**Temporary trust only.** A new CI run can use a different preview certificate. Remove its entry after testing. Do not leave the test certificate in the production association. Keep unrelated apps’ entries intact.

When Play App Signing is ready, get the public **App signing key certificate SHA-256** from the app’s Play Console signing page. The upload key and the ZIP checksum cannot verify installed Play builds. From the Android source directory run the following with the actual public fingerprint. Add another `--play-sha256` for each additional active Play app signing certificate.

```sh
python3 hostinger/package.py --play-sha256 "PUBLIC_PLAY_APP_SIGNING_SHA256" --out play-site
python3 hostinger/check-site.py play-site
```

Publish the generated association in place of the preview entry, keeping the same join page. Run the site check again after deployment. Use a Play track build that includes these Android App Link changes. Never put private keys, passwords or a keystore on the website.
