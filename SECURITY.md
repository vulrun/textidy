# Security policy

Textidy handles people's private messages, so security reports are taken seriously.

## Supported versions

Only the [latest release](../../releases/latest) gets security fixes. Please check that a problem
still happens there before reporting it.

## Reporting a vulnerability

**Please don't open a public issue.** Report it privately through GitHub:
**Security → Report a vulnerability** on this repository
([direct link](../../security/advisories/new)).

Include:

- what an attacker can do, and what they need (another app on the phone, a crafted SMS, physical access…),
- steps to reproduce, with made-up data,
- the app version and Android version.

You'll get a reply within 7 days. Once a fix is released, the advisory is published, and you're credited
unless you'd rather not be.

## What counts

In scope, for example:

- another app reading or changing Textidy's data, or using its exported components
  (receivers, services, activities) to send SMS or read messages,
- a crafted SMS that crashes the app, hides messages or runs code,
- backup files written somewhere the user didn't choose,
- any way data could leave the phone without the user's action.

Out of scope:

- attacks that need a rooted or already-compromised phone,
- the content of a backup file the user saved somewhere public (backups aren't encrypted, and the
  user guide says so),
- problems in Android itself, the carrier network or other apps.
