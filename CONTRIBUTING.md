# Contributing to Textidy

Thanks for helping! Bug reports, detection rules, translations and code are all welcome.

## Ground rules

- **Write your own code.** Do not copy code, images or text from other apps, including
  decompiled ones. Contributions must be your own work, or properly licensed open-source code
  with its license kept intact.
- **Privacy first.** No analytics, trackers or ads. The only network call is the optional update
  check (off by default, `update/UpdateChecker.kt`); `INTERNET` must not be used for anything else.
- **Keep it small.** Prefer plain Kotlin and AndroidX over new dependencies.
- **No real personal data.** Never paste real messages, phone numbers, names or account numbers into
  issues, tests or screenshots. Make up realistic ones instead (`XX1234`, `Rs 1,000`, `98XXXXXX10`).
- **Be kind.** See the [Code of conduct](CODE_OF_CONDUCT.md).

## Setting up

1. Install [Android Studio](https://developer.android.com/studio), or JDK 17+ and the Android SDK with
   platform 35.
2. Fork and clone the repository, then open it in Android Studio, or use the command line:

   ```bash
   ./gradlew testDebugUnitTest   # unit tests (JVM, no phone needed)
   ./gradlew lintDebug           # Android lint
   ./gradlew installDebug        # install "Textidy Dev" on a connected phone
   ```

3. On the phone, open **Textidy Dev** and set it as the default SMS app to test receiving and sending.
   Switch back to your usual app when you're done; your messages stay on the phone.

A spare phone or an emulator is best. In the emulator you can send yourself an SMS from
**Extended controls → Phone**, or with `adb emu sms send 5551234 "Your OTP is 482913"`.

Read [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) to find your way around the code, and
[docs/DESIGN.md](docs/DESIGN.md) before changing the UI.

## Making a change

1. Create a branch: `git checkout -b fix-otp-detection`.
2. Make your change. Keep each pull request to one topic.
3. Add or update tests:
   - Anything in `classify/` needs a unit test with a made-up message.
   - Logic that doesn't need Android should live in a plain Kotlin class so it can be unit-tested.
4. Run `./gradlew testDebugUnitTest lintDebug assembleDebug`.
5. Open a pull request. Say what changed and why, how you tested it, and on which phone and
   Android version. Add a screenshot for UI changes (with made-up messages).

CI runs the same checks on every pull request and attaches a debug APK reviewers can install.

### Code style

- Kotlin official style (`kotlin.code.style=official`); Android Studio's **Reformat code** applies it.
- Name things for what they do. Comment the *why*, not the *what*.
- UI: use the tokens and components from `ui/theme` and `ui/components`. Never hard-code a colour in a
  screen. Write UI text in plain words ("Codes older than 1 week", not "OTP retention: 7d").
- Anything that deletes data must be off by default, say exactly what it will delete, and keep
  starred messages.

### Changing the database

Room schemas are exported to `app/schemas/`. If you change an entity: bump the version in
`AppDatabase`, add a migration, and commit the new schema JSON with your change.

### Permissions

Don't add a permission without discussing it in an issue first. If one is added, update
[docs/PRIVACY.md](docs/PRIVACY.md) in the same pull request.

## Improving detection rules

Most mistakes are fixed by a small change to a regular expression in `classify/`:

| Problem | File | Test |
|---|---|---|
| Wrong tab | `MessageClassifier.kt`, `SenderInfo.kt` | `MessageClassifierTest` |
| OTP missed or wrong number picked | `OtpExtractor.kt` | `OtpExtractorTest` |
| Due date or journey missed | `ReminderExtractor.kt` | `ReminderExtractorTest` |

Write the failing test first, with the message reworded and personal details replaced, then make it pass
without breaking the other tests.

## Reporting a misclassified message

[Open an issue](../../issues/new/choose) using the **Wrong tab or missed OTP** template. Include:

- the sender ID (for example `AX-BANKXX-S`),
- the tab it landed in and the tab you expected (or the OTP it should have found),
- the message text **with personal details replaced** (`XX1234`, `Rs 1,000`, `98XXXXXX10`).

## Reporting a bug

Use the **Bug report** template. Include the app version (Settings → About), your phone and Android
version, what you did, what you expected and what happened.

## Security

Please don't open public issues for security problems. See [SECURITY.md](SECURITY.md).

## License

By contributing, you agree that your contributions are licensed under the
[Apache License 2.0](LICENSE), the project's license.
