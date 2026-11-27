# Contributing to Scorch

Thanks for wanting to help. This page covers how to build and test Scorch, and what makes a change easy to accept.
Small fixes are just as welcome as features, and so are bug reports with a clear way to reproduce them.

- 🐛 [Reporting bugs](#reporting-bugs)
- 🛠️ [Building](#building)
- 🧪 [Testing](#testing)
- 📦 [Release builds](#release-builds)
- 🧹 [Code style](#code-style)
- 📬 [Sending a change](#sending-a-change)
- ⚖️ [Licensing of contributions](#licensing-of-contributions)

## Reporting bugs

Open an issue with the Scorch version, your phone model and Android version, what you did, what you expected and what happened. If Scorch showed a crash report, paste it (check it for file names first). Security problems go through private reporting instead, see [SECURITY.md](SECURITY.md).

## Building

You need:

- JDK 17 or newer,
- the Android SDK with platform 36 and build-tools 36.0.0 (`sdkmanager "platforms;android-36" "build-tools;36.0.0" "platform-tools"`),
- a `local.properties` with `sdk.dir=/path/to/Android/Sdk`, or `ANDROID_HOME` set.

The Gradle wrapper downloads the right Gradle (9.5.1) and checks its SHA-256. Then:

```bash
./gradlew assembleDebug
```

The APK is in `app/build/outputs/apk/debug/`. Debug builds install as `io.github.hexrelic.scorch.debug`, next to a release build.

The project uses AGP 9's built-in Kotlin, so the `org.jetbrains.kotlin.android` plugin is deliberately absent; only the Compose compiler plugin is applied. Compose comes from BOM 2026.04.01, the last one that works with `compileSdk 36`.

## Testing

```bash
./gradlew testDebugUnitTest
```

The unit tests cover `core/` and `security/` on the JVM, using hand-built JPEG and PNG bytes and a fake free space function, so they need no device. A change to how files are overwritten, cleaned or deleted needs a test that fails without it.

For anything that touches storage, also try it on an emulator or a spare phone: grant all files access, shred a few copies, wipe free space, clean a photo taken with the phone's camera (portrait mode photos have the most hidden extras). Use files you don't mind losing.

## Release builds

The legal documents in `docs/legal/` are shown in the app as they are, so keep the English and Italian versions in step, and update the date at the top of both when the meaning changes. If a change alters what Scorch does with data (a new permission, anything that leaves the phone), the privacy policy changes in the same commit.

Release builds are minified with R8 and strip `android.util.Log` calls. Gradle builds them unsigned and reproducibly (see [docs/REPRODUCIBLE.md](docs/REPRODUCIBLE.md)); signing is a separate step on a copy. An unsigned APK doesn't install, so for trying a change on a phone use the debug build.

`packaging/release.sh` makes a release from a clean commit: it runs the tests, builds from clean, signs a copy with `apksigner` and writes the signed APK, the unsigned one and `SHA256SUMS` to `../dist/<version>/`. It reads the key from a `keystore.properties` file in the project root, which is never committed:

```properties
storeFile=/path/to/scorch-release.jks
keyAlias=scorch
```

`apksigner` asks for the keystore password, so it is never written to disk. Without `keystore.properties` the script writes only the unsigned APK, to `../dist/<version>-unsigned/`.

To publish your own build, create a key once with `keytool -genkeypair -v -storetype PKCS12 -keystore scorch-release.jks -alias scorch -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Your Name"` (the name is public: anyone can read it from the APK), and keep the keystore and its password backed up: Android only installs updates signed with the same key. A build signed with another key is a different app; please give it another name and icon ([TRADEMARKS.md](TRADEMARKS.md#forks)).

Dependencies are checked against the SHA-256 hashes in `gradle/verification-metadata.xml`. After adding or updating one, regenerate that file as described in [docs/REPRODUCIBLE.md](docs/REPRODUCIBLE.md#adding-or-updating-a-dependency) and review the diff.

## Code style

- Kotlin official code style, as Android Studio formats it.
- Read [ARCHITECTURE.md](ARCHITECTURE.md) first, especially the design rules.
- No new dependencies without an issue first. No networking, analytics or image loading libraries.
- Keep `core/` free of Android UI code, so it stays testable on the JVM.
- Everything read from a file is untrusted: check lengths before allocating, and stream rather than load.
- UI text says what really happens. If a setting can't do what its label suggests, change the label.

## Sending a change

Pull requests on this repository are open to collaborators only, so everything that ships has been reviewed and committed by the maintainer. Fixes are still welcome, through an issue:

1. Open an issue that describes the problem and your fix. For code, attach a patch (`git format-patch` or `git diff`), or link to a branch in your fork.
2. Keep it to one topic.
3. Add or update tests, and run `./gradlew testDebugUnitTest assembleDebug`.
4. Say how you tested it, and on which Android version.

If the change goes in, it's credited to you in the changelog.

## Licensing of contributions

Scorch is published under the [GNU General Public License v3.0 or later](LICENSE). By sending a contribution you confirm that you wrote it (or have the right to submit it), and you agree that it is distributed under that license and that the maintainer may also license it under other terms. You keep the copyright of your contribution, and you'll be credited in the changelog.
