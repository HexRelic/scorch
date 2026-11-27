# Security

How to report a vulnerability in Scorch, and what Scorch does to keep your files and your privacy safe.
Scorch has permission to read, overwrite and delete every file in shared storage, so a bug in it can destroy data you meant to keep.

- 📮 [Reporting a vulnerability](#reporting-a-vulnerability)
- ✅ [Supported versions](#supported-versions)
- 🛡️ [Security model](#security-model)
- ⚠️ [Known limits](#known-limits)
- 🎯 [What counts as a vulnerability](#what-counts-as-a-vulnerability)

## Reporting a vulnerability

Please don't open a public issue for a security problem. Use GitHub's private reporting instead: open the repository's **Security** tab and click **Report a vulnerability**. Only the maintainer can see what you send there. If you can't use GitHub, email [roundish-old-comic@duck.com](mailto:roundish-old-comic@duck.com).

It helps a lot if you include:

- the Scorch version, your phone model and Android version,
- what an attacker needs to start with (a crafted file on the phone, physical access to an unlocked phone, another installed app),
- steps to reproduce it, or a short description of what goes wrong.

I'll do my best to answer within two weeks. Once a fix is released, the advisory is published with credit to you, unless you'd rather stay anonymous.

## Supported versions

Only the latest release gets security fixes.

## Security model

| Area | What Scorch does |
|---|---|
| Network | None. No `INTERNET` permission; the manifest strips it, network state, location and `AD_ID` even if a library declares them. |
| Telemetry | None. No analytics, no crash reporter, no Play Services. |
| Storage access | All files access, needed to overwrite files in place. Used only on paths you select, and only after confirmation. |
| Untrusted input | Image files are parsed as streams with every length checked against the file size; pixels are never decoded for cleaning. |
| Symlinks | Never followed when expanding a selection or pruning folders, unless you turn on **Follow symlinks**. Free space cleanup never follows them at all. |
| Other files | Only the selection is written. Free space filler stays in one scratch folder, removed after the job or at the next start if the job was cut off. A cleaned copy is always a new file, never an existing one, and copy mode leaves the original unchanged, date included. |
| Authorisation | Biometric or screen lock at launch and before each job, plus a typed `SHRED` confirmation. Steps aside on devices with nothing to authenticate with. |
| Data kept | Settings, and a crash report only after a crash, in private app storage. Backup and device transfer are disabled. |
| Screen | `FLAG_SECURE` by default: no screenshots, no recents preview, hidden from screen recording. |
| Exposed components | Only the launcher activity. The service is not exported; its notification intents are immutable. |

## Known limits

- Overwriting on flash storage can't guarantee the physical cells are rewritten. See [the user guide](docs/USER-GUIDE.md#what-overwriting-can-and-cant-do).
- Scorch doesn't protect 100% against advanced forensic techniques: someone with lab equipment and the phone's memory chips may recover data that overwriting didn't reach.
- The lock is an access check, not encryption. Someone who can unlock your phone can use Scorch.
- A crash report, if one exists, is shown before the lock on the next launch, and may contain a file name.
- Release APKs are signed by the maintainer. A build from anyone else is a different app, even if it looks the same; see [TRADEMARKS.md](TRADEMARKS.md#forks). Builds are reproducible, so you can check that a release was built from this source: see [docs/REPRODUCIBLE.md](docs/REPRODUCIBLE.md).

## What counts as a vulnerability

Yes, please report:

- a file Scorch could overwrite or delete that you didn't select, or that a symlink, crafted name or race could redirect it to,
- a crafted image that crashes Scorch, makes it hang, or makes it write somewhere it shouldn't,
- metadata that survives cleaning while Scorch reports it removed,
- a way past the lock or the confirmation,
- anything that sends data off the phone.

Probably not a Scorch problem:

- data recoverable from flash cells the controller retired (a limit of the hardware, documented above),
- things that need root, adb or an unlocked bootloader to begin with,
- risks you turned on yourself, such as **Follow symlinks** or turning off the lock.
