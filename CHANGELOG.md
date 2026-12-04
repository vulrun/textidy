# Changelog

All notable changes to Textidy are listed here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow
[Semantic Versioning](https://semver.org/).

The release workflow copies the section for a version into its GitHub Release notes, so add a section
before tagging (see [docs/RELEASING.md](docs/RELEASING.md)).

## [Unreleased]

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
