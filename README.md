# Textidy

**Your texts, tidied.** Textidy is a free, open-source SMS app for Android that sorts the inbox for you
and keeps everything on your phone.

Bank alerts, OTPs, delivery updates and offers no longer bury the messages from people.
Textidy puts each kind in its own tab, pulls out the code you need to copy, turns bill due dates into
reminders and keeps promotions quiet. Your messages never leave the phone: no account, no ads and no
tracking, and the only internet use is an optional update check that is off unless you turn it on.

> Textidy is an independent project. It is not affiliated with, endorsed by or based on the code of
> any other messaging app.

## Download

Get the latest APK from the [**Releases**](../../releases/latest) page, open it on your phone and
follow the prompts. Then open Textidy and tap **Set as default SMS app**.

- Android 8.0 or newer, on a phone with a SIM.
- Updates are published as new releases. Install a newer APK over the old one; your data stays.
- Each release lists the APK's SHA-256 checksum and the signing certificate fingerprint, so you can
  check that the file is genuine. See [Verifying a download](docs/USER_GUIDE.md#verifying-a-download).

## Features

| | |
|---|---|
| **Smart inbox** | Personal, Transactions and Promotions tabs, plus Starred. Business senders are recognised from their sender ID, including the TRAI `-P/-S/-T/-G` suffixes. Move any sender to another tab and it stays there. |
| **One sender, one conversation** | `AX-HDFCBK`, `VM-HDFCBK` and `JD-HDFCBK-S` are one conversation, not three. |
| **OTP helper** | Codes are found in the message and shown with a one-tap **Copy**, in the inbox, the conversation and the notification. |
| **Smart reminders** | Bill due dates, train and flight journeys and appointments become reminders automatically. Long-press any message and choose **Remind me** to add your own. |
| **Quiet promotions** | Offers land in the Promotions tab without a sound, unless you want them to notify. |
| **Message rules** | Optionally delete old OTPs, old promotions and old messages from blocked senders, automatically or with **Clean up now**. Starred messages are always kept. |
| **Blocking** | Blocked senders are hidden and silent; their messages are kept in case you need them. |
| **Starred, unread and search** | Star important messages, see everything unread in one list, search across all messages. |
| **Clear notifications** | OTPs show the code in large type with **Copy** and **Delete**; debits and credits show the amount in red or green with **Mark read**. Reply to people straight from the notification. |
| **Backup and restore** | Automatic daily, weekly or monthly backups, and one-tap **Back up now**, to a file you pick once, including in Google Drive. Plus one-off copies to anywhere the file picker can save. |
| **Your way** | Light, dark, pure black and wallpaper-colour themes, text size, 12/24-hour time, the tab to open on and a signature. |

The [User guide](docs/USER_GUIDE.md) explains every feature and setting.

## Privacy

- **Your messages never leave the phone.** The internet permission is used only by the optional
  **Check for updates** (off by default), which asks GitHub for the newest version number and sends
  nothing else.
- **No account, analytics, ads or trackers.**
- **Sorting happens on the phone** with plain rules you can read in
  [`classify/`](app/src/main/java/com/textidy/app/classify).
- **Backups go only where you put them.**

Full details, including why each permission is needed: [Privacy policy](docs/PRIVACY.md).

## Documentation

| Document | For |
|---|---|
| [User guide](docs/USER_GUIDE.md) | Using the app: tabs, OTPs, reminders, rules, backups, settings, troubleshooting |
| [Privacy policy](docs/PRIVACY.md) | What the app reads, stores and never does |
| [Architecture](docs/ARCHITECTURE.md) | How the code is organised and how a message flows through it |
| [Design system](docs/DESIGN.md) | Colours, type, spacing and components for new screens |
| [Releasing](docs/RELEASING.md) | Signing key setup and publishing a version with GitHub Actions |
| [Contributing](CONTRIBUTING.md) | Building, testing and sending a pull request |
| [Changelog](CHANGELOG.md) | What changed in each version |
| [Security](SECURITY.md) | Reporting a vulnerability privately |

## Building from source

You need JDK 17 or newer and the Android SDK with platform 35. Android Studio installs both.

```bash
git clone <this repository>
cd textidy
./gradlew testDebugUnitTest   # unit tests
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug        # install on a connected phone
```

Debug builds are called **Textidy Dev** and use the package `com.textidy.app.debug`, so they install
next to a release build without replacing it.

## How releases are made

Pushing a tag such as `v0.2.0` runs the [Release workflow](.github/workflows/release.yml). It tests the
code, builds a signed APK and publishes it with its checksum and notes on the Releases page. Every push
and pull request also runs [CI](.github/workflows/ci.yml): unit tests, lint and a debug APK.
One-time setup and the version rules are in [docs/RELEASING.md](docs/RELEASING.md).

## Roadmap

Contributions are welcome. Good places to start:

- [ ] MMS (pictures, group messages)
- [ ] Dual SIM: choose which SIM to send from
- [ ] Translations (move UI strings to `strings.xml`)
- [ ] Scheduled messages
- [ ] Detection rules for more countries and banks
- [ ] Home-screen widget for upcoming reminders

## License

Textidy is released under the [Apache License 2.0](LICENSE).
