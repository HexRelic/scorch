# Changelog

What changed in each Scorch release, newest first.
Versions follow `MAJOR.MINOR.PATCH`: minor releases add features, patch releases fix things.

- 🚀 [1.0.0](#100)

## 1.0.0

The first public release.

**Shredding**

- Files and folders are overwritten in place, pass by pass, with an fsync after every pass and an optional SHA-256 read-back check, then renamed a few times, truncated, dated 1980 and unlinked.
- Five overwrite schedules, labelled honestly: one zero pass, one random pass, random-random-zero, the DoD 5220.22-M sequence and Schneier's seven passes. The schedule can be changed per job on the confirm screen.
- Symlinks are not followed, when expanding a selection or when removing emptied folders, unless you turn that on.
- Dry run: every job reports what it would do and writes nothing.

**Free space and metadata**

- Free space wiping fills the volume with random data in a hidden folder, then releases the space. If a wipe is cut off, Scorch removes the leftover folder the next time it starts.
- Metadata cleaning for JPEG and PNG without re-encoding: EXIF (GPS included), XMP, IPTC, comments, PNG text chunks, and the extra pictures or motion photo video after the end of a JPEG. Orientation and colours stay as they were. It writes a clean copy by default and leaves the original exactly as it is, or rewrites the original in place.

**Seeing what you destroy**

- Shred from any app: Scorch appears as "Shred with Scorch" in *Open with* and *Share*. The link is traced to the real file and checked byte for byte before the confirm screen opens; copies and old `file://` links are refused.
- File type icons for documents, spreadsheets, code, archives, APKs, media and more, with the extension on the badge.
- Preview popup: tap a file's icon for a large preview (picture, video frame, cover art, PDF first page, text) with its exact name, folder, size and date.
- Hidden characters in file names (direction overrides, zero width characters) are spelled out, so `invoice<U+202E>fdp.exe` can't pass for a PDF.
- The confirm screen shows each file's folder, the amount of work and a time estimate.
- Storage wear card, on phones that let apps read the eMMC or UFS wear values.

**Privacy and safety**

- No network permission, no trackers, no Play Services. App backup is disabled.
- Biometric or screen lock at launch and before each job, a typed `SHRED` confirmation, and screenshots blocked by default.
- Legal section at the bottom of Settings: privacy policy, terms of use, legal notice (English and Italian), the full GPL text and the open source licenses, the same documents as in `docs/legal/`.

**Project**

- Published under GPL-3.0-or-later, with NOTICE, TRADEMARKS.md and the licenses of all bundled libraries.
- Unit tests for the shredder, free space wiper, metadata cleaner, lock policy, file kinds, link matching, text sniffing and storage wear parsing.
- Reproducible builds: the unsigned release APK can be rebuilt byte for byte from the release tag, and every dependency is checked against a recorded SHA-256. `packaging/release.sh` signs a copy and `packaging/reproduce.sh` checks the build.
- Install from the releases page, Obtainium or the HexRelic F-Droid repository, all with the same signed APK.
