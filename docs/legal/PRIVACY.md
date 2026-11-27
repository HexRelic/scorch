# Privacy policy

How Scorch handles personal data, written to meet the EU General Data Protection Regulation (GDPR, Regulation (EU) 2016/679) and the Italian Personal Data Protection Code (Legislative Decree 196/2003).
Short version: the app sends nothing anywhere, and the author receives no data from it. [Versione italiana](PRIVACY.it.md).

- 🟢 [In short](#in-short)
- 🧑 [Who is responsible](#who-is-responsible)
- 📱 [What the app does on your phone](#what-the-app-does-on-your-phone)
- 🔐 [Permissions](#permissions)
- 💬 [When you contact the author](#when-you-contact-the-author)
- 📦 [Downloads and app stores](#downloads-and-app-stores)
- ⚖️ [Your rights](#your-rights)
- 🧒 [Children](#children)
- 🔄 [Changes to this policy](#changes-to-this-policy)

Last updated: 27 November 2026, for Scorch 1.0.0.

## In short

- Scorch has no internet permission. It can't send data anywhere, and it contains no analytics, advertising, tracking, crash reporting service or update check.
- There are no accounts and no cookies.
- Everything Scorch reads (your files, previews, storage wear values) is processed on your phone, under your control, and never leaves it.
- The author only gets personal data if you choose to contact them, for example by opening an issue on GitHub.

## Who is responsible

Scorch is free software written and maintained by **HexRelic**, a private individual who publishes the project under that name. For the personal data described in [When you contact the author](#when-you-contact-the-author), HexRelic is the data controller.

Contact for privacy requests and anything private: [roundish-old-comic@duck.com](mailto:roundish-old-comic@duck.com). You can also use the project's GitHub page, https://github.com/HexRelic/scorch, where the private form under **Security**, **Report a vulnerability** is read only by the maintainer.

There is no data protection officer: one isn't required for a project that processes no personal data on a large scale (Article 37 GDPR).

## What the app does on your phone

When you use Scorch, the data stays on the device and is handled by the app for you. The author has no access to it, and none of it is transmitted.

- **Your files.** Scorch lists, previews, overwrites and deletes the files and folders you select. Previews (pictures, video frames, PDF pages, text) are decoded in memory and never written to disk.
- **Files Scorch writes itself.** Wiping free space fills a hidden `.scorch-freespace` folder with random data and removes it at the end, or the next time Scorch starts if the wipe was cut off. Cleaning metadata writes a new copy next to the original, or rewrites the original if you chose that. These files contain only random data or your own pictures, and stay on your phone.
- **Files from other apps.** When you pick "Shred with Scorch" in another app, Scorch receives a link to the file, reads it to check it's the original, and shows it on the confirm screen. Nothing is kept afterwards.
- **Storage wear.** On phones that allow it, Scorch reads the wear values of the storage chip from the system. They describe the hardware, not you, and are only shown on screen.
- **Unlock.** Fingerprint, face or screen lock checks are done by Android. Scorch only learns whether the check succeeded; it never sees or stores biometric data.
- **Settings.** Your preferences are saved in the app's private storage.
- **Crash report.** Only if the app crashes, a report is saved in private storage and shown on the next launch. It contains the time, the phone model, the Android version and the technical error trace, which can include a file name or path. You can copy it or delete it. It's never sent automatically; if you paste it into a public issue, check it first.
- **Notifications.** Progress notifications are marked secret, so their content isn't shown on the lock screen.
- **No history.** Scorch keeps no list of what it destroyed.
- **No backup.** Android cloud backup and device-to-device transfer are disabled for Scorch's data.

Uninstalling Scorch removes its settings and any crash report. The author never has a copy of the files you destroy, so there is nothing the author could restore.

## Permissions

| Permission | Why |
|---|---|
| All files access (`MANAGE_EXTERNAL_STORAGE`) | Overwrite files in place, at their real location. Used only on what you select and confirm. |
| Storage (`READ`/`WRITE_EXTERNAL_STORAGE`) | The same, on older Android versions only. |
| Biometric (`USE_BIOMETRIC`) | The optional lock at launch and before each job. |
| Foreground service, wake lock | Long jobs keep running when you leave the app, and the phone doesn't sleep in the middle of an overwrite. |
| Notifications (`POST_NOTIFICATIONS`) | Progress and a cancel button. |

The internet, network state, location and advertising ID permissions are explicitly removed from the app.

## When you contact the author

If you write to the author by email, or open an issue, comment, send a pull request or file a private report on GitHub, the author receives what you choose to send: your email address or GitHub username and profile, the text, and any attachment (for example a crash report or screenshot).

- **Purpose:** answering you, fixing bugs and security problems, and keeping a record of the project's development.
- **Legal basis:** the author's legitimate interest in maintaining the project and replying to the people who use it (Article 6(1)(f) GDPR). You don't have to provide anything; without it, the author just can't answer.
- **Who else sees it:** issues, comments and pull requests are public on GitHub. Private reports are visible only to the maintainer. GitHub, Inc. hosts the project and processes this data as an independent controller under its own [privacy statement](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement), including transfers outside the European Economic Area with the safeguards described there. Emails pass through DuckDuckGo's Email Protection forwarding service, which doesn't keep them, to the author's private mailbox; the email providers involved handle messages only to deliver and store them. The author does not sell or share your data with anyone else.
- **How long:** public issues and pull requests stay as part of the project's history for as long as the project exists. Emails and private reports are deleted when they're no longer needed to handle the problem, at the latest two years after it's closed. You can ask for your data to be removed at any time (see [Your rights](#your-rights)); you can also edit or delete your own comments on GitHub yourself.

No automated decisions or profiling are made about you.

## Downloads and app stores

Scorch is downloaded from GitHub: from the project's Releases page, directly or through Obtainium, or from the HexRelic F-Droid repository, which is hosted on GitHub Pages. The download itself is handled by GitHub under its own privacy policy, and Obtainium or your F-Droid client under theirs. The author only sees aggregate download counts of the Releases page, never who downloaded the app.

## Your rights

Under Articles 15 to 22 GDPR you can ask the author for access to your personal data, its rectification or erasure, restriction of processing, data portability, and you can object to processing based on legitimate interest. Write to [roundish-old-comic@duck.com](mailto:roundish-old-comic@duck.com) (or use the channels in [Who is responsible](#who-is-responsible)). The author may ask for information to confirm your identity when that's needed to know which data is yours. You'll get an answer within one month, extendable by two further months for complex requests (Article 12 GDPR). Requests are free of charge.

Since the app itself sends nothing, the author holds no data about how you use Scorch and can't answer questions about it: that data is only on your phone.

You also have the right to lodge a complaint with a supervisory authority (Article 77 GDPR): in Italy the Garante per la protezione dei dati personali, https://www.garanteprivacy.it, or the authority of the EU country where you live or work.

## Children

Scorch collects no personal data from anyone, children included. Contacting the author happens on GitHub, which has its own minimum age.

## Changes to this policy

If the way Scorch handles data changes, this policy is updated before the change is released, with a new date at the top and a note in the [changelog](../../CHANGELOG.md). The complete history of the text is in the project's git repository.

This policy is also available in Italian. If the two versions differ, the Italian one prevails.
