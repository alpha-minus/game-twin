# Contributing to Game Twin

Fork the project, branch from `develop` as `feature/short-description`, and open a pull request back to `develop`. Describe the change, how you tested it and any device-specific behavior. Keep credentials, signing files and personal data out of commits, logs and screenshots.

Run `./gradlew :app:assembleDebug :app:testDebugUnitTest` with the [build prerequisites](README.md#building-from-source). Fork workflows may need maintainer approval.

## Maintainer workflow from a phone

1. Ask Codex to start from the latest develop, make one change on a feature branch, add tests and open a PR targeting develop. Keep the merge decision with you.
2. Review the diff, especially workflows, Gradle files and dependencies, before approving any fork run. Require approval for all outside contributors under Settings → Actions → General. Keep third parties on forks. Never give PR jobs secrets or self-hosted runners.
3. Check **Android build and tests**. Merge reviewed changes into develop. Open Actions → Android in a signed-in handheld browser and select the successful develop push matching the commit. Download the artifact within seven days, unzip it and install Game Twin Debug on Android 13+. Use a disposable folder and test accounts. Each runner can sign with a different debug key, so you may need to uninstall the previous debug copy and lose its local data. Leave the stable app installed.
4. Test startup, vault access, offline reopening, controller navigation and both screens where available. Record device, commit and results on the PR. For release, open a develop → main PR and use a merge commit to preserve history. If GitHub requires an update, create a release branch from develop, merge main into that branch and submit it to main. Keep develop intact. Release signing stays separate.

For quick testing, open Actions → Android → Run workflow on a trusted branch and leave **Build APK without unit tests** checked. Manual runs appear once the workflow reaches main. Uncheck the box for a full run. A quick run cannot supply the required **Android build and tests** check.

On PRs the APK and unit tests run in parallel. On trusted same-repository PRs, download the artifact from the run summary as soon as **Build debug APK** finishes. Wait for the combined check before merging, even if the device test passes. Fork PRs run checks without an APK upload in the supplied workflow. Treat any artifact from unreviewed code as unsafe.

## One-time owner setup

With GitHub CLI authenticated as alpha-minus, push develop from main and feature/android-ci, then open feature/android-ci → develop. After the check passes run `bash scripts/protect-branches.sh` from the reviewed setup branch. It checks collaborators, invitations and writable deploy keys, sets read-only workflow defaults and adds a ruleset without bypasses. Review installed GitHub Apps separately for write/admin grants. Keep the owner as the only writer. Zero required approvals lets the sole maintainer merge their own passing PRs. CODEOWNERS requests review and does not enforce access. Recheck access after any permission change.
