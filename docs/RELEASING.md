# Releasing

Releases are built and published by GitHub Actions. You push a tag, and a few minutes later a signed APK
appears on the repository's **Releases** page.

| Workflow | Runs on | Does |
|---|---|---|
| [CI](../.github/workflows/ci.yml) | Every push to `main`, every pull request, or by hand | Unit tests, lint, debug APK (download it from the run's **Artifacts**) |
| [Release](../.github/workflows/release.yml) | A pushed tag `v*` | Unit tests, signed release APK, checksum, GitHub Release with notes |

## One-time setup

### 1. Put the project on GitHub

```bash
git init -b main
git add .
git commit -m "Textidy 0.1.0"
gh repo create textidy --public --source . --push     # or create it on github.com and push
```

Then, in the repository's **Settings**:

- **Actions → General**: allow actions to run. The release workflow asks for `contents: write`
  itself, so the default read-only token setting is fine.
- **Code security → Private vulnerability reporting**: turn it on, so the private report link in
  [SECURITY.md](../SECURITY.md) works.
- **General → Features**: Issues on, so the issue templates (bug report, wrong tab or missed OTP,
  feature request) appear.

### 2. Create the signing key

Android installs an update only if it is signed with the **same key** as the installed app.
**If the key is lost, nobody can update. They would have to uninstall, losing their Textidy data.**
Create the key once, keep two backups somewhere safe (for example a password manager and an offline
drive), and never commit it.

```bash
keytool -genkeypair -v \
  -keystore textidy-release.jks \
  -alias textidy \
  -keyalg RSA -keysize 4096 -validity 10000
```

Use a strong password. `keytool` asks for a name and organisation; these go into the certificate,
which anyone can read from the APK.

### 3. Add the secrets

In the repository: **Settings → Secrets and variables → Actions → New repository secret**.

| Secret | Value |
|---|---|
| `TEXTIDY_KEYSTORE_BASE64` | The keystore as one line of base64: `base64 -w0 textidy-release.jks` (macOS: `base64 -i textidy-release.jks`) |
| `TEXTIDY_KEYSTORE_PASSWORD` | The keystore password |
| `TEXTIDY_KEY_ALIAS` | `textidy`, or the alias you chose |
| `TEXTIDY_KEY_PASSWORD` | The key password (the same as the keystore password unless you set a different one) |

Or with the GitHub CLI:

```bash
base64 -w0 textidy-release.jks | gh secret set TEXTIDY_KEYSTORE_BASE64
gh secret set TEXTIDY_KEYSTORE_PASSWORD
gh secret set TEXTIDY_KEY_ALIAS --body textidy
gh secret set TEXTIDY_KEY_PASSWORD
```

### 4. Pin the certificate (recommended)

Get the key's SHA-256 fingerprint:

```bash
keytool -list -v -keystore textidy-release.jks -alias textidy | grep SHA256
```

Add it as a repository **variable** (not a secret) named `TEXTIDY_CERT_SHA256`, under
**Settings → Secrets and variables → Actions → Variables**, or with
`gh variable set TEXTIDY_CERT_SHA256 --body "AB:CD:…"`. The release workflow then refuses to
publish an APK signed with any other key. Colons, spaces and letter case don't matter.

## Publishing a version

1. Add a section for the version to [CHANGELOG.md](../CHANGELOG.md):

   ```markdown
   ## [0.2.0] - 2027-01-10

   ### Added
   - …
   ```

2. Commit it, then tag and push:

   ```bash
   git tag v0.2.0
   git push origin main v0.2.0
   ```

3. Watch it under **Actions → Release**, or with `gh run watch`. When it's done, the release is on
   the **Releases** page.

The workflow:

1. Reads the version from the tag. `v1.2.3` becomes versionName `1.2.3` and versionCode `10203`.
2. Runs the unit tests and builds the release APK with R8, signed with your key.
3. Checks the signature with `apksigner`, and compares the certificate with `TEXTIDY_CERT_SHA256` if
   you set it.
4. Publishes a GitHub Release named **Textidy 1.2.3** with:
   - `textidy-1.2.3.apk` and `textidy-1.2.3.apk.sha256`,
   - notes made of the CHANGELOG section, install steps, the APK checksum and certificate fingerprint,
     followed by GitHub's list of merged pull requests.
5. Keeps R8's `mapping.txt` as a workflow artifact for 90 days, to decode crash stack traces.

### Version rules

- Tags look like `v1.2.3`. Minor and patch go up to 99.
- A tag with a suffix, such as `v0.3.0-beta.1`, is published as a **pre-release**. It has the same
  versionCode as `v0.3.0`. Android accepts an equal versionCode, so later betas and the final `v0.3.0`
  install over it normally.
- Version numbers must always go up. Android refuses to install a lower versionCode over a higher one.

### If something goes wrong

- **"Secret TEXTIDY_KEYSTORE_BASE64 is not set"**: add the secrets (step 3).
- **Signing or password errors**: re-check the alias and passwords. Re-create the base64 secret
  with `-w0` so it's one line.
- **"Signed with certificate … but TEXTIDY_CERT_SHA256 is …"**: the secrets hold a different key
  from the one you pinned. Don't publish with a new key unless you mean to; existing users couldn't update.
- **Tests or the build failed**: fix it on `main`, then move the tag:

  ```bash
  git tag -d v0.2.0 && git push origin :refs/tags/v0.2.0
  git tag v0.2.0 && git push origin v0.2.0
  ```

- **Re-running** a release job that already published replaces the APK and checksum on the existing
  release instead of failing.

## Building a signed release locally

```bash
export TEXTIDY_KEYSTORE=/path/to/textidy-release.jks
export TEXTIDY_KEYSTORE_PASSWORD=…
export TEXTIDY_KEY_ALIAS=textidy
export TEXTIDY_KEY_PASSWORD=…
export TEXTIDY_VERSION_NAME=0.2.0 TEXTIDY_VERSION_CODE=200
export TEXTIDY_SOURCE_URL=https://github.com/<you>/textidy   # optional: link in Settings > About
./gradlew assembleRelease
# app/build/outputs/apk/release/app-release.apk
```

Without `TEXTIDY_KEYSTORE`, `assembleRelease` makes an unsigned APK (`app-release-unsigned.apk`),
which Android won't install.

## Before tagging a release

- [ ] `./gradlew testDebugUnitTest lintDebug assembleDebug` passes (CI shows this for `main`).
- [ ] Installed the debug build on a real phone. Checked receiving, sending, OTP copy from the
      notification, and switching the default SMS app away and back.
- [ ] CHANGELOG.md has a section for the version.
- [ ] If the Room schema changed: version bumped, migration added, schema JSON committed.
- [ ] If permissions changed: [PRIVACY.md](PRIVACY.md) updated. `INTERNET` is only for the optional
      update check; nothing else may use it.

## Play Store (later)

The Play Store needs an Android App Bundle: `./gradlew bundleRelease`. Apps that ask for SMS
permissions must also pass Google's review for the SMS permission group (as a default SMS
handler) and need a privacy policy URL. [PRIVACY.md](PRIVACY.md) can serve as that policy.
With Play App Signing, upload *this* key as the app signing key. Otherwise Play and GitHub builds are
signed differently and can't update each other.
