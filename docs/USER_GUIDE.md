# Textidy user guide

Everything Textidy does, and every setting, in one place.

- [Getting started](#getting-started)
- [The inbox](#the-inbox)
- [Conversations](#conversations)
- [One-time passwords](#one-time-passwords)
- [Reminders](#reminders)
- [Notifications](#notifications)
- [Blocking](#blocking)
- [Message rules](#message-rules)
- [Backup and restore](#backup-and-restore)
- [Settings reference](#settings-reference)
- [Updating, switching apps and uninstalling](#updating-switching-apps-and-uninstalling)
- [Verifying a download](#verifying-a-download)
- [Troubleshooting](#troubleshooting)
- [FAQ](#faq)

## Getting started

### Install

1. Open the [Releases](../../../releases/latest) page on your phone and download `textidy-x.y.z.apk`.
2. Open the file. If Android says installs from this source are blocked, tap **Settings**, allow it,
   and go back.
3. Tap **Install**, then **Open**.

You need Android 8.0 or newer and a phone that can send SMS.

### Make Textidy your SMS app

Android lets only one app at a time receive, send and delete SMS: the *default SMS app*. On the
welcome screen tap **Set as default SMS app** and confirm. Textidy then asks for notifications and,
optionally, contacts so it can show names instead of numbers.

You can also tap **Just look around (read-only)** to try the app first. In read-only mode you can
browse and search, but you can't send, receive, delete or restore messages. A banner at the top of the
screen offers to make Textidy the default when you're ready.

Your messages are stored by Android itself, not inside Textidy. Switching SMS apps never loses them.

## The inbox

### Tabs

| Tab | What lands there |
|---|---|
| **Personal** | People: your contacts, numbers you've replied to and anything that reads like a normal conversation |
| **Transactions** | Banks, payments, orders, deliveries, bookings, bills, one-time passwords and government senders |
| **Promotions** | Offers, sales and marketing |
| **Starred** | Messages you starred, newest first |

Each tab shows how many unread conversations it holds. Swipe sideways or tap a tab to switch.

**How sorting works.** In India, businesses send from registered IDs such as `AX-HDFCBK`. Many of
these now end in a letter that says what the message is: `-P` promotional, `-S` service,
`-T` transactional, `-G` government. Textidy uses that letter when it's there. Otherwise it reads the
message for words typical of transactions ("debited", "PNR", "due") or offers ("sale", "% off",
"cashback"). Messages from your contacts always go to Personal. All of this happens on the phone.

**Fix a wrong tab.** Long-press the conversation, choose **Move to Personal**, **Move to Transactions**
or **Move to Promotions**. That sender stays in the new tab from then on.

### One sender, one conversation

A business often sends from several IDs: `AX-HDFCBK`, `VM-HDFCBK`, `JD-HDFCBK-S`. Textidy shows them
as one conversation called **HDFCBK**. Phone numbers are matched on their last 10 digits, so
`+91 98765 43210` and `9876543210` are the same person.

### Inbox actions

Long-press a conversation for:

- **Mark as read**
- **Move to** another tab
- **Block** the sender (see [Blocking](#blocking))
- **Delete conversation** (asks first)

The **⋮** menu at the top has:

- **Unread messages**: every unread conversation across all tabs, in one list.
- **Reminders**: see [Reminders](#reminders). The number next to it is how many are coming up.
- **Mark all as read**: asks first and tells you how many conversations it affects. It is greyed out
  when nothing is unread.
- **Blocked senders**
- **Settings**

The search icon searches the text of every message.
The **Start chat** button writes a new message to a contact or number.

## Conversations

Messages are grouped by day. Your messages are on the right, theirs on the left. If you've turned on
delivery reports, sent messages show **Delivered** once the carrier confirms it.

Long-press a message for:

- **Copy text**
- **Star** / **Unstar**
- **Remind me**: pick a date, and Textidy notifies you about this message
- **Share** to another app
- **Delete** this message

You can't reply to business IDs like `AX-HDFCBK`; they can't receive SMS. The composer is replaced by
a short note saying so.

### Writing

Type in the box at the bottom and tap the send button. After about 100 characters a counter shows how
many SMS parts the message will use, because carriers charge per part. If you've set a
[signature](#sending), it's added on a new line when the message is sent.

You can also start a message from other apps: tapping an `sms:` link or sharing text to Textidy
opens a new message.

## One-time passwords

When a message contains a code (an OTP, verification code, login PIN and so on), Textidy shows it as a
large chip with a **Copy** button:

- in the inbox row,
- in the conversation,
- in the notification, where the code is shown in large type with **Copy** and **Delete** buttons, so
  you can copy it and get rid of the message without opening the app.

The OTP notification removes itself after 15 minutes, since the code has usually expired by then.

Textidy ignores numbers that only look like codes: amounts (`Rs 1234`), masked account numbers
(`XX1234`), dates and times. If it picks the wrong number or misses a code, please
[report it](../CONTRIBUTING.md#reporting-a-misclassified-message).

## Reminders

With **Smart reminders** on (Settings → General), Textidy reads incoming transactional messages for:

| Type | Example | Reminder |
|---|---|---|
| **Bill** | "Your card bill of Rs 4,250 is due on 15-Dec-26" | *Payment due*, with the amount, on the due date |
| **Journey** | "PNR 4521367890, DOJ 20-12-2026" | *Journey · PNR 4521367890*, on the travel date |
| **Appointment** | "Your appointment is scheduled for 18 Dec" | *Appointment*, on that date |

Dates are read day first (15/12/2026), as written in India. A bill message that says it's already
been paid doesn't create a reminder.

You're notified at **10:00 the day before**. If that has passed, at **09:00 on the day**, or straight
away if that has passed too. Tap **Done** in the notification or in the Reminders screen to clear it.

Add your own from any message: long-press it and choose **Remind me**.

The **Reminders** screen (**⋮** menu in the inbox) shows how many are upcoming, overdue and done,
and lists each group. Tap a reminder to open the conversation it came from.

## Notifications

Textidy uses separate Android notification channels, so you can give each kind of message its own
sound and importance in **Settings → Notification settings**:

| Channel | Default |
|---|---|
| Personal messages | Pops up with sound |
| One-time passwords | Pops up with sound |
| Transactions | Sound, no pop-up |
| Promotions | Silent |
| Reminders | Pops up with sound |
| General | Things like a failed send |

Message notifications have **Reply** and **Mark as read** buttons.

OTP notifications show the code in large type with **Copy** and **Delete**. Delete removes that one
message.

When a bank, card, wallet or UPI message says money has been debited or credited, the notification shows
the amount in large type (red for a debit, green for a credit) with the account's last digits and a
**Mark read** button. Bills, payment requests, failed payments and future debits stay ordinary
notifications. Expand any of these notifications to read the whole message.

OTP and payment notifications don't appear on the lock screen; they make their sound and show once
you unlock. Change this in **Settings → Lock screen**: **Hide all messages** keeps every message
notification off the lock screen, and **Follow phone setting** leaves it to your phone's own lock screen
settings. Hiding needs a screen lock (PIN, pattern, password or fingerprint).

Promotions don't notify at all unless you turn on **Notify for promotions**. They still arrive in the
Promotions tab.

## Blocking

Long-press a conversation and choose **Block**. From then on, that sender's messages:

- are hidden from the inbox,
- never notify,
- are marked as read,
- are **kept**, in case you need one later.

See and read them in **⋮ → Blocked senders**. Tap **Unblock** to bring a sender back.

Android's own blocked numbers list (in the Phone app) is separate. Numbers blocked there never reach
any SMS app.

## Message rules

Settings → **Message rules** can delete old messages for you. Every rule is **off** until you
turn it on.

| Rule | Choices | Deletes |
|---|---|---|
| **One-time passwords** | Off, 1 day, 1 week, 1 month | Codes from businesses older than the period |
| **Promotions** | Off, 1 week, 1 month, 3 months | Messages in Promotions conversations from businesses, older than the period |
| **Blocked senders** | Off, 1 week, 1 month, 3 months | Messages from blocked senders older than the period |

For every rule:

- Only **received** messages are deleted. Messages you sent are never touched.
- **Starred messages are always kept.**
- Rules run in the background about every 6 hours, and only while Textidy is the default SMS app.
- **Clean up now** runs them immediately. It first lists exactly what each rule will delete.

Deleted messages can't be recovered unless you have a [backup](#backup-and-restore).

## Backup and restore

A backup is one JSON file containing your messages plus Textidy's own data: tab choices, blocked
senders, starred messages and reminders. It's written by Textidy, on the phone, to the place you
choose. Textidy never uploads it anywhere itself.

### Automatic backup

1. Settings → Backup → **Automatic backup**, and choose **Every day**, **Every week** or **Every month**.
2. The first time, Android's save screen opens with the name `textidy-auto-backup.json`. Choose where
   to keep it and tap **Save**. To keep it in Google Drive, open the menu, pick **Drive**, go to a
   folder (for example one called Textidy) and save there. Drive's app must be installed.

Textidy replaces that one file on schedule. It waits until the battery isn't low and there's enough
storage. **Back up now** replaces it straight away, with one tap; if no file has been chosen yet, it
asks where to save first. A file in Google Drive is uploaded by the Drive app when the phone is online.
The Backup section shows when the last backup ran, how many messages it held and how big it was.

To save somewhere else, tap **Backup location**.

### One-off copy

**Save a copy** writes `textidy-backup-YYYY-MM-DD.json` wherever you choose: Downloads, Google Drive,
a USB stick, or any app that stores files.

### Restore

**Restore** and pick a backup file. Textidy must be the default SMS app to write messages.
Messages already on the phone are skipped, so restoring the same file twice doesn't create
duplicates. Tab choices, blocked senders, stars and reminders are restored as well.

Backups made with earlier test builds (before the app was called Textidy) can also be restored.

A backup file contains your messages in plain text. Store it somewhere you trust.

## Settings reference

### General

| Setting | What it does |
|---|---|
| **Open app on** | The tab shown when Textidy starts: Personal, Transactions, Promotions, or **Latest message** (the tab of whatever arrived last) |
| **Text size** | Small, Default, Large or Largest, on top of your phone's own font size |
| **24-hour time** | Show `14:30` instead of `2:30 PM`. Follows your phone until you change it. |
| **Smart reminders** | Create reminders from bills, journeys and appointments |

### Notifications

| Setting | What it does |
|---|---|
| **Notify for promotions** | Let offers make a sound. Off by default. |
| **Lock screen** | Which message notifications stay off the lock screen until you unlock: **Hide codes and payments** (the default), **Hide all messages**, or **Follow phone setting** |
| **Notification settings** | Android's per-channel settings for Textidy |

### Sending

| Setting | What it does |
|---|---|
| **Signature** | Up to 60 characters added on a new line to messages you send, including quick replies |
| **Delivery reports** | Show **Delivered** under sent messages. Some carriers charge for delivery reports. |

### Message rules and Backup

See [Message rules](#message-rules) and [Backup and restore](#backup-and-restore).

### Appearance

| Setting | What it does |
|---|---|
| **Theme** | System, Light or Dark |
| **Pure black** | Black background in dark theme, easier on OLED screens |
| **Use wallpaper colours** | Take the accent colour from your wallpaper (Android 12+) |

### About

| Setting | What it does |
|---|---|
| **Check for updates** | Off by default. When on, Textidy asks GitHub once a day whether a newer version is out. Nothing else is sent. |
| **Update available** | Shown when there's a newer version (also at the top of Settings, with a dot on **⋮** in the inbox). Opens the release page to download it. |
| **Source code** | The project on GitHub |

## Updating, switching apps and uninstalling

**Updating.** Turn on **Settings → Check for updates** to hear about new versions: a dot appears on
**⋮** and **Update available** opens the release page. Download the newer APK from Releases and
install it over the current one. Your
settings, stars, reminders and blocked list stay. Android only accepts an update signed with the same
key, so always download from this project's Releases page.

**Switching to another SMS app.** Make the other app the default, from its own prompt or from
Android Settings → Apps → Default apps → SMS app. Your messages stay where they are.

**Uninstalling.** Make another app the default first, then uninstall Textidy. Your messages stay on the
phone. Textidy's own data (tab choices, stars, reminders, blocked list, settings) is removed, so make a
[backup](#backup-and-restore) first if you want to keep it.

## Verifying a download

Each release lists two fingerprints:

- **SHA-256 of the APK.** Check the file you downloaded:
  - Linux: `sha256sum textidy-x.y.z.apk`
  - macOS: `shasum -a 256 textidy-x.y.z.apk`
  - Windows (PowerShell): `Get-FileHash textidy-x.y.z.apk`
- **Signing certificate SHA-256.** It is the same for every release. With the Android SDK:
  `apksigner verify --print-certs textidy-x.y.z.apk`. On the phone, apps such as AppVerifier can show it.

If either doesn't match, don't install the file.

## Troubleshooting

**I'm not getting new messages in Textidy.**
Check that Textidy is still the default SMS app (Settings shows **Default SMS app** at the top). Some
updates or other apps switch it back.

**No notifications.**
Allow notifications for Textidy in Android settings. Check the channel for that kind of message in
**Notification settings**. Promotions are silent unless **Notify for promotions** is on.

**A message is in the wrong tab.**
Long-press the conversation → **Move to…**. To help improve the rules for everyone,
[report it](../CONTRIBUTING.md#reporting-a-misclassified-message).

**Automatic backup stopped working.**
If the backup file or its folder was deleted, or the app that stores it was removed, Textidy loses
access. Tap **Backup location** and choose where to save again.

**"Can't open the backup location. Choose it again." or "Can't find the backup file any more."**
Same as above: choose where to save again under **Backup location**.

**Restore says to set Textidy as the default SMS app.**
Android only lets the default SMS app write messages. Make Textidy the default, restore, and switch back
afterwards if you like.

**Picture messages (MMS) don't show.**
MMS isn't supported yet. Textidy notifies you that one arrived, so you can ask the sender to send it
as SMS. MMS support is on the [roadmap](../README.md#roadmap).

**Reminders arrive late or not at all.**
Some phone makers stop background work to save battery. Set Textidy's battery usage to
**Unrestricted** in Android settings.

## FAQ

**Is Textidy really free?**
Yes. No ads, no subscriptions and no paid features. The code is open source under the Apache 2.0 licence.

**Can Textidy read my messages and send them somewhere?**
It reads them to show them to you, which every SMS app must do. It never sends them anywhere. The only
thing that uses the internet is **Check for updates**, which is off unless you turn it on and only asks
GitHub for the newest version number. See [PRIVACY.md](PRIVACY.md#update-check).

**Does it use AI?**
No. Sorting, OTP detection and reminders are plain, readable rules that run on your phone.

**Does it work outside India?**
Yes. Messages from people, contacts and OTPs work anywhere. Business sorting is tuned for Indian sender
IDs, and dates are read day first. Rules for other countries are welcome.

**Does it support RCS or chat features?**
No. Textidy is an SMS app. RCS is only available to carrier-approved apps.

**Is it on the Play Store?**
Not yet. Releases are published on GitHub.
