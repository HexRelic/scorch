<p align="center"><img src="docs/assets/banner.png" alt="Scorch" width="640"></p>

# Scorch

An offline file shredder for Android: it overwrites files before deleting them, wipes free space and strips photo metadata.
No network permission, no trackers, no Play Services. Install it from GitHub, Obtainium or the HexRelic F-Droid repository, point it at your files, and read the limits below before you trust it.

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0--or--later-blue" alt="License: GPL-3.0-or-later"></a>
  <img src="https://img.shields.io/badge/Android-8%2B-3DDC84" alt="Android 8+">
  <a href="docs/REPRODUCIBLE.md"><img src="https://img.shields.io/badge/build-reproducible-brightgreen" alt="Reproducible build"></a>
</p>

<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/HexRelic/scorch">
    <img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="54">
  </a>
</p>

- 📸 [Screenshots](#screenshots)
- 🔥 [What it does](#what-it-does)
- ⚠️ [What overwriting can't do](#what-overwriting-cant-do)
- 📦 [Install](#install)
- 🛠️ [Build it yourself](#build-it-yourself)
- 🚀 [First run](#first-run)
- 📚 [Documentation](#documentation)
- 🔐 [Security and privacy](#security-and-privacy)
- 🤝 [Contributing](#contributing)
- 🤖 [AI disclosure](#ai-disclosure)
- ⚖️ [License and legal](#license-and-legal)

## Screenshots

<p align="center">
  <img src="docs/assets/screenshots/browser.png" alt="File browser" width="200">
  <img src="docs/assets/screenshots/preview.png" alt="Previewing a PDF before shredding it" width="200">
  <img src="docs/assets/screenshots/confirm.png" alt="Confirming a shred" width="200">
  <img src="docs/assets/screenshots/progress.png" alt="A job in progress" width="200">
  <img src="docs/assets/screenshots/settings.png" alt="Settings" width="200">
</p>

## What it does

- **Shreds files and folders.** Each file is overwritten in place, pass by pass, with an fsync after every pass and an optional SHA-256 read-back check. Then it is renamed a few times, truncated, given a 1980 timestamp and unlinked.
- **Five overwrite schedules**, labelled honestly: one zero pass, one random pass, random-random-zero (what many apps call "DoD 3-pass"), the actual DoD 5220.22-M sequence, and Schneier's seven passes.
- **Wipes free space.** It fills the volume with random data so the contents of files other apps deleted get overwritten, then releases the space.
- **Strips metadata from JPEG and PNG** without re-encoding: EXIF (GPS included), XMP, IPTC, comments, PNG text chunks, and the extra pictures or video phones hide after the end of a JPEG. The orientation and colours stay as they were. It writes a clean copy by default, leaving the original exactly as it is, or rewrites the file in place.
- **Shreds from any file manager.** Pick "Shred with Scorch" in another app's *Open with* or *Share* menu. Scorch finds the real file behind the link, checks it byte for byte, and shows its usual confirm screen.
- **Shows what you're about to destroy.** Every file type has its own icon, and tapping an icon opens a preview (pictures, video frames, PDF first pages, text) with the exact name and folder. Hidden characters in a name, the kind used to disguise `.exe` as `.pdf`, are spelled out.
- **Checks storage wear, where the phone allows it.** On phones that let apps read the eMMC or UFS wear values, Scorch shows how much of the chip's rated life is used and warns when it's worn.
- **Locks itself.** Biometric or screen-lock check at launch and again before every job, a typed `SHRED` confirmation, and screenshots blocked by default.

## What overwriting can't do

Phones store data on flash. The flash controller writes new data to fresh cells and leaves the old ones to be cleaned up later, so no app (this one included) can guarantee the old bytes are physically gone. Scorch also can't touch the filesystem journal or anything outside a file's own length. What it does do: the old contents are no longer reachable through the filesystem, so ordinary recovery apps shouldn't find them. Extra passes are unlikely to add anything over a single random pass, and each one adds wear to the flash.

**Scorch doesn't protect 100% against advanced forensic techniques.** Someone with lab equipment and access to your phone's memory chips may still recover data that overwriting didn't reach.

If something must never be recovered, keep it encrypted from the start. Android encrypts user storage already; a factory reset throws that key away, and that is the strongest wipe a phone offers. The [user guide](docs/USER-GUIDE.md#what-overwriting-can-and-cant-do) explains this in full, and so does the app's About screen.

## Install

You need Android 8.0 (API 26) or newer. All three ways below install the same APK, signed with the same key, so you can switch between them without reinstalling.

- **Obtainium:** tap the badge at the top of this page on your phone, or add `https://github.com/HexRelic/scorch` in [Obtainium](https://github.com/ImranR98/Obtainium). It installs from the releases page and keeps Scorch updated.
- **F-Droid, Droid-ify or Neo Store:** add the HexRelic repository at `https://hexrelic.github.io/fdroid/repo`. The client checks the repository key against this fingerprint:

  ```
  BB1709DC3912D984DF24876838BCF2A168500F2072516125BA6C3BF942E1731E
  ```

  Or scan this QR code with the client, or open [this link](https://fdroid.link/#https://hexrelic.github.io/fdroid/repo?fingerprint=BB1709DC3912D984DF24876838BCF2A168500F2072516125BA6C3BF942E1731E) on your phone; both add the address and the fingerprint in one step.

  <a href="https://hexrelic.github.io/fdroid/repo/index.png"><img src="https://hexrelic.github.io/fdroid/repo/index.png" width="200" alt="QR code to add the HexRelic F-Droid repository"></a>
- **Manually:** download `scorch-<version>.apk` from the [releases page](https://github.com/HexRelic/scorch/releases), check it against `SHA256SUMS`, open it on your phone and allow installing from that source when Android asks.

Every release is signed with the same certificate. To check a download on a computer, run `apksigner verify --print-certs scorch-<version>.apk` and compare the SHA-256 digest with this one:

```
607117b135d6e41f27c0f93a6497be6885a1074798d9ec2d5d5fad1872437f28
```

Scorch isn't on Google Play. The three ways above are the official ones.

## Build it yourself

You need JDK 17 and the Android SDK with platform 36 and build-tools 36.0.0 (`ANDROID_HOME` set, or `sdk.dir` in a `local.properties` file).

```bash
git clone https://github.com/HexRelic/scorch.git
```

```bash
cd scorch && ./gradlew testDebugUnitTest assembleDebug
```

The debug APK is in `app/build/outputs/apk/debug/` and installs as `io.github.hexrelic.scorch.debug`, next to the released app. [CONTRIBUTING.md](CONTRIBUTING.md#building) has the details.

Release builds are reproducible: building a release tag gives exactly the same unsigned APK as the published one, so you can check that the app you install comes from this source. [docs/REPRODUCIBLE.md](docs/REPRODUCIBLE.md) shows how.

## First run

1. Grant **All files access** when Scorch asks. Without it there is nothing to show.
2. Tap a file to select it, or long-press to select several (folders too). Tap a folder to open it.
3. Tap **Shred**, check the list and the schedule, type `SHRED`, confirm, and authenticate.

Try it on a copy first, or turn on **Dry run** in Settings to see what a job would do without writing anything.

## Documentation

- [User guide](docs/USER-GUIDE.md): every feature and setting, troubleshooting, and the limits in detail.
- [Architecture](ARCHITECTURE.md): how the code is organised and why some of it looks the way it does.
- [Reproducible builds](docs/REPRODUCIBLE.md): rebuilding a release and comparing it with the published APK.
- [Changelog](CHANGELOG.md): what changed in each release.

## Security and privacy

Scorch has no network permission at all, and the [privacy policy](docs/legal/PRIVACY.md) explains what that means for your data. The manifest removes `INTERNET` and the location and advertising-ID permissions even if a library asks for them. It keeps its settings in app storage, plus a crash report only if it crashed, and nothing about what you destroyed. To report a vulnerability, please use private reporting as described in [SECURITY.md](SECURITY.md).

## Contributing

Bug reports and fixes are welcome. [CONTRIBUTING.md](CONTRIBUTING.md) covers building, the tests and how to send a change.

## AI disclosure

I designed and developed Scorch myself. To get there faster, I worked with frontier large language models (LLMs) as assistants. I tested the app myself, on emulators and on real devices.

## License and legal

Scorch is free software under the [GNU General Public License v3.0 or later](LICENSE). See [NOTICE](NOTICE), and [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) for the libraries it includes. The name and logo are covered by [TRADEMARKS.md](TRADEMARKS.md).

The code and the app are provided **as is, without warranty of any kind**, to the extent permitted by law (GPL sections 15 and 16). Scorch destroys data on purpose, so check what you select. Rights you have under mandatory consumer law are not affected; the [terms of use](docs/legal/TERMS.md#warranty-and-liability) explain the details.

- [Privacy policy](docs/legal/PRIVACY.md) ([italiano](docs/legal/PRIVACY.it.md)): the app collects nothing; GDPR information and your rights.
- [Terms of use](docs/legal/TERMS.md) ([italiano](docs/legal/TERMS.it.md)): your responsibilities, warranty and liability.
- [Legal notice](docs/legal/LEGAL-NOTICE.md) ([italiano](docs/legal/LEGAL-NOTICE.it.md)): owner, copyright and contact.

The same documents, the license and the open source credits are in the app under **Settings, Legal**.

Scorch is made by HexRelic. Contact: [roundish-old-comic@duck.com](mailto:roundish-old-comic@duck.com), or a private report for security problems ([SECURITY.md](SECURITY.md)).

Built with Kotlin, Jetpack Compose and AndroidX. The Catppuccin and Nord themes use the colours of those projects' palettes.
