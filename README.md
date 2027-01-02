# Game Twin

[![Game Twin Beta Review](https://img.youtube.com/vi/pVEn2ZNQklo/0.jpg)](https://www.youtube.com/watch?v=pVEn2ZNQklo)

**A second-screen companion for guides, maps, images, checklists and achievements.**

Going for 100% means having a walkthrough, a collectible map, a missables list and your own checklist all within reach at once. Then you put the game down for a week, or switch to something else, and it's gone: the guide tab is closed, the map isn't where you left it, the checklist is buried three folders deep.

Game Twin gives every game its own vault. It finds that material for you, files it with next to no effort, and keeps every saved copy readable offline. Switch games and your whole workspace switches with it, exactly where you left off.

Free, ad-free, no analytics or trackers.

[![Version](https://img.shields.io/github/v/release/alpha-minus/game-twin?include_prereleases&label=version&color=blue)](https://github.com/alpha-minus/game-twin/releases/latest)
[![Android](https://img.shields.io/badge/Android-13%2B-green)](https://github.com/alpha-minus/game-twin/releases/latest)

<p align="center">
  <a href="https://github.com/alpha-minus/game-twin/releases/latest"><b>Download the latest release</b></a> &nbsp;·&nbsp;
  <a href="https://game-twin.app">game-twin.app</a>
</p>

[![Add Game Twin to Obtainium](https://github.com/ImranR98/Obtainium/raw/main/assets/graphics/badge_obtainium.png?raw=true)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.twinlore.app%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Falpha-minus%2Fgame-twin%22%2C%22author%22%3A%22alpha-minus%22%2C%22name%22%3A%22Game%20Twin%22%2C%22preferredApkIndex%22%3A0%2C%22additionalSettings%22%3A%22%7B%5C%22includePrereleases%5C%22%3Atrue%2C%5C%22fallbackToOlderReleases%5C%22%3Atrue%2C%5C%22autoApkFilterByArch%5C%22%3Atrue%7D%22%7D)

Requires **Android 13 or newer**. Built with AI assistance.

---

## What you get

- **Guides.** One tap to a walkthrough for the game you are on, from StrategyWiki, GameFAQs, IGN, Neoseeker and Steam Community. Where a series has a better home than the general sites, it goes there instead: Metroid to Omega Metroid, Zelda to Zelda Dungeon, Pokémon to Bulbapedia, Fire Emblem to Fire Emblem WoD, curated title by title rather than guessed from a search. Reader mode, offline saving, PDF, CBZ, TXT, EPUB, HTML and MHT, bookmarks, find-in-page and automatic table of contents.
- **Images and maps.** Maps from VGMaps, from the series sites that publish their own, and from image search. Add your own markers, and the app remembers pan and zoom per image. Screenshot capture saves straight into the vault.
- **Achievements.** RetroAchievements and Steam in one view, with missable and unlocked filters and offline caching. Unlocks replay as an animated timeline, and you can put other players on it to compare.
- **Checklists.** Collectibles, side quests and boss strategies, color-tagged, reorderable, importable from markdown.
- **Search that already knows the game.** The game's name is added to your query automatically, so something vague like "third heart piece" lands on the right page the first time instead of the wrong game's wiki. Your last ten searches, your open tabs and your saved pages all stay attached to that game, so picking a run back up is picking up the thread, not retyping it. Multi-tab browser with reader mode and optional ad, tracker and cookie-banner blocking.
- **AI assistant.** Optional, and off until you enter your own Google Gemini key. Ask about the spot you are stuck on, with a screenshot of the game display if you want one attached. Open the model picker in the AI tab or Settings to see chat models from [Google’s model catalog](https://ai.google.dev/api/models). The app caches the list in memory for 24 hours and keeps your selection when the list changes. If Google is unreachable, the picker uses the last available list or built-in suggestions.
- **Library and sync.** Artwork-rich grid and list views, external storage, and sync through Syncthing, DriveSync or any folder-sync app.
- **Apps.** Install emulators and companion apps directly or through Obtainium, arranged for the second screen.

### Devices

Works on any Android 13+ phone or tablet. On handhelds it picks up your recent games from ES-DE, Cocoon, RetroArch, RetroAchievements and Steam, with full controller support. On dual-screen handhelds such as the AYN Thor the companion panel lives on the second screen while you play on the first, which is what the app was built around.

On dual-screen devices, release builds capture the screen opposite the Game Twin window. The first shot prompts you to enable **Game Twin screenshots** in Android Accessibility settings. Return to Game Twin and press the screenshot button again after enabling it. Debug builds, including the GitHub Actions APK, use Android’s standard screen-capture consent prompt.

---

## Getting started

1. Install the APK from [Releases](https://github.com/alpha-minus/game-twin/releases/latest), or add the repo to Obtainium with the badge above.
2. Add a game manually to start with Guides, Images, and Browser. Game Twin uses internal storage automatically. Back up your library before uninstalling.
3. In a vault, tap **Tools** in the bottom bar to preview tools, customize the bar or enable everything with **Full experience**. Guides, Images and Checklists require Browser. Turn all three off to hide Browser. Add **Sleep** to the bottom bar to darken the screen, then tap anywhere to wake.
4. Open **Journey** from the library’s top bar to preview unlock timelines. Find optional account setup under **Achievements** and **AI Assistant**.
5. Use **Settings → Library Data & Sync → Choose library folder** to choose an external folder for your library or load an existing one. For automatic game detection, connect RetroAchievements or Steam, or pick your ES-DE, Cocoon, or RetroArch folder in Settings.

---

## Tutorial videos

Watch [Essentials (1:47)](tutorials/v1/tour_essentials.mp4) to see Game Twin detect a game, suggest a walkthrough and show it over gameplay. Search for a map, save a screenshot, check achievements and choose the tools you want. See how your library travels between handhelds and phones with folder sync.

[Full Features (4:53)](tutorials/v1/tour_full_features.mp4) starts with title-specific guide recommendations, including Zelda Dungeon for Ocarina of Time. Learn to save chapters, bookmark a video in Browser, find files in connected frontend folders or storage folders you add, jump between chapters with markers, search a saved guide set, and drag an enlarged ASCII maze. Later chapters cover code wheels, maps, Browser, checklists, screenshots, achievements, Journey, Gemini, Overlay Mode, Sleep, adaptive lighting and library sync.

| Feature | Preview | Feature | Preview |
| --- | --- | --- | --- |
| Guides | [0:41](tutorials/v1/preview_guides.mp4) | Images | [0:18](tutorials/v1/preview_images.mp4) |
| Achievements | [0:14](tutorials/v1/preview_achievements.mp4) | Journey | [0:14](tutorials/v1/preview_journey.mp4) |
| Checklists | [0:16](tutorials/v1/preview_checklists.mp4) | Browser | [0:21](tutorials/v1/preview_browser.mp4) |
| AI Assistant | [0:15](tutorials/v1/preview_ai.mp4) | Sleep | [0:15](tutorials/v1/preview_sleep.mp4) |
| Notes | [0:12](tutorials/v1/preview_notes.mp4) | | |

Replay a tour from **Settings → About → Take a tour**. Tap the time and topic below or beside the video to jump to a chapter. Open feature previews in **Tools**. The first viewing needs an internet connection. Game Twin saves each video on your device for offline playback and checks for updates when you open it again.

---

## Privacy

No analytics, no ads, no behavioural tracking, no user account, and no server operated by me. Your library, guides, maps, checklists, images and any credentials you enter stay on your device and in the folders you choose to sync.

The app does reach the network for things you ask it to do: artwork and metadata, the RetroAchievements and Steam APIs with credentials you supply, GitHub for updates and tutorial videos, the built-in browser, and Google Gemini if you switch the AI assistant on with your own key.

**Read the full policy for exactly what is sent, to whom, and on what legal basis:**
[Datenschutzerklärung (DE)](https://game-twin.app/datenschutz-app) · [Privacy policy (EN)](https://game-twin.app/privacy-app)

---

## Legal

- **[Impressum](https://game-twin.app/impressum)**
- **Privacy policy:** [Deutsch](https://game-twin.app/datenschutz-app) · [English](https://game-twin.app/privacy-app)
- **Terms of use:** [Deutsch](https://game-twin.app/nutzungsbedingungen) · [English](https://game-twin.app/terms)

The terms of use and the privacy policy linked above are the binding versions, and the same text ships inside the app under Settings, About.

### Licensing

Copyright © 2026 Mert Aslantürk.

Game Twin is free software: you can redistribute it and/or modify it under the terms of the **GNU General Public License** as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [`LICENSE`](LICENSE) for the full text.

The open-source components the app bundles keep their own licenses; their notices are in [`THIRD_PARTY_NOTICES.txt`](THIRD_PARTY_NOTICES.txt) and, in the app, under **Settings, About, Open Source Licenses**.

Optional paid Special Editions add cosmetic app logos and change nothing else; every feature is free for everyone. They are sold by Sold through Link, LLC (formerly Lemon Squeezy) as Merchant of Record, so the purchase contract is with them.

### Name and artwork

The GPL covers the source code. It does **not** grant rights to the **Game Twin name and logo** or to the **edition artwork** (the app icons, emblems and splash images under `app/src/main/res/drawable-nodpi/`, `app/src/main/res/mipmap-*/` and `app/src/main/res/drawable-*/app_emblem_*`). All rights to those are reserved. If you distribute a modified build, replace them and give it a different name, so nobody mistakes it for the official app.

### Third-party content and trademarks

Game Twin is an independent project and is **not affiliated with, endorsed by or sponsored by** any of the platforms it works with, including RetroAchievements, Valve/Steam, GameFAQs, GameSpot, Fandom, IGN, StrategyWiki, VGMaps, Neoseeker, YouTube/Google, RetroArch, EmulationStation Desktop Edition (ES-DE), Cocoon and Obtainium. All product names, logos and trademarks belong to their respective owners and are used for identification only.

Guides, walkthroughs, maps, box art and other reference material you view or save through Game Twin remain the **copyrighted property of their authors and the sites hosting them**. Game Twin does not host, create, sell or redistribute any of it; it helps you find and keep your own copy, on your own device, for personal, non-commercial use. You are responsible for complying with the terms of each source you access. Rights holders with a concern can reach me at the address below.

---

## Building from source

Requirements: JDK 17 and the Android SDK (compileSdk 35). Point Gradle at your SDK with `sdk.dir` in `local.properties` (Android Studio does this for you), then:

```sh
./gradlew assembleDebug          # debug APK
./gradlew testDebugUnitTest      # unit tests (Robolectric, no device needed)
```

**API keys.** Nothing secret is checked in. Every online feature works with keys the user enters in Settings (Steam Web API, SteamGridDB, RetroAchievements, Gemini). Official builds additionally bundle default keys, which the build reads from `local.properties`:

```properties
steamApiKey=...
steamGridDbApiKey=...
theGamesDbApiKey=...
retroAchievementsApiKey=...
keyObfuscationMask=<any random string>
```

Leave them out and the app builds normally, just without defaults. If you set any of them, release builds refuse to package until all five are present, so a release never ships a half-configured key set. The obfuscation only keeps keys out of plain-text greps of the APK; anyone can extract a bundled key, so use keys you are allowed to share with your users.

**Release signing.** Release builds are signed with the keystore described by `app/keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Without that file the release APK is left unsigned.

**Catalog updates.** The app bundles the game title list and curated guide catalogs from `app/src/main/assets/`. It checks the public `main` branch for updates in the background when the app comes to the foreground, at most once a day after a successful download. To publish an update without a new APK, edit `retro_and_indie_games_unique.csv`, `guide_series_catalog.json`, `code_wheels.json`, or the GameFAQs, Steam, StrategyWiki, and VGMaps catalog JSON files at their existing paths and merge the changes into `main`. Keep the existing file formats so installed app versions can read them.

**Test fixtures.** The parser tests for guide sites run against dummy pages: the markup of real GameFAQs, IGN, VGMaps and other pages with every word of their text replaced, so no third-party content is included. The bundled guide catalogs are regenerated by `@Ignore`d tests from page captures you save locally under `app/catalog-sources/` (git-ignored); each regenerator's KDoc lists the steps.

---

## Feedback and support

- [GitHub Discussions](https://github.com/alpha-minus/game-twin/discussions)
- [Report an issue](https://github.com/alpha-minus/game-twin/issues/new)
- Email: <hello@game-twin.app>
