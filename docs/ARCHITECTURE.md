# Architecture

How Textidy is put together, for people changing the code. For the visual rules see
[DESIGN.md](DESIGN.md).

## Principles

- **Android owns the messages.** SMS live in the system provider (`content://sms`). Textidy reads and
  writes them there and never copies the inbox into its own database. Switching SMS apps loses nothing.
- **Everything on the device.** Messages and everything about them stay on the phone. `INTERNET` is
  there only for the optional update check (`update/UpdateChecker.kt`, off by default) and may not
  be used for anything else (see [CONTRIBUTING.md](../CONTRIBUTING.md)).
- **Plain rules, not models.** Classification is readable Kotlin with unit tests, in `classify/`.
- **Small.** Kotlin, Jetpack Compose and a few AndroidX libraries. No DI framework, no networking or
  analytics SDKs.

## Stack

| | |
|---|---|
| Language | Kotlin 2.1, JVM 17 |
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Storage | Room (app metadata), DataStore Preferences (settings), the system SMS provider (messages) |
| Background | WorkManager |
| Min / target SDK | 26 (Android 8.0) / 35 |
| Build | Gradle 8.11 with a version catalog (`gradle/libs.versions.toml`), KSP for Room |

## Source layout

```
app/src/main/java/com/textidy/app/
├── TextidyApp.kt        Application + AppContainer (hand-wired dependencies)
├── MainActivity.kt      Single activity; theme, edge-to-edge, routes incoming intents
├── classify/            Pure Kotlin rules, unit-tested (no Android imports)
│   ├── SenderInfo           business vs person, TRAI suffix, sender key
│   ├── MessageClassifier    message kind and inbox tab
│   ├── OtpExtractor         finds the one-time code
│   └── ReminderExtractor    bills, journeys, appointments (+ DateFinder)
├── data/
│   ├── SmsRepository        all access to content://sms: conversations, search, insert, delete
│   ├── SettingsRepository   AppSettings in DataStore
│   ├── ContactResolver      contact names (cached), optional permission
│   ├── BackupManager        streaming JSON export/import, folder backups via SAF
│   ├── db/                  Room: AppDatabase, entities, DAOs
│   └── model/               UI-facing models (Conversation, SmsMessage, Category…)
├── sms/                 Default-SMS-app plumbing
│   ├── SmsDeliverReceiver       SMS_DELIVER broadcast → IncomingMessageProcessor
│   ├── IncomingMessageProcessor stores, classifies, makes reminders, notifies
│   ├── SmsSender                multipart send with sent/delivered PendingIntents
│   ├── SmsStatusReceiver        updates sent / failed / delivered status
│   ├── MmsWapPushReceiver       tells the user MMS isn't supported yet
│   ├── HeadlessSmsSendService   "respond via message" from the dialer
│   └── DefaultSmsHelper         role checks and the "set as default" intent
├── notify/              Notification channels, message/OTP/reminder notifications, action receiver
├── work/                ReminderScheduler + ReminderWorker, CleanupWorker, AutoBackupWorker
└── ui/                  Compose screens (one package per screen) on ui/theme + ui/components
```

Tests are in `app/src/test/java/com/textidy/app/` and run on the JVM (`./gradlew testDebugUnitTest`).

## Dependencies without a framework

`TextidyApp.onCreate()` builds one `AppContainer` that owns the database, repositories, notifier,
sender, incoming processor and backup manager. Anything with a `Context` reaches it via the
`Context.appContainer` extension. ViewModels read it in their constructor. That's enough for an app this
size, and it keeps start-up free of reflection.

## Data

### Messages: the system provider

`SmsRepository` is the only class that touches `content://sms`.

