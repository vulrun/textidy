# Changelog

All notable changes to Textidy are listed here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow
[Semantic Versioning](https://semver.org/).

The release workflow copies the section for a version into its GitHub Release notes, so add a section
before tagging (see [docs/RELEASING.md](docs/RELEASING.md)).

## [Unreleased]

## [0.4.0] - 2026-12-05

### Added

- **Settings → Lock screen**: OTP and payment notifications are now kept off the lock screen until you
  unlock (they still make their sound). Choose **Hide all messages** to hide every message notification,
  or **Follow phone setting** to show them as before.
- **Settings → About → Check for updates**, off by default. When on, Textidy asks GitHub once a day
  for the newest version; a dot on **⋮** and **Update available** in Settings open the release page.

### Changed

- Textidy now has the internet permission, used only by the optional update check. Until you turn it
  on, the app makes no network connections. See docs/PRIVACY.md.

## [0.3.0] - 2026-12-05

### Added

- Payment notifications: when a bank, card, wallet or UPI message says money was debited or credited,
  the notification shows the amount in large type, red for a debit and green for a credit, with the
  account's last digits and a **Mark read** button.

### Changed

- OTP notifications show the code in large type with **Copy** and **Delete** buttons. Delete removes
  that message.

## [0.2.1] - 2026-12-05

### Changed

- Text outside messages is a little smaller and avatars in lists are smaller, so more fits on the
  screen at the phone's default display size. Message text keeps its size.
- **Reminders** moved from the inbox's top bar into the **⋮** menu.

## [0.2.0] - 2026-12-05

### Changed

- Back up now and automatic backups can save to Google Drive. Choose the backup file once (for example
  in a Textidy folder in Drive); after that, Back up now replaces it with one tap. A backup folder
  chosen in 0.1.0 keeps working. **Backup folder** in Settings is now **Backup location**.
- The About card in Settings uses the same plain style as the other sections.

## [0.1.0]

First public release.

### Added

- Smart inbox with Personal, Transactions, Promotions and Starred tabs. Business senders are recognised
  from their sender ID, including TRAI `-P/-S/-T/-G` suffixes, and any sender can be moved to another tab.
- One conversation per sender, even when a business uses several sender IDs.
- One-time passwords shown with a one-tap Copy in the inbox, the conversation and the notification.
- Smart reminders for bill due dates, journeys and appointments, plus **Remind me** on any message.
- Quiet promotions: offers don't notify unless you turn it on.
- Blocking that hides and silences a sender but keeps their messages.
- Unread messages list, Mark all as read (with confirmation), search and starred messages.
- Quick reply, copy and mark as read from notifications; a notification channel for each kind of message.
- Message rules to delete old OTPs, promotions and blocked senders' messages, automatically or with
  Clean up now. Starred and sent messages are always kept.
- Automatic daily, weekly or monthly backup to a chosen folder; one-off backup copies; restore without
  duplicates.
- Settings for the start tab, text size, 24-hour time, signature, delivery reports, theme, pure black
  and wallpaper colours.
- Read-only mode for trying the app before making it the default SMS app.
