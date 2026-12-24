# Mom’s List 2.0 · Talk while you shop

**Vyomantra Technologies · Android prototype · Product brief, 24 December 2026**

You’re at the shop. Amma adds tomatoes to the family basket and leaves a voice note saying how ripe they should be. You call her from the conversation. She adds milk while you tick off the tomatoes. You both stay in the same list throughout the call.

That’s the experience we’re building.

[Android builds](https://github.com/vyomantratech/moms-list/actions/workflows/moms-debug.yml) · [Product icon filenames](android/app/src/main/assets/product-icons/icon-manifest.csv) · [Android setup](android/README.md)

## What carries forward

The starting point is Vyomantra’s **v0.4.3** Android app. We’re keeping the app ID `com.vyomantra.momslist`, the green and mint palette, dark mode, rotating welcome quotes, email and Google sign-in, profiles, shared baskets, one-use invites, notes, photos and trip history. The catalogue stays hidden until someone types. English and Tamil come first, followed by Hindi, Kannada, Telugu and Malayalam. Some labels and product names still need translation.

## What we’re building

These are the agreed prototype goals. This list does not certify a shipped build.

| Area | Experience |
| --- | --- |
| Shopping | Keep personal lists usable offline. Show changes to an open shared basket promptly. Merge edits to different products and preserve a recovery copy for conflicting changes. |
| Chats | Private conversations and group chats with replies, reactions, forwarding, read receipts, typing indicators, pictures and links back to a shared list. |
| People | Find a username, share a profile link or QR code, or opt into contact discovery. Review requests, block unwanted contact and report abuse. Keep unverified phone numbers out of discovery. |
| Voice notes | Hold to record, slide to cancel or lock, then play at different speeds. Attach a message directly to a product or send it in chat. |
| Calls | Call one accepted contact over the internet. Answer or decline, mute, change audio output, see missed calls and keep shopping with compact call controls. |
| Motion | Rounded translucent controls, a moving basket, curved welcome text, tactile feedback and short transitions. Prioritise legibility, reduced motion and low-memory devices. |

## Why the basket comes first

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
