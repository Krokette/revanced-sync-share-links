# Sync share links

[![Build](https://github.com/Krokette/revanced-sync-share-links/actions/workflows/build.yml/badge.svg)](https://github.com/Krokette/revanced-sync-share-links/actions/workflows/build.yml)

A [ReVanced](https://revanced.app) patch for **Sync for Reddit v23.06.30-13:39** (free version,
`com.laurencedawson.reddit_sync`):

| Patch | Fixes |
|---|---|
| **Open user share links** | Links like `reddit.com/u/<user>/s/<id>`, which is how the Reddit app now shares a multireddit, open in Sync's in-app browser instead of in Sync |

It works next to the official ReVanced patches (Spoof client, Fix /s/ links and the rest), and next to
[Sync fixes](https://github.com/Krokette/revanced-sync-fixes).

## Install

1. In ReVanced Manager, go to **Patches**, tap the **pencil icon** (bottom right), then **Add patches** →
   **Enter URL**, and paste:

   ```
   https://raw.githubusercontent.com/Krokette/revanced-sync-share-links/main/bundles/stable.json
   ```

   Use this link, not the `.rvp` file: Manager reads it to find each new release.
2. Patch Sync v23.06.30-13:39 again with the same patches as before, and turn on **Open user share links**.
3. Install. Sync updates in place and keeps your accounts and settings, as long as the same Manager patched it
   before.

If the patch says it couldn't find what it expected, the APK isn't the free Sync v23.06.30-13:39. The patch checks
the code it changes and stops rather than patching the wrong place.

## Why these links broke, and what the patch does

When you share a multireddit (or anything else from a user page) from the Reddit app, it makes a short link
`reddit.com/u/<user>/s/<id>`, which redirects to the real address, for example
`reddit.com/user/<user>/m/<name>/?share_id=...&utm_source=share...`.

- Sync dates from 2023 and doesn't know share links at all. The official ReVanced patch **Fix /s/ links** resolves
  them, but only in the form `reddit.com/r/<subreddit>/s/<id>`. A `/u/` share link reaches Sync as it is, Sync
  doesn't recognize it, and opens it in its in-app browser.
- Even resolved, the address ends in `?share_id=...`, and Sync's multireddit pattern has to match the whole link,
  so it rejects any link with a query.

The patch hooks the start of Sync's link router:

- A `reddit.com/u/<user>/s/<id>` (or `/user/`) link is resolved in the background: one `HEAD` request to
  `www.reddit.com` that reads where the link redirects to, without following it. Sync then opens that address as if
  you had tapped it. If Reddit can't be reached, Sync does what it did before.
- A multireddit link loses its `?...` part, wherever it comes from, so Sync opens it as a multireddit.

The patch sends no login or token: the share link request is the same one a browser makes. It only goes to
`www.reddit.com`, only for links of that exact shape, and only opens addresses on `reddit.com`.

## Build

`./build.sh` needs a JDK 17 or newer and curl. It downloads the pinned compilers into `.tools/`, checks their
SHA-256, runs the tests and writes `build/patches.rvp`. CI runs the same on every push.

## License

GPL-3.0, like the ReVanced patcher it is built on.
