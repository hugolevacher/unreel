<p align="center"><img src="logo.svg" width="128" alt=""></p>

# Unreel: block Instagram Reels on Android

Unreel blocks Reels and hides the endless feed in the official Instagram app for Android. Stories, messages, search and posting keep working. It is free and open source, needs no root and no account, and does not modify Instagram.

**[Download the latest APK](https://github.com/hugolevacher/unreel/releases/latest/download/unreel.apk)** (Android 14 or newer)

<p align="center">
  <img src="docs/home.png" width="250" alt="Instagram Home with only the stories visible and the feed covered in black">
  <img src="docs/search.png" width="250" alt="Instagram Search with the Explore grid covered in black">
  <img src="docs/setup.png" width="250" alt="Unreel setup screen with the two steps to turn it on">
</p>

## What it does

| Where | What you see |
|---|---|
| **Home** | Only the stories. Tap the black area to open the Following feed, with posts from people you follow. |
| **Search** | The search bar. The Explore grid is covered, and searching works as usual. |
| **Reels** | The Reels viewer closes by itself, except for reels sent to you in a DM. |
| **Messages, stories, posting, profiles** | No change. |

No ads, no tracking, and no internet permission.

## Install

1. Download [`unreel.apk`](https://github.com/hugolevacher/unreel/releases/latest/download/unreel.apk) on your phone and open it to install it.
2. Open Unreel and tap **Turn on Unreel**. Choose Unreel in the list and turn it on.
3. **Android says "Restricted setting"?** This is normal for apps installed outside the Play Store. Go back to Unreel, tap **Android blocked it**, then ⋮ at the top right, then **Allow restricted settings**. Then do step 2 again.

To pause it, turn Unreel off in Accessibility settings.

## How it works

It is an accessibility service limited to the Instagram app. It looks at which Instagram screen is open, draws a black cover over the feed, and presses Back when the Reels viewer opens. Android's accessibility permission lets it read what Instagram shows on screen; nothing is stored except the position of the cover, and nothing can be sent because the app has no internet access.

## FAQ

**Can my Instagram account get banned for this?** Unreel does not modify Instagram, log in for you or contact Instagram's servers. That avoids the main risk of modified Instagram apps, but nobody can promise how Instagram will act.

**Why does it need the accessibility permission?** It is the only way for an Android app to see which Instagram screen is open and to cover part of it without root.

**Does it block YouTube Shorts or TikTok?** No, only Instagram. [Scrolless](https://github.com/duartebarbosadev/Scrolless) covers those.

**It stopped working after an Instagram update.** Please [open an issue](https://github.com/hugolevacher/unreel/issues) with your Instagram version.

## Limits

- Tested on one phone (Pixel 4a 5G, Android 14) with Instagram 460. An Instagram update can break it.
- Videos opened from a profile or the Following feed may use the Reels viewer, so they close too.
- Ads can still appear in the Following feed.

## Build

You need the Android SDK (platform 36, build-tools 36.0.0), JDK 21 and Git Bash on Windows. The APK is signed with your Android debug key, so uninstall the released version first.

```bash
bash build.sh
adb install -r build/unreel.apk
```

`bash check.sh` tests the main screens on a connected phone. It taps around in Instagram and restarts it.

## Credits

The way Reels are recognised and the cover is attached to Instagram's window is based on [Scrolless](https://github.com/duartebarbosadev/Scrolless) (GPL-3.0). This project uses the same license, see [LICENSE](LICENSE).

Not affiliated with Instagram or Meta.
