---
status: proposed
date: 2026-12-04
decision-makers: the owner
---

# Distribute the app outside the Play Store

## Context and problem statement

The Android app is the client with every feature, and members install it on their phones. Before December 2026 its APKs were built by hand, signed with the debug key and passed from hand to hand. An installed app had no way to learn that it was out of date. Publishing on the Google Play Store adds a developer account, a review of each release and a delay between a release and the phones. The question was how the app reaches the phones, and how an installed app learns that the server has moved on.

## Considered options

- The Google Play Store.
- F-Droid or another third-party store.
- APKs attached to the GitHub releases, with an update prompt in the app.

## Decision outcome

Chosen option: "APKs attached to the GitHub releases, with an update prompt", because the Release workflow already publishes the GitHub release, and the server knows which release it runs.

The version lives in the tag only. `mise release:next` computes it from the Conventional Commits, and `mise app:release <version>` builds the APK, signed with the release key held in the secrets of the repository. `versionCode` follows from the version (1.3.0 gives 10300), so each release installs over the previous one.

The server advertises the latest APK for its deployment through `GET /api/releases/latest`, open without a session so that an app too old to sign in still learns of it. When the release is newer, the app offers it and downloads the APK from GitHub, without the session token. The installer of Android then checks its signature before it installs. `APP_MINIMUM_VERSION` makes every older app update before it goes on.

### Consequences

- Good, because a release reaches the members the moment the Release workflow ends, with no store review.
- Good, because the operator can require an update when a release breaks the older apps.
- Bad, because each member allows the app to install apps once, and Android treats the APK as coming from an unknown source.
- Bad, because the release key cannot change without every member uninstalling the app, since Android refuses an update signed with another key.
- Bad, because the move away from debug-signed APKs asked each member to uninstall the old app once, losing the settings of the device.
- Bad, because installed apps lag behind the server, so a breaking change of the contract hurts them ([record 0002](0002-generate-both-clients-from-the-openapi-contract.md)).

### Confirmation

`ReleaseControllerTest` covers the endpoint, `tools/tasks/_test/release.test.mjs` the computation of the version, and `AppUpdateViewModelTest` and `ReleaseRepositoryTest` the prompt and the download in the app.

## More information

The endpoint, the prompt and the Release workflow arrived on 2026-12-04, and the first release, v1.3.0, followed version 1.2.0, the last APK distributed by hand. [Releases and deployment](../operations/deployment.md#the-update-prompt-of-the-app) describes the update prompt, and [Publish a release](../runbooks/publish-a-release.md) the steps of a release.