- **Conversations.** Android groups messages into threads by address. Textidy regroups them by
  **sender key** (`SenderInfo.senderKey`):
  - businesses → `b:<NAME>`, so `AX-HDFCBK`, `VM-HDFCBK` and `JD-HDFCBK-S` all become `b:HDFCBK`;
  - people → `p:<last 10 digits>`, so `+91 98765 43210` and `9876543210` match.

  `loadConversations()` builds one `Conversation` per key with its latest message, unread count,
  category and the system thread IDs behind it.
- **Live updates.** `changes()` is a `Flow` backed by a `ContentObserver`, so the inbox refreshes when
  any app changes the store.
- **Writes** (insert incoming/outgoing, mark read, delete, status updates) only succeed while Textidy
  is the default SMS app. Android silently ignores them otherwise, so callers check
  `DefaultSmsHelper.isDefault()` first and the UI shows a read-only banner.

### App data: Room

`AppDatabase` (`textidy.db`) holds only what Android doesn't:

| Table | Holds |
|---|---|
| `sender_override` | Tab chosen by the user for a sender key |
| `blocked_sender` | Blocked sender keys |
| `starred_message` | Starred message IDs, with a copy of the text and date |
| `reminder` | Reminders: type, title, amount, due date, status, source message |

The schema is exported to `app/schemas/` (KSP `room.schemaLocation`). When you change an entity, bump
the database version, add a migration and commit the new schema JSON.

### Settings: DataStore

`SettingsRepository` maps preference keys to the immutable `AppSettings` data class, exposed as a
`Flow`. Enum values are stored by name and fall back to defaults if unknown, so removing an option
can't crash old installs.

## Incoming message flow

```
SMS_DELIVER broadcast
  └─ SmsDeliverReceiver            joins multipart PDUs, goAsync()
       └─ IncomingMessageProcessor.process()
            1. SmsRepository.insertIncoming()      write to content://sms
            2. blocked? → mark read, stop          (kept, hidden, silent)
            3. MessageClassifier.classify()        OTP / TRANSACTION / PROMOTION / PERSONAL
            4. smart reminders on + TRANSACTION
                 → ReminderExtractor → Room → ReminderScheduler (WorkManager)
            5. pick a channel: OTP > contact > user's tab override > classified kind
            6. promotions channel and "Notify for promotions" off → stop
            7. Notifier.showMessage()              Copy / Reply / Mark read actions
```

## Classification

All in `classify/`, all pure functions.

**Business or person** (`SenderInfo.isBusiness`): any letter in the address, or a short code of 1–6
digits, is a business. Business IDs can't receive replies (`canReply`).

**Message kind** (`MessageClassifier.classify`):

1. An OTP is found → `OTP`.
2. Business with a TRAI suffix: `-P` → `PROMOTION`; `-T`, `-S`, `-G` → `TRANSACTION`.
3. Otherwise a keyword score: distinct promotional words (+2 for a percentage, +1 for a link) against
   distinct transactional words. Businesses go to the higher score (ties → transaction). People
   stay `PERSONAL` unless one score is clearly high (≥ 3); a transaction also needs a money amount.

**Inbox tab** (`MessageClassifier.categorize`), from the conversation's recent messages:

1. A user override (Room) always wins (applied by the repository).
2. Contacts, and people you've written to → Personal.
3. Business with a TRAI suffix → by suffix.
4. Otherwise a majority of the recent received messages' kinds.

**OTP** (`OtpExtractor`): the message must contain an OTP keyword (OTP, verification, passcode,
`code` not preceded by promo/coupon…). The candidate is the standalone 4–8 digit number (or
`123-456`) closest to a keyword, skipping amounts, masked numbers (`XX1234`), decimals, dates and times.

**Reminders** (`ReminderExtractor`): a trigger phrase (due / pay by, PNR / DOJ / flight,
appointment / scheduled for) plus a date that `DateFinder` reads day-first: `15/12/2026`,
`15-12-26`, `2026-12-15`, `15 Dec`, `15th December 2026` and `Dec 15`. A date without a year is
taken as this year's, or next year's if that would be more than 60 days ago. "Already paid" messages are skipped. Bills also pick up the amount.

