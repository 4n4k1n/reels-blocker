# Reels blocker

I built this because social media was taking more of my time than I wanted to give it. I would open Instagram to answer one message and still be scrolling long after, with nothing to show for it.

Deleting the app was not the answer. My friends are on Instagram: they post stories, they send me reels, that is where we talk. I wanted to keep that part and lose the endless feed.

So this is a small Android app that sits in the background and takes the infinite scroll out of Instagram and YouTube Shorts. Everything that involves people I know still works.

## What it does

| In Instagram | What happens |
| --- | --- |
| Reels tab | Bounces back |
| Swiping to a second reel | Bounces back. A reel a friend sent in a DM still plays |
| Scrolling the home feed | Jumps back to the top. Stories stay usable |
| Explore grid (search tab) | Opens the search box instead. Search still works |

| In YouTube | What happens |
| --- | --- |
| Shorts tab | Bounces back |
| Swiping to a second short | Bounces back. A single short (a link, one from the home page) still plays |

What still works: stories, DMs, reels that friends send you, search, profiles, posting, and all of normal YouTube.

One reel is still visible at the top of the home page, below the stories. You can look at it, you just cannot scroll on to the next one.

## How it works

It is an Android accessibility service. It watches which Instagram or YouTube screen is open, and when that screen is one of the scrolling ones, it presses Back or taps Home for you. That is all: it does not modify Instagram, needs no root, has no UI and no settings, and uses no network. It only receives events from Instagram and YouTube, not from other apps.

All of the logic is one file, `app/src/main/java/social/blocker/Blocker.java`, about 140 lines.

To switch it off, turn off "Reels blocker" under Settings → Accessibility.

## Install

1. Download `reels-blocker.apk` from the [latest release](../../releases/latest) on your phone and open it. Allow your browser to install apps when asked.
2. Settings → Apps → Reels blocker → ⋮ (top right) → Allow restricted settings.
3. Settings → Accessibility → Reels blocker → on.
4. Settings → Apps → Reels blocker → Battery → Unrestricted, so the system does not kill it.

For automatic updates, add this repository to [Obtainium](https://github.com/ImranR98/Obtainium).

It was built and tested on one phone (Nothing Phone 2a, Instagram 457, YouTube 21.47). Instagram shows different layouts to different people, so a rule may not fire for you. If so, please open an issue.

## Build it yourself

Needs JDK 17 and the Android SDK (platform 35, build-tools 35). On a Mac:

```sh
brew install openjdk@17
brew install --cask android-commandlinetools android-platform-tools
sdkmanager "platforms;android-35" "build-tools;35.0.0"
echo "sdk.dir=/opt/homebrew/share/android-commandlinetools" > local.properties
JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

A debug build is signed with a different key than the releases, so uninstall one before installing the other.

## Releasing

Push a tag and GitHub Actions builds the signed APK and publishes the release:

```sh
git tag v1.0 && git push origin v1.0
```

The workflow needs two repository secrets: `KEYSTORE_BASE64` (the release keystore, base64-encoded) and `KEYSTORE_PASSWORD`. The key alias is `release`. Keep a backup of the keystore: without it, nobody can update without uninstalling first.

## When it stops working

The blocker finds screens by the apps' internal view IDs (constants at the top of `Blocker.java`, last checked against Instagram 457 and YouTube 21.47). An app update can rename them, and the blocker then silently does nothing.

- See what it does: `adb logcat -s Blocker`
- Read the current IDs: `adb shell uiautomator dump /sdcard/d.xml && adb pull /sdcard/d.xml`. This fails with "could not get idle state" while a video plays; pause the video first.
- Change the constant, rebuild, reinstall.

## License

[MIT](LICENSE)
