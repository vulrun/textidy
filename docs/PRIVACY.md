# Privacy policy

*Applies to Textidy for Android. Last updated: 5 December 2026.*

## In short

Textidy is an SMS app that works entirely on your phone. It never sends your messages, contacts or
anything else about you to anyone, including us. There is no account, no analytics, no advertising
and no crash reporting service. The only time it uses the internet is the optional update check
(below), which is off unless you turn it on.

## What the app reads, and why

| Data | Why | Where it stays |
|---|---|---|
| SMS messages | To show, sort, search, send and delete them, which is what an SMS app does | Android's own message store on your phone |
| Contacts (optional) | To show names instead of numbers, and to put people you know in the Personal tab | Read when needed; never copied or stored by Textidy |
| Notification settings | To notify you of new messages and reminders | Your phone |

Sorting messages into tabs, finding one-time passwords and spotting due dates are done by rules that
run on the phone. The rules are in the source code
([`classify/`](../app/src/main/java/com/textidy/app/classify)) for anyone to read.

## What the app stores

Besides the messages Android already keeps, Textidy stores a small database and a settings file in its
private app storage:

- the tab you chose for a sender,
- blocked senders,
- starred messages (with a copy of their text, so they stay in Starred),
- reminders,
- your settings.

This data never leaves the phone unless you make a backup. Android's own cloud backup is turned off for
Textidy (`android:allowBackup="false"`), so it isn't copied to your Google account either.
Uninstalling the app deletes it.

## Backups

When you make a backup, Textidy writes one file with your messages and the data above to the place you
choose with Android's file picker. If you pick a place in a cloud app (for example Google Drive), that
cloud app uploads the file under its own privacy policy. Textidy never uploads anything itself. A backup file
is not encrypted, so keep it somewhere you trust.

## Permissions

| Permission | Used for |
|---|---|
| `READ_SMS`, `RECEIVE_SMS`, `SEND_SMS` | Reading, receiving and sending SMS as your default SMS app |
| `RECEIVE_MMS`, `RECEIVE_WAP_PUSH` | Required by Android for every default SMS app. Textidy only uses them to tell you that an MMS arrived. |
| `READ_CONTACTS` (optional) | Showing contact names. The app works without it. |
| `POST_NOTIFICATIONS`, `VIBRATE` | Message and reminder notifications |
| `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`, `FOREGROUND_SERVICE`, `ACCESS_NETWORK_STATE` | Added by Android's WorkManager library, which Textidy uses to run reminders, message rules and automatic backups on schedule, including after a restart. `ACCESS_NETWORK_STATE` lets the daily update check (if you turned it on) wait until the phone is online. |
| `INTERNET` | Only the optional update check. See [Update check](#update-check). |

You can see these in Android settings → Apps → Textidy → Permissions, or in the
[manifest](../app/src/main/AndroidManifest.xml).

## Update check

**Settings → About → Check for updates** is **off** by default. Until you turn it on, Textidy makes
no network connections at all.

When it's on, Textidy asks GitHub's public API for the newest Textidy release
(`api.github.com/repos/<owner>/textidy/releases/latest`) when you turn it on, when you tap the check
row, and about once a day after that. The request contains no messages, contacts, settings or
identifiers: only what any web request has, such as your IP address, which GitHub sees under its own
[privacy statement](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement).
Textidy keeps only the version number, the release page link and when it checked. Turning the switch
off stops the checks and forgets that information.

Textidy never downloads or installs anything by itself: **Update available** opens the release page
in your browser.

## Text messages and costs

Messages you send, and delivery reports if you turn them on, go through your mobile carrier as normal
SMS and may be charged by your carrier.

## Children

Textidy doesn't collect personal data from anyone, children included.

## Changes

If this policy changes, the new version will be published in this file with a new date, and the change
will be listed in the [changelog](../CHANGELOG.md).

## Contact

Questions about privacy: open an issue on this repository. Security problems: see
[SECURITY.md](../SECURITY.md) to report them privately.