To improve detection, add a failing test with a made-up message to the matching test class first.

## Background work

| Work | Kind | When | Does |
|---|---|---|---|
| `reminder-<id>` | One-off | 10:00 the day before the due date, else 09:00 on the day, else now | Shows the reminder notification |
| `message-cleanup` | Periodic, 6 h, `KEEP` | Scheduled at app start | Runs enabled message rules. Skips if no rule is on or Textidy isn't the default SMS app. |
| `auto-backup` | Periodic, every N days, `UPDATE` | When automatic backup is turned on | Writes `textidy-auto-backup.json` to the chosen folder. Needs battery not low and storage not low. Retries on errors, fails if folder access was revoked. |

The message rules live in `AppContainer.runCleanupRules()` and are shared by the worker and the
**Clean up now** button. They never delete sent messages or starred messages, and the promotions rule
only touches business senders.

## Notifications

Channels (`Notifier.createChannels`): `personal` (high), `otp` (high), `transactions` (default),
`promotions` (low), `reminders` (high), `general` (default). Users tune them in Android settings.

Notification actions are handled by `NotificationActionReceiver`: copy OTP, mark read, inline reply
(sent with the signature) and mark a reminder done. OTP notifications time out after 15 minutes.
Notification IDs are derived from the sender key, so one conversation has one notification.

## Backup format

`BackupManager` streams JSON with `JsonWriter`/`JsonReader`, so large inboxes never sit in memory.

```json
{
  "format": "textidy-backup",
  "version": 1,
  "exportedAt": 1764892800000,
  "messages":   [{ "address": "AX-HDFCBK", "body": "…", "date": 0, "dateSent": 0, "type": 1, "read": true }],
  "blocked":    [{ "key": "b:SPAMCO", "address": "VM-SPAMCO", "blockedAt": 0 }],
  "categories": [{ "key": "b:SWIGGY", "category": "TRANSACTIONS" }],
  "starred":    [ … ],
  "reminders":  [ … ]
}
```

- `type` is the provider's message type (1 inbox, 2 sent…). Drafts aren't exported.
- Import is idempotent: a message is skipped if one with the same address, date, type and body exists.
- `format` may also be `smsora-backup`, the name used by builds before the rename.
- Folder backups use the Storage Access Framework: the folder's tree URI and a persistable permission
  are kept in settings, and the old folder's permission is released when the user picks a new one.

## UI

One activity hosting a Navigation Compose graph (`ui/AppRoot.kt`):

| Route | Screen |
|---|---|
| `inbox` | Tabs (pager), conversation list, menu, FAB |
| `conversation/{key}?address=` | Messages with one sender, composer |
| `compose?to=&body=` | New message (also from `sms:` links and shared text) |
| `search`, `unread`, `reminders`, `blocked`, `settings` | As named |

Incoming intents (notification taps, `sms:` links, shares) are put in a `StateFlow` by `MainActivity`
and routed once by `AppRoot`.

Each screen has a ViewModel that exposes `StateFlow`s and calls the container. Screens use only the
tokens and components from `ui/theme` and `ui/components`. Text size, pure black and 12/24-hour time
are applied once in `TextidyTheme` and `TimeFormat`, so screens don't handle them.

## Build variants

| | `debug` | `release` |
|---|---|---|
| Application ID | `com.textidy.app.debug` | `com.textidy.app` |
| Label | Textidy Dev | Textidy |
| Minified (R8) | No | Yes, with resource shrinking |
| Signed with | Debug key | Release key from environment variables |

Version name and code come from `TEXTIDY_VERSION_NAME` / `TEXTIDY_VERSION_CODE` (set by the release
workflow from the tag). The **Source code** link in About comes from `TEXTIDY_SOURCE_URL`, or from the
repository when built by GitHub Actions. See [RELEASING.md](RELEASING.md).
