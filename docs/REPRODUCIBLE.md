# Reproducible builds

Anyone can rebuild Scorch from source and get exactly the same bytes as the published APK, apart from the signature.
Read this if you want to check that the app on your phone was built from this source and nothing else.

- 🧱 [Why the build is deterministic](#why-the-build-is-deterministic)
- 🛠️ [Rebuilding a release](#rebuilding-a-release)
- 🔍 [Comparing with the published APK](#comparing-with-the-published-apk)
- 🔑 [Signing certificate](#signing-certificate)
- 🚀 [Making a release](#making-a-release)
- 📦 [Adding or updating a dependency](#adding-or-updating-a-dependency)

## Why the build is deterministic

- The Gradle version is fixed and its download is checked by SHA-256 (`gradle/wrapper/gradle-wrapper.properties`).
- Every dependency has an exact version (`gradle/libs.versions.toml`), and the SHA-256 of every downloaded library and plugin is checked on every build (`gradle/verification-metadata.xml`).
- The build tools version is fixed (36.0.0), and so is the JDK level the code is compiled for (17).
- No version-control data, dependency metadata, build date or machine path ends up in the APK.
- No native code, and nothing is downloaded or generated from the network while building, apart from the checked dependencies.
- The release APK is built unsigned. Signing is a separate step on a copy, so the unsigned build is what you compare.

R8 shrinking is on. Its output depends only on its inputs, which the points above pin down.

`packaging/reproduce.sh` builds the committed source twice, in two folders with different paths, and compares the results byte for byte. On 27 November 2026 it gave identical APKs for 1.0.0, and so did a build with an empty Gradle cache, where every dependency was downloaded and checked again. Both ran on one Linux machine with OpenJDK 17; a second, independent rebuild is welcome.

## Rebuilding a release

You need JDK 17 and the Android SDK with platform 36 and build-tools 36.0.0. Point `ANDROID_HOME` at the SDK, or create a `local.properties` file with `sdk.dir=...`. The first build downloads Gradle and the dependencies, each checked against its recorded hash.

Check out the tag of the release you want to compare, for example:

```bash
git clone --branch v1.0.0 https://github.com/HexRelic/scorch.git
```

```bash
cd scorch && ./gradlew --no-daemon --no-build-cache clean assembleRelease
```

```bash
sha256sum app/build/outputs/apk/release/app-release-unsigned.apk
```

The hash must match the `scorch-<version>-unsigned.apk` line of the `SHA256SUMS` file attached to that release.

To confirm that the build is reproducible on your own machine, run `packaging/reproduce.sh` from the project root.

## Comparing with the published APK

A signed APK differs from the unsigned build only by its signature block. [apksigcopier](https://github.com/obfusk/apksigcopier), the tool F-Droid uses for this, copies the signature from the published APK onto your build and checks that the result is valid:

```bash
apksigcopier compare scorch-1.0.0.apk --unsigned app/build/outputs/apk/release/app-release-unsigned.apk
```

If it succeeds, the published APK was built from this source and nothing else.

Without apksigcopier, the script in this repository does the same comparison with Python alone. It takes the signature block out of the published APK and compares every other byte:

```bash
python3 packaging/same_build.py scorch-1.0.0.apk app/build/outputs/apk/release/app-release-unsigned.apk
```

Then `apksigner verify scorch-1.0.0.apk` confirms that the signature itself is valid.

## Signing certificate

SHA-256 of the release signing certificate (`CN=HexRelic`):

```
607117b135d6e41f27c0f93a6497be6885a1074798d9ec2d5d5fad1872437f28
```

Check an APK with `apksigner verify --print-certs scorch-<version>.apk`. The same value is the `AllowedAPKSigningKeys` entry in the HexRelic F-Droid repository, which refuses any APK signed with another key, and it is pinned in `packaging/release.sh`.

## Making a release

1. Raise `versionCode` and set `versionName` in `app/build.gradle.kts`, and add the release to `CHANGELOG.md`.
2. Commit, then run `packaging/release.sh` (it needs `keystore.properties`, see [CONTRIBUTING.md](../CONTRIBUTING.md#release-builds)). It runs the tests, builds from clean, signs a copy with schemes v2 and v3 (keeping the alignment, so signing adds nothing but the signature), checks the certificate and the contents and writes the signed APK, the unsigned APK and `SHA256SUMS` to `../dist/<version>/`.
3. Run `packaging/reproduce.sh` and check that its hash matches the unsigned line in `SHA256SUMS`.
4. Tag the commit `v<versionName>`, push the tag, and attach the signed APK and `SHA256SUMS` to the GitHub release. Only one APK goes on the release page, so Obtainium picks the right file. The unsigned one stays out: anyone can rebuild it.
5. Add the signed APK to the HexRelic F-Droid repository.

## Adding or updating a dependency

Regenerate the hashes for every task the project and CI run, with an empty Gradle cache. A warm cache can skip artifacts that a first build on another machine downloads, and that machine's build then fails verification.

```bash
GRADLE_USER_HOME="$(mktemp -d)" ./gradlew --write-verification-metadata sha256 clean assembleRelease assembleDebug testDebugUnitTest lintDebug
```

Review the changes to `gradle/verification-metadata.xml`: each new entry should be a library you meant to add, from the repository you expect. Then update `THIRD_PARTY_LICENSES.md` (`packaging/third_party_licenses.py`).
