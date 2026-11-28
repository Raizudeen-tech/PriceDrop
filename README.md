# PriceDrop

An Android price tracker built with Jetpack Compose and Material 3 that monitors product pages in the background and notifies you on price drops, target price hits, and stock changes.

## Screenshots

| Watchlist | Track Product | Settings |
| :---: | :---: | :---: |
| <img src="docs/screenshots/watchlist.jpg" alt="PriceDrop Watchlist screen" width="260" /> | <img src="docs/screenshots/track-product.jpg" alt="PriceDrop Track Product screen" width="260" /> | <img src="docs/screenshots/settings.jpg" alt="PriceDrop Settings screen" width="260" /> |

## Features

- **Multi-store auto-extraction**: Built-in extractors and short-link resolution for Flipkart, Amazon, Myntra, Ajio, Meesho, Nykaa, Croma, Tata CLiQ, and Reliance Digital.
- **Visual price picker**: Built-in WebView selector picker for choosing or re-picking custom CSS selectors on any product page.
- **Android Share Sheet integration**: Share product links directly from shopping apps or browsers into PriceDrop.
- **Background monitoring**: Periodic `WorkManager` checks (configurable down to 15-minute intervals), optional Wi-Fi-only mode, and automatic catch-up when connectivity returns.
- **Price history & alerts**: Track lowest/highest/initial prices, sparklines, target prices, percentage drop thresholds, and back-in-stock / price-increase alerts.
- **Local & desktop push notifications**: High-priority local notifications plus optional push delivery via `ntfy` or a custom webhook URL.
- **Theme customization**: System, Light, and Dark modes with selectable color palettes including dynamic wallpaper theming.

## Tech Stack

- **Language & Build**: Kotlin 2.3.20, Android Gradle Plugin 9.0.1, JVM 17
- **SDK**: `minSdk` 26, `compileSdk` / `targetSdk` 36
- **UI**: Jetpack Compose, Material 3 (`1.5.0-alpha18`), Navigation 3, Coil
- **Networking & Parsing**: OkHttp, Jsoup, Android WebView, `kotlinx.serialization`
- **Background Work**: AndroidX WorkManager

## Building

1. Configure `local.properties` with your Android SDK path (`sdk.dir=...`).
2. Optionally create `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) for release signing (otherwise release builds fall back to the debug keystore).
3. Run unit tests or assemble the release APK:

```bash
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

## Release Downloads

Pre-built signed APKs are attached to [GitHub Releases](https://github.com/Raizudeen-tech/PriceDrop/releases).
