# Scorch architecture

How the code is organised, the rules it follows, and why some of it looks the way it does.
Read this before changing anything in `core/` or `service/`; the rest is ordinary Compose.

- 📐 [Design rules](#design-rules)
- 🗺️ [Overview](#overview)
- 🗂️ [Code layout](#code-layout)
- 🔁 [A job from tap to finish](#a-job-from-tap-to-finish)
- 🔥 [Shredder](#shredder)
- 🧹 [FreeSpaceWiper](#freespacewiper)
- 🖼️ [MetadataCleaner](#metadatacleaner)
- 🔐 [The lock](#the-lock)
- 🧩 [Problems we hit and how they were solved](#problems-we-hit-and-how-they-were-solved)

## Design rules

1. **Nothing leaves the phone.** No network permission, and the manifest removes `INTERNET`, network state, location and `AD_ID` with `tools:node="remove"`, so no dependency can bring them back. No analytics, no crash reporter, no image loading library.
2. **Destruction never runs in the activity.** A file that was half overwritten and never unlinked is the worst outcome, so jobs run in a foreground service with a wake lock and survive the UI going away.
3. **Write exactly the file's length, in place.** Never extend a file into new allocation, never write through a copy-on-write handle (SAF, MediaStore). Real paths and `RandomAccessFile` only.
4. **Say what isn't possible.** The UI, the docs and the code comments say plainly what overwriting on flash can't do. Labels match what the code does (the DoD schedule is the real DoD sequence).
5. **Never lose a file the user meant to keep.** Metadata cleaning defaults to writing a copy and never opening the original. The in-place mode never renames or unlinks the original.
6. **Fail closed on data, open on access.** A failed verification stops before the unlink. A device with nothing to authenticate with doesn't lock the user out (see [The lock](#the-lock)).

## Overview

```mermaid
flowchart TB
    subgraph UI["Compose UI (MainActivity)"]
        LOCK["Launch lock<br/>GatePolicy + BiometricGate"]
        NAV["ScorchNavHost"]
        BR["BrowserScreen"]
        CF["ConfirmScreen"]
        FS["FreeSpaceScreen"]
        MD["MetadataScreen"]
        PR["ProgressScreen"]
        ST["SettingsScreen"]
        LOCK --> NAV
        NAV --> BR
        NAV --> CF
        NAV --> FS
        NAV --> MD
        NAV --> PR
        NAV --> ST
    end

    subgraph DATA["Data"]
        SR["SettingsRepository<br/>DataStore"]
        FR["FileRepository<br/>java.io.File"]
        IR["IncomingResolver<br/>link to verified path"]
    end

    EXT(["Other apps<br/>Open with, Share"])

    subgraph SVC["Execution"]
        SS["ShredService<br/>foreground, wake lock"]
        JE["JobEngine<br/>one job at a time"]
    end

    subgraph CORE["Core (plain Kotlin, unit tested)"]
        SH["Shredder"]
        HE["StorageHealth<br/>eMMC / UFS wear"]
        FW["FreeSpaceWiper"]
        MC["MetadataCleaner"]
        PS["PatternSource<br/>AES-CTR, SecureRandom, constant"]
    end

    BR --> FR
    BR -->|"preview popup"| PV["Previews<br/>memory only"]
    BR --> HE
    EXT -->|"content link"| LOCK
    NAV --> IR
    IR -->|"paths"| CF
    SR -->|"AppSettings"| NAV
    CF -->|"JobRequest after re-auth"| SS
    FS -->|"JobRequest after re-auth"| SS
    MD -->|"JobRequest after re-auth"| SS
    SS --> JE
    JE --> SH
    JE --> FW
    JE --> MC
    SH --> PS
    FW --> PS
    MC -->|"staging copy"| SH
    JE -.->|"JobState flow"| PR
    SS -.->|"MediaStore refresh"| MI["MediaIndex"]
```

## Code layout

All source is under `app/src/main/java/io/github/hexrelic/scorch/`.

| Path | What lives there |
|---|---|
| `MainActivity.kt` | Launch lock, `FLAG_SECURE`, crash report screen, theme host. |
| `ScorchApp.kt` | Installs the crash logger, creates the notification channel. |
| `core/ShredMethod.kt` | Pass schedules and random source kinds. |
| `core/PatternSource.kt` | AES-256-CTR keystream, `SecureRandom`, constant fill. |
| `core/ShredOptions.kt` | Snapshot of the settings a job runs with. |
| `core/Shredder.kt` | Overwrite, verify, rename, truncate, unlink, prune empty folders. |
| `core/FreeSpaceWiper.kt` | Fill free space, optional inode saturation, cleanup. |
| `core/MetadataCleaner.kt` | JPEG segment and PNG chunk filters, copy and in-place modes. |
| `core/JobEngine.kt`, `Progress.kt`, `JobRequest.kt` | The single worker, its state and progress smoothing. |
| `service/ShredService.kt` | Foreground service, notification, wake lock, MediaStore refresh. |
| `core/StorageHealth.kt` | eMMC and UFS wear values: parsing, verdict, a sysfs reader with injectable file access. |
| `security/BiometricGate.kt`, `GatePolicy.kt` | androidx.biometric wrapper and the prompt-or-pass rule. |
| `data/IncomingResolver.kt` | "Open with" and "Share": turns another app's content link into a verified real path. |
| `data/` | Settings model and DataStore repository, volume and directory listing. |
| `ui/` | Theme and palettes, hand-drawn icons, shared components, screens, navigation. |
| `util/` | Formatting, memory-only thumbnails and previews, file kinds, link path matching (`IncomingPaths`), text sniffing, a small Markdown parser for the legal screens (`MarkdownLite`), crash logger, MediaStore refresh. |
| `ui/screens/LegalScreen.kt` | Settings, Legal: renders the documents bundled from `docs/legal/`, `LICENSE`, `THIRD_PARTY_LICENSES.md` and `TRADEMARKS.md`. The `legalAssets` Gradle task copies them into the APK's assets at build time, so the app always shows the same text as the repository. |

Unit tests for `core/`, `security/` and the Android-free parts of `util/` are in `app/src/test/`.

## A job from tap to finish

1. A screen builds a `JobRequest` (`Shred`, `FreeSpace` or `Metadata`) with an `ShredOptions` snapshot of the current settings, so changing a setting mid-job changes nothing.
2. If **Re-authenticate before each job** is on, `MainActivity` runs the gate first.
3. `ShredService.start` hands the request to `JobEngine.pending` and starts the foreground service, which takes a partial wake lock (capped at six hours) and runs `JobEngine.run` on `Dispatchers.IO`.
4. The engine reports progress through a `ProgressSink`. It publishes at most every 120 ms, and smooths throughput with an exponential moving average (alpha 0.25 over 400 ms samples) so the estimate doesn't jump when the flash controller pauses for garbage collection. Total work is `bytes × passes × 2` when verifying, so the bar doesn't go backwards when reading starts.
5. When the job ends, the service asks MediaStore to rescan the touched paths, so galleries drop shredded files and pick up cleaned ones, then stops itself.

Cancellation is a flag checked before every block. It is not a transaction: see the user guide.

## Shredder

Per pass: open with `"rwd"` (or `"rw"` when fsync per pass is off), seek to 0, write exactly `File.length()` bytes from a pattern source, `fsync`. With verification, a SHA-256 of what was written is compared with a SHA-256 of a fresh read. A digest rather than a re-generated pattern means random passes can be verified too.

After the passes: rename to random names of similar length (up to 16 rounds, 3 by default), truncate to 0, set mtime to 1980-01-01, delete. Directory expansion and empty-folder pruning both refuse to go through symlinks unless the user enables **Follow symlinks**, and canonical paths deduplicate a folder selected twice.

## FreeSpaceWiper

Creates `.scorch-freespace/` at the volume root and fills it with `fill-NNNNN.bin` files of the chosen size until free space minus headroom is under 64 KiB. Running out of space ends a file normally; that is the expected stop. Optional inode saturation then creates empty files in buckets of 2,000.

Cleanup renames every entry inside the folder to a random name, deletes the tree, and fails the job loudly if the folder is still there. The walk never enters a link, and a scratch path that is a link or a file is refused. A run cut off by power loss or a force stop can't clean up, so `ScorchApp` calls `removeLeftover` for every volume at start (wiping and leftover removal share a lock). Free space is read through an injectable function so tests can fake a volume.

## MetadataCleaner

A streaming filter, never a decoder: pixels are not touched.

- **JPEG:** walks the marker segments. APP1 to APP15 and COM are dropped (APP2 `ICC_PROFILE` only when stripping profiles), except APP14 `Adobe`, which holds the colour transform decoders need. The first EXIF block's Orientation tag is written back as a 32-byte EXIF block of its own. After an SOS header, the entropy-coded data is copied until the next real marker (`FF 00` stuffing and `RSTn` are part of the scan), and parsing continues, so segments between progressive scans get filtered too. At EOI, anything that follows is dropped when EXIF stripping is on.
- **PNG:** walks the chunks. Each length is checked against the remaining file size before anything is read, and chunk data is streamed through a 64 KiB buffer.

`inspect` runs the same filter with no output to build the preview list, so the preview and the result can't disagree. `clean` adds the two output modes and a step-by-step trace for the result screen. The output file is created with `createNewFile`, so it can never be an existing file. Copy mode changes nothing about the original, its date included.

## Files from other apps

`MainActivity` accepts `VIEW` (content links of real file types only, so folders don't offer Scorch), `SEND` and `SEND_MULTIPLE`. It only queues the links in `IncomingFiles`; the navigation host picks them up after the launch lock, so an incoming link can't skip it.

`IncomingResolver` treats every link as untrusted. It collects candidate paths from the DocumentsContract document id, the `_data` column, the link's own path (many file managers embed `/storage/...` in it) and, last, MediaStore rows with the same name and size. `IncomingPaths.inVolumes` canonicalises each one and keeps only regular files inside a storage volume. `IncomingPaths.sameContent` then compares the size and 64 KiB samples at the start, middle and end with what the link serves. A pipe that can't seek is checked by its start and reported size. The first candidate that matches wins; otherwise nothing is selected.

The byte check is what makes this safe. A sending app has to be able to read the file to serve its bytes, so it can't use Scorch's all files access to aim at a file it can't reach, and a copy is never mistaken for the original. `file://` links are refused outright.

## Previews and storage wear

`Previews` loads one file for the preview popup: pictures through `BitmapFactory`, a video frame and audio art through `MediaMetadataRetriever` (which decodes in the system media process), a PDF's first page through the platform `PdfRenderer`, and text as at most 16 KiB of raw bytes. `TextSniffer` decides whether bytes are text and removes direction overrides before display; `visibleName` spells out hidden characters in file names everywhere a name is shown for a decision. Nothing is cached on disk.

`StorageHealth.Reader` looks for `life_time` and `pre_eol_info` under `/sys/class/mmc_host` (skipping SD cards) and for `health_descriptor` folders of UFS controllers. Reads that are missing or denied return null and the card says so. There is no root path and no hidden API call.

## The lock

`BiometricGate` wraps `androidx.biometric` (`BIOMETRIC_STRONG`, plus `DEVICE_CREDENTIAL` with fallback on). It uses no `CryptoObject`: Scorch has no secret for a key to protect, and binding one would look like an encryption boundary without being one.

`GatePolicy.decide` turns the device's status into prompt or pass. Available or unknown status (androidx says to try anyway) prompts. No hardware, nothing enrolled, or temporarily unavailable passes. Both the launch lock and the per-job check use the same rule.

## Problems we hit and how they were solved

**The free space wipe left the disk full.** The first version renamed every scratch entry to a row of `z`s to scrub names, and that included the scratch folder itself. The delete then ran on the old folder name, found nothing, and gigabytes of fill files stayed behind in a folder called `zzzzzzzzzzzzzzz`. The rename now skips the folder, uses random names, and the job checks that the folder is gone.

**Users could be locked out at first launch.** The launch lock only offered an unlock button when a biometric or credential was available. On a phone without a screen lock it showed a message with no button, and Settings (where the lock could be turned off) was behind it. That is why `GatePolicy` exists.

**A crafted PNG could crash the app.** Chunk lengths were trusted and allocated up front; a 2 GiB length meant an `OutOfMemoryError`, which `catch (e: Exception)` doesn't catch. Lengths are now checked and chunks streamed.

**Metadata hid after the image.** Copying everything after the first SOS verbatim kept the secondary JPEGs and motion photo videos phones append after EOI, complete with their own GPS tags. The scan is now parsed properly.

**Renaming lost files.** An early version of in-place metadata cleaning swapped the cleaned copy into place by renaming, and lost files doing it. In-place mode now rewrites the original's bytes through `RandomAccessFile` and never renames or unlinks it.

**Cleaning could change how a photo looks.** Dropping every APPn segment also dropped EXIF Orientation, so portrait phone photos came out sideways, and Adobe APP14, so CMYK and RGB-encoded JPEGs decoded in the wrong colours. Both are now kept; neither holds personal data.

**A link in the scratch folder reached outside it.** Kotlin's `walkBottomUp` and `deleteRecursively` follow links to folders, so a link inside `.scorch-freespace` would have had the files behind it renamed and deleted. The wiper now walks the tree itself and never enters a link.

**fsync throws on some storage.** FUSE-backed shared storage can reject `fsync` on regular files. The error is ignored there because `"rwd"` already forced the content writes.

**Galleries showed broken thumbnails.** Writing through `java.io` bypasses MediaStore, so galleries kept rows for shredded files. The service rescans the touched paths after every job.
