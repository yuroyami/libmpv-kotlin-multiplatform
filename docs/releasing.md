# Releasing

Every step is a command that the owner starts. Once the Central Portal has validated an upload, it releases the upload with no further click.

Releases go to Maven Central under the group `io.github.yuroyami`. Versions 0.3.0 and older stay in the old repository at `https://yuroyami.github.io/maven`, and nothing new goes there.

## Before the first release

The "Publish release" workflow needs four repository secrets:

| Secret | Value |
|---|---|
| `MAVEN_CENTRAL_USERNAME` | The user name of a Central Portal user token |
| `MAVEN_CENTRAL_PASSWORD` | The password of the same token |
| `SIGNING_IN_MEMORY_KEY` | An ASCII-armored GPG private key |
| `SIGNING_IN_MEMORY_KEY_PASSWORD` | The passphrase of that key |

The `io.github.yuroyami` namespace must be verified on the Central Portal.

## The steps

1. **Pins.** If an upstream version changes, edit `buildscripts/include/depinfo.sh`. Run `buildscripts/download-deps.sh --refresh`, then `scripts/check-gate.sh tier2`. Tier 2 builds arm64 and runs the device tests.
2. **CA list.** Run `scripts/update-ca-bundle.sh`. It refreshes Mozilla's list of certificate authorities that macOS and iOS cores trust. Commit the file if it changed.
3. **Version and notes.** Set `settings.publishing.version` in `library.module-template.yaml`. Run `./kotlin do updateBuildInfo`, so `BuildInfo` carries the new version. Set the version in the install lines of `README.md` and of the pages in `docs/`: `git grep -n 'libmpv-kmp.*:[0-9]' README.md docs` finds them. Add a `## [x.y.z] - YYYY-MM-DD` section to `CHANGELOG.md` that names what changed and the versions inside. Commit with the subject `Release x.y.z`. Push.
4. **Natives.** Run the "Release natives" workflow with the tag `vx.y.z`. The workflow creates the tag at the current commit if the tag does not exist. It builds the four ABIs, each as LGPL and as GPL, and the nine static mpv trees. It links each tree into a shared library for C and an XCFramework for Xcode, and plays a clip with each. It attaches the zips, the tree tarballs, the shared libraries, the XCFramework, their checksums, `SOURCES.txt` and the mpv, FFmpeg and alsa-lib source tarballs to the release. Check the release page: thirty-two library assets, eighteen tree assets, twelve assets for C and Swift, and four source assets.
5. **Publish.** Run the "Publish release" workflow with `version` set to `x.y.z`. Leave `release` on. The workflow runs on a macOS runner. It builds three projects outside this build against the staged artifacts (`scripts/check-consumers.sh`). It refuses a version that does not match `library.module-template.yaml`, has no dated changelog section, or is already on Maven Central. It downloads the release's zips and trees, verifies them, and checks them with `checkAndroidNatives` and `checkTrees`. It links the desktop and Apple libraries from the trees, checks them with `checkDesktopJni` and `checkNativeInterop`, and refuses unsigned files. Then it uploads one deployment to the Central Portal.
6. **Portal.** The Central Portal validates the upload and then releases it, because `publishingMode` is `auto` in `library.module-template.yaml`. To look at the files first, run step 5 with `release` off. The upload then waits on the portal. Open it and check that each of the twelve modules is there: `libmpv-kmp-native`, `libmpv-kmp-android-natives`, `libmpv-kmp-android-natives-gpl`, `libmpv-kmp`, `libmpv-kmp-view`, `libmpv-kmp-compose`, `libmpv-kmp-canvas`, `libmpv-kmp-canvas-android-natives`, and the four desktop natives `libmpv-kmp-macos-arm64-natives`, `libmpv-kmp-linux-x64-natives`, `libmpv-kmp-linux-arm64-natives` and `libmpv-kmp-windows-x64-natives`. Press Publish. If something is wrong, drop the upload instead, fix the cause, and run step 5 again.
7. **Check.** For each module, `https://repo1.maven.org/maven2/io/github/yuroyami/<module>/x.y.z/` answers 200. The files can take some time to appear after the release.
8. **Docs.** Run the "Docs" workflow to deploy the site for the new version.
9. **Consumers.** Only now bump the version in consuming projects. A consumer pinned to a version that Maven Central does not serve yet has red CI until it does.

Maven Central never replaces or deletes a published version. A wrong version is followed by a corrected one.

## Publishing from a machine

The workflow is the normal path. A machine that publishes must be an arm64 Mac, because the macOS JNI library and the Apple klibs build there. To publish from a machine instead, set the four values in these variables: `KOTLIN_TOOLCHAIN_MAVEN_CENTRAL_USERNAME`, `KOTLIN_TOOLCHAIN_MAVEN_CENTRAL_PASSWORD`, `KOTLIN_TOOLCHAIN_SIGNING_KEY` and `KOTLIN_TOOLCHAIN_SIGNING_KEY_PASSPHRASE`. Then run:

```bash
.github/scripts/fetch-natives.sh vx.y.z
.github/scripts/fetch-natives.sh vx.y.z gpl
.github/scripts/fetch-natives.sh vx.y.z trees
buildscripts/download-deps.sh --tools-only
./kotlin do crossToolchains
./kotlin do checkAndroidNatives
./kotlin do checkTrees
./kotlin do checkDesktopJni
./kotlin do checkNativeInterop
./kotlin publish mavenCentral -m libmpv-kmp-native -m libmpv-kmp-android-natives -m libmpv-kmp-android-natives-gpl -m libmpv-kmp \
    -m libmpv-kmp-view -m libmpv-kmp-compose -m libmpv-kmp-canvas -m libmpv-kmp-canvas-android-natives \
    -m libmpv-kmp-macos-arm64-natives -m libmpv-kmp-linux-x64-natives \
    -m libmpv-kmp-linux-arm64-natives -m libmpv-kmp-windows-x64-natives
```

A machine publish uses the committed `publishingMode: auto`, so the Central Portal releases the upload once it validates. Then do steps 7 to 9.

## Rebuilding an old version

The native zips of every version stay on its GitHub release page, and the trees from the first version that has them. To rebuild a version, check out its tag. Run `.github/scripts/fetch-natives.sh vx.y.z`, and with trees on an arm64 Mac also the commands of the previous section up to `checkTrees`. Then run `./kotlin publish mavenLocal` with the same `-m` flags. Tags before 0.4.0 build with Gradle: run `./gradlew publishToMavenLocal` there instead.
