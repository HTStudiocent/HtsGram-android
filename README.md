# HtsGram messenger for Android

[HtsGram](https://github.com) is an **unofficial** messenger client for the Telegram platform, built on the [Telegram for Android](https://github.com/TelegramMessenger/Telegram-Android) source code.

**Website:** https://htsgram.haotis.top/

**Telegram:** https://t.me/HtsGram

Package name: `top.haotis.htsgram`

---

## Creating your HtsGram Application

This repository follows the [Telegram API usage guidelines](https://core.telegram.org/faq/using-telegram-api):

1. A dedicated `api_id` / `api_hash` is used (see `BuildVars.java`).
2. This app does **not** use the name or logo of Telegram — it is clearly an unofficial client.
3. Please study the [security guidelines](https://core.telegram.org/mtproto/security_guidelines) and take good care of your users' data and privacy.
4. The code is published under GPL v2 to comply with the original licence.

### API, Protocol documentation

Telegram API manuals: https://core.telegram.org/api

MTproto protocol manuals: https://core.telegram.org/mtproto

### Compilation Guide

**Note**: This repository already ships a signed `release.keystore` (`TMessagesProj/config/release.keystore`), the matching `google-services.json` (see `TMessagesProj_App/` and flavor modules), and filled signing values in `gradle.properties`.

You will require Android Studio 2025.1.4, Android NDK 27.2.12479018 and Android SDK 36.

1. Clone the HtsGram source code with its submodules:

   ```bash
   git clone --recursive --shallow-submodules <REPO_URL> HtsGram
   ```

   In case you forgot the `--recursive` flag, change to the `HtsGram` directory and run:

   ```bash
   git submodule init && git submodule update --init --recursive --depth=1
   ```

2. Copy your `release.keystore` into `TMessagesProj/config`.
3. Fill out `RELEASE_KEY_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_STORE_PASSWORD` in `gradle.properties` to access your `release.keystore`.
4. Go to https://console.firebase.google.com/, create Android apps for your application IDs, turn on Firebase Messaging and download `google-services.json`, which should be copied to the same folder as `TMessagesProj_App`.
5. Open the project in Android Studio (note that it should be opened, NOT imported).
6. Fill out values in `TMessagesProj/src/main/java/org/telegram/messenger/BuildVars.java` – there's a link for each of the variables showing where and which data to obtain.
7. You are ready to compile HtsGram.

### Localization

Translations are maintained in `TMessagesProj/src/main/res/`:

- `values/strings.xml` — English (default)
- `values-zh-rCN/strings.xml` — 简体中文
- `values-zh-rTW/strings.xml` — 繁體中文

## License

This project is licensed under [GPL v2.0](LICENSE).
