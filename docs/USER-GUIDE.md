# Scorch user guide

Everything Scorch does, every setting, and what to do when something goes wrong.
Read the README first for installing; come here when you want the details or something surprised you.

- 💾 [Storage access](#storage-access)
- 🗂️ [The file browser](#the-file-browser)
- 📤 [Shredding from another app](#shredding-from-another-app)
- 🩺 [Storage wear](#storage-wear)
- 🔥 [Shredding files](#shredding-files)
- 🧹 [Wiping free space](#wiping-free-space)
- 🖼️ [Cleaning photo metadata](#cleaning-photo-metadata)
- 🔐 [The lock](#the-lock)
- ⚙️ [Settings reference](#settings-reference)
- 📁 [What Scorch keeps on the phone](#what-scorch-keeps-on-the-phone)
- ⚖️ [Legal documents](#legal-documents)
- ⚠️ [What overwriting can and can't do](#what-overwriting-can-and-cant-do)
- 🛠️ [Troubleshooting](#troubleshooting)
- 📏 [Known limits](#known-limits)

## Storage access

Scorch asks for **All files access** (`MANAGE_EXTERNAL_STORAGE`) on first launch, and it can't do anything without it.

The reason is technical, not greed. Android's other ways in, the Storage Access Framework and MediaStore, often hand an app a handle that writes a *new copy* of the file and leaves the old one where it was. A shredder that writes through them would overwrite nothing. To overwrite a file's own bytes, Scorch needs its real path and has to open it directly.

Install Scorch from the releases page, Obtainium or the HexRelic F-Droid repository; the [README](../README.md#install) explains each.

## The file browser

- Tap a folder to open it. Tap a file to select it.
- Tap a file's **icon** to preview it: the picture, a video frame, cover art, the first page of a PDF or the first 16 KiB of a text file, with the full name, folder, size and date, and a **Shred** button. Previews use Android's own decoders and stay in memory.
- Each file type has its own icon and colour, with the extension written on it. The icon comes from the extension only, so a renamed file shows the icon of its new name.
- Names with hidden characters are shown with those characters spelled out, for example `invoice<U+202E>fdp.exe`. That one would otherwise display as "invoiceexe.pdf": a direction override flips the end of the name to make an executable look like a PDF.
- Long-press to select or unselect anything, folders included. While something is selected, a tap toggles more items.
- The top bar has **Select all**, **Sort** (cycles name, size, modified, type), **Refresh** and **Settings**.
- With a selection, the bottom bar offers **Shred** and **Metadata**.
- Hidden files (names starting with a dot) are hidden unless you turn on **Show hidden entries**.
- Image previews are decoded in memory only and never written to disk. Turn them off with **Show image previews** if you'd rather not see the pictures you are about to destroy.

## Shredding from another app

Browsing to a file in Scorch can be slow, and a file with a strange name can be hard to pick out. Instead, open it from any file manager or gallery:

- **Open with:** tap the file in your file manager and choose **Shred with Scorch** (or Scorch) when Android asks which app to use.
- **Share:** select one or more files, tap **Share**, then **Shred with Scorch**.

Nothing is destroyed at that point. Scorch asks for your fingerprint or screen lock if the launch lock is on, then shows the normal confirm screen with each file's name and folder.

The other app sends a link, not the file's location, so Scorch has to work out which file is meant. It accepts its guess only if that file has the same size and the same bytes (at the start, middle and end) as what the link delivers. That has two consequences:

- If the other app sent a **copy** (some apps do, for example when a file comes from an email or the cloud), Scorch says it can't find the file and shreds nothing. Shredding a copy would leave the original behind.
- An app can only point Scorch at files it can read itself. It can't use Scorch's all files access to reach anything more.

Old style `file://` links are refused, and folders can't be opened this way: browse to them in Scorch.

Choosing **Always** in Android's app picker makes Scorch the default for that file type, so tapping such a file opens the confirm screen. You still have to confirm, but if that's not what you want, tap **Just once**, or clear the default in Android Settings, Apps, Scorch, Open by default.

## Storage wear

The home screen has a **Storage wear** card. Phone storage chips (eMMC and UFS) report how much of their rated write life is used, in 10% steps, and how much of their spare block pool is gone. Scorch reads those values where the phone lets an app see them:

- **Healthy:** nothing to do.
- **Worn:** 70% or more of the rated life used, or 80% of the spare blocks. A worn chip has retired more blocks, and retired blocks keep their last contents out of reach of any app, so overwriting is less dependable. Keep the phone's encryption on and back up what matters.
- **Near the end of its life:** 90% or more, or 90% of the spare blocks. The chip may fail; back up now, and for sensitive data rely on encryption and a factory reset.

Most phones don't let ordinary apps read these values, and Android has no public interface for them (Android 15 added one for system apps only). Then the card says the wear level isn't readable. Scorch never uses root to get around that. Pixel phones on Android 15 and later show it in their built-in device diagnostics instead.

## Shredding files

### The schedules

| Schedule | Passes | Notes |
|---|---|---|
| Single pass, zero fill | `0x00` | Fastest. The file ends up visibly all zeros. |
| Single pass, cryptographic random | random | The sensible choice on flash storage. |
| 3 pass: random, random, zero | random, random, `0x00` | The default. What many apps call "DoD 3-pass". |
| 3 pass: DoD 5220.22-M (E) | `0x00`, `0xFF`, random | The actual sequence from the US NISPOM manual. |
| 7 pass: Schneier | `0xFF`, `0x00`, 5 × random | Slow; there for when a procedure names it. |

The first three show on the confirm screen; tap **Show advanced schedules** for the other two. On a phone, the extra passes are unlikely to make anything harder to recover than one random pass does (see [below](#what-overwriting-can-and-cant-do)), and every pass writes the whole file again, which adds wear to the storage. They exist because some procedures ask for a named method.

Random data comes from AES-256 in counter mode, keyed once per pass from the system's secure random generator. That is as unpredictable as reading the generator directly and much faster. **Random source** in Settings switches to the generator directly if you prefer.

### What happens to each file

1. Each pass opens the file, writes exactly its current length from the start, and calls fsync, so the passes really reach storage one by one instead of being merged in memory.
2. With **Verify every pass** on, the file is read back and its SHA-256 compared with what was written. A mismatch stops that file with an error.
3. The file is renamed to random names (3 times by default), truncated to zero, its timestamp set to 1 January 1980, and deleted.
4. Folders left empty afterwards are removed. Symlinks are never followed unless you turn on **Follow symlinks**.

Before anything starts you see the list, the total size, the schedule and a time estimate. With **Require typed confirmation** on, the button only arms after you type `SHRED`. Then the lock asks you to authenticate again.

### While it runs

The job runs in a foreground service with a notification, so it continues if you leave the app. The progress screen shows the current file and pass, the throughput and an estimate of the time left.

**Stop after current block** (or **Cancel** in the notification) stops before the next block. Files already finished are gone; the file that was in progress is left partly overwritten and **not deleted**, under its own name. Run the shred again on it if you want it gone.

## Wiping free space

<p align="center"><img src="assets/screenshots/home.png" alt="Start screen with the storage volume and Wipe free space" width="240"></p>

When another app deletes a file, its bytes stay on storage until something reuses the space. **Wipe free space** (on the start screen) fills the free space with random data in a hidden `.scorch-freespace` folder, then deletes it, so those leftover bytes are overwritten.

A wipe writes as much data as there is free space, so it adds noticeable wear to the storage chip. Run it when you need it, not as a routine.

- It keeps **Headroom to leave free** (64 MiB by default) so the system doesn't wedge. Other apps will still see the storage as full while it runs, so don't run it while something important is downloading or recording.
- The plan screen shows how much will be written and a rough time.
- **Scrub directory entries** renames every scratch file to a random name before deleting it.
- **Inode table saturation** creates many empty files afterwards (20,000 by default) to make the filesystem reuse old file records. It helps on ext4 and much less on f2fs, which most recent phones use. Off by default.

When the job ends, the scratch folder is gone and the space is back. If the wipe is cut off (the phone switches off, or the app is force stopped), Scorch removes the folder the next time it starts. If Scorch couldn't remove it, the job says so and names the folder; delete it with any file manager.

## Cleaning photo metadata

Select one or more JPEG or PNG files and tap **Metadata**. The next screen shows, per file, what Scorch found and would remove. Other formats are listed as unsupported and left alone.

What gets removed:

- **JPEG:** EXIF (camera, time, GPS), XMP, IPTC and Photoshop blocks, other APP segments, comments, and anything after the end of the image. Phones put extra pictures there (portrait depth maps, secondary images with their own EXIF and GPS) or a short video for motion photos, so those go too. The JFIF header stays, and so do the picture's orientation (so a portrait photo isn't turned sideways) and the Adobe colour marker (without it some pictures show the wrong colours). The colour profile stays unless **Strip ICC colour profiles** is on.
- **PNG:** text chunks, timestamps, `eXIf`, signatures and suggested palettes, plus `iCCP` when stripping colour profiles.

The image data itself is copied byte for byte, so the picture is not re-compressed and loses no quality.

**Where to write the result:**

- **Write a cleaned copy alongside** (default): creates `name_clean.jpg` next to the original and changes nothing about the original, not even its date. An existing file is never overwritten. Check the copy, then shred the original yourself.
- **Rewrite the original in place:** writes the cleaned bytes over the original, same file, same gallery entry. A temporary `.scorch-staged-…` copy sits beside it until the rewrite finishes, so if something goes wrong halfway there is a complete clean copy to recover. The bytes left over at the end of the original are overwritten with random data before the file is shortened.

Every run writes a step-by-step log on the result screen, so if a file comes out unexpectedly you can see what happened.

## The lock

- **Require authentication at launch** asks for your fingerprint, face or screen lock when Scorch opens, and again after it has been in the background longer than **Auto-lock after leaving the app** (60 seconds by default).
- **Re-authenticate before each job** asks again right before anything is overwritten.
- **Allow PIN, pattern or password fallback** lets your screen lock stand in for a biometric. Off means strong biometrics only.

If the phone has nothing to authenticate with (no screen lock, or biometrics only with none enrolled), the lock steps aside instead of locking you out. The typed `SHRED` confirmation still applies.

The lock is a check on who is using the app, not encryption. Scorch has no secrets to protect; it is there so a phone left unlocked on a table can't be used to destroy your files in two taps.

## Settings reference

### Appearance

| Setting | Default | What it does |
|---|---|---|
| Theme | Catppuccin | Catppuccin, Nord, Starfield, Standard or Material You (your wallpaper's colours, Android 12+). |
| Light or dark | Follow system | |
| True black | off | Pure black backgrounds in dark mode. |
| Compact file rows | off | Denser list. |
| Show image previews | on | Thumbnails in the browser, memory only. |
| In-app edge swipe to go back | on | For three-button navigation. |
| Haptics on destructive actions | on | |
| Keep the screen on during jobs | on | The job keeps running with the screen off either way. |

### Security

| Setting | Default | What it does |
|---|---|---|
| Require authentication at launch | on | See [The lock](#the-lock). |
| Re-authenticate before each job | on | |
| Allow PIN, pattern or password fallback | on | |
| Auto-lock after leaving the app | 60 s | 0 to 300 seconds. |
| Block screenshots and recents preview | on | Also hides Scorch from screen recording. |

### Shredding

| Setting | Default | What it does |
|---|---|---|
| Default overwrite schedule | 3 pass: random, random, zero | Also changeable per job on the confirm screen. |
| Random source | AES-256-CTR keystream | Or the system generator directly. |
| Write buffer | 1 MiB | 64 KiB to 8 MiB. Rarely worth changing. |
| Verify every pass | on | Doubles the reading, catches storage that silently didn't write. |
| fsync after every pass | on | Leave on. |
| Rename rounds before unlink | 3 | 0 to 8. |
| Truncate to zero before unlink | on | |
| Normalise timestamps | on | Sets the modified date to 1980-01-01 before deleting. Cleaned photos get it too: the copy, or the original in place mode. |
| Remove emptied directories | on | |
| Follow symlinks | off | On means a link inside your selection can lead the shredder outside it. |
| Require typed confirmation | on | Type `SHRED` to arm the button. |
| Dry run | off | Every job (shred, free space, metadata) reports what it would do and writes nothing. |

### Free space wiping

| Setting | Default | What it does |
|---|---|---|
| Headroom to leave free | 64 MiB | 16 MiB to 1 GiB. |
| Fill file size | 256 MiB | Size of each scratch file. |
| Scrub directory entries | on | Random names before deleting. |
| Inode table saturation | off | See [above](#wiping-free-space). |
| Inode saturation target | 20,000 | 1,000 to 200,000 files. |

### Metadata cleaning

| Setting | Default | What it does |
|---|---|---|
| Where to write the result | Cleaned copy alongside | Or rewrite in place. |
| Strip EXIF, XMP and IPTC | on | |
| Strip ICC colour profiles | off | Removing the profile can change how colours look. |
| Shred the original after cleaning | on | In place mode only: the temporary staging copy is destroyed with a random pass instead of a plain delete. |

### File browser and maintenance

**Show hidden entries**, **Sort by** and **Descending order** control the list. **Reset all settings to defaults** does what it says and touches nothing on disk.

## What Scorch keeps on the phone

In its private app storage, which no other app can read:

- `scorch-settings`: your settings.
- `last-crash.txt`: only if Scorch crashed. It holds the error and the phone model, and is shown on the next launch so you can copy it into a bug report, then deleted when you tap **Clear and continue**.

No history, no logs of what was shredded, no thumbnail cache. App backup is disabled, so none of this goes to Google Drive or to a new phone.

## Legal documents

At the bottom of **Settings**, the **Legal** section opens:

- **Privacy policy:** what Scorch does with data (nothing leaves the phone), the permissions and why, and your rights under the GDPR.
- **Terms of use:** your responsibilities when destroying data, and the warranty and liability.
- **Owner and legal notice:** who publishes Scorch, the copyright, and how to get in touch.
- **License:** the full GNU General Public License v3.
- **Open source licenses:** every library and palette Scorch is built with, with its license text.

The privacy policy, terms and legal notice are in English and Italian. They open in Italian when the phone is set to Italian; the button in the top bar switches language. These are the same files as in the repository's [docs/legal](legal/) folder.

## What overwriting can and can't do

This section exists in the app too (About, "What overwriting can and cannot do"). In short:

- **Flash storage moves writes around.** Phones use flash memory managed by a controller. When an app overwrites a file, the controller usually writes the new data to fresh cells and marks the old ones for cleanup later. Spare cells the controller keeps for itself are never visible to any app. So overwriting makes the old data unreachable through the filesystem, but can't promise the physical cells were rewritten.
- **More passes are unlikely to help.** For the same reason, passes two to seven usually land on fresh cells just like pass one, so they don't make the old data any harder to reach. One random pass is the sensible choice, and the gentlest on the chip: every pass writes the whole file again and adds to its wear. The longer schedules are there for procedures that ask for them.
- **Scorch can't reach filesystem internals.** The journal, inode tables and directory blocks are written by the kernel. Renaming, truncating and resetting timestamps before deleting, plus free space wiping, are the closest an app without root gets.
- **Slack space is out of reach.** The bytes between the end of a file and the end of its last storage block can't be addressed through Android's file APIs.
- **What actually works:** Android encrypts user storage, and a factory reset destroys the key, which makes everything on the phone unreadable at once. For single files, keep sensitive data encrypted (in an encrypted vault app, for example) so that deleting the key is enough.

**Scorch doesn't protect 100% against advanced forensic techniques.** Use it to make deleted files unreachable to recovery apps and casual forensics. Don't rely on it against someone with lab equipment and your phone's chips.

## Troubleshooting

**The file list is empty.** All files access isn't granted. Tap **Grant access** or allow it in Android Settings, Apps, Scorch, Permissions.

**"Verification failed … the storage layer did not commit the overwrite in place".** What Scorch read back differs from what it wrote. Some storage (certain SD cards, network or cloud-backed folders) doesn't overwrite in place. The file was not deleted; treat that storage as unsuitable for shredding.

**"Not writable" or "Could not unlink".** The file is read-only or belongs to something Scorch can't change, for example another app's private folder under `Android/data`.

**A gallery still shows a photo after shredding.** Scorch asks Android's media index to refresh after every job, but some gallery apps keep their own cache. Restart the gallery.

**Free space wipe finished with an error about a folder.** Scorch couldn't delete its scratch folder. It tries again the next time it starts; you can also delete the folder named in the message to get the space back.

**Scorch shows a crash report on launch.** Tap **Copy to clipboard**, paste it into a [bug report](https://github.com/HexRelic/scorch/issues), then **Clear and continue**. Check it first: it can contain file names if the crash involved one.

## Known limits

- Only one job runs at a time.
- Cancelling leaves the interrupted file partly overwritten and not deleted.
- Storage wear can only be shown on phones that let apps read it; most don't.
- Opening a file from another app only works when that app shares the original, not a copy.
- Metadata cleaning supports JPEG and PNG only. HEIC, WebP, video and documents are left as they are.
- Free space wiping makes the storage look full to other apps while it runs.
- Inode saturation does little on f2fs.
- The interface is in English only.
