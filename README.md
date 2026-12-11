# Reels blocker

I built this because social media was taking more of my time than I wanted to give it. I would open Instagram to answer one message and still be scrolling long after, with nothing to show for it.

Deleting the app was not the answer. My friends are on Instagram: they post stories, they send me reels, that is where we talk. I wanted to keep that part and lose the endless feed.

So this is a small Android app that sits in the background and takes the infinite scroll out of Instagram. Everything that involves people I know still works.

## What it does

| In Instagram | What happens |
| --- | --- |
| Reels tab | Bounces back |
| Swiping to a second reel | Bounces back. A reel a friend sent in a DM still plays |
| Scrolling the home feed | Jumps back to the top. Stories stay usable |
| Explore grid (search tab) | Opens the search box instead. Search still works |

What still works: stories, DMs, reels that friends send you, search, profiles, posting.

One reel is still visible at the top of the home page, below the stories. You can look at it, you just cannot scroll on to the next one.

## How it works

It is an Android accessibility service. It watches which Instagram screen is open, and when that screen is one of the scrolling ones, it presses Back or taps Home for you. That is all: it does not modify Instagram, needs no root, has no UI and no settings, and uses no network. It only receives events from Instagram, not from other apps.

All of the logic is one file, `app/src/main/java/social/blocker/Blocker.java`, under 100 lines.

To switch it off, turn off "Reels blocker" under Settings → Accessibility.

## Build

Needs JDK 17 and the Android SDK (platform 35, build-tools 35):

```sh
brew install openjdk@17
brew install --cask android-commandlinetools android-platform-tools
sdkmanager "platforms;android-35" "build-tools;35.0.0"
echo "sdk.dir=/opt/homebrew/share/android-commandlinetools" > local.properties
```

```sh
JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew assembleDebug
```

APK lands in `app/build/outputs/apk/debug/app-debug.apk`.

## Install

1. Phone: Developer options → Wireless debugging → Pair device with pairing code.
2. `adb pair <ip:port> <code>`, then `adb connect <ip:port>` (port from the main Wireless debugging screen).
3. `adb install -r app/build/outputs/apk/debug/app-debug.apk`
4. First install only: App info → ⋮ → Allow restricted settings, then Settings → Accessibility → Reels blocker → on. Set battery to Unrestricted.

## When it stops working

The blocker finds screens by Instagram's internal view IDs (constants at the top of `Blocker.java`, last checked against Instagram 457). An Instagram update can rename them, and the blocker then silently does nothing.

- See what it does: `adb logcat -s Blocker`
- Read the current IDs: `adb shell uiautomator dump /sdcard/d.xml && adb pull /sdcard/d.xml`. This fails with "could not get idle state" while a video plays; pause the video first.
- Change the constant, rebuild, reinstall.
