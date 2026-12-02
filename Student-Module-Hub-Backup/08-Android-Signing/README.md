# Android signing recovery

## What is included

- `release-certificate-public.der`: the public signing certificate extracted from the original APK.
- Certificate fingerprints and identity details in `02-Release-APK/APK_METADATA.txt`.

## What is not included

The original private keystore (`student-module-hub-release.jks`), its passwords, and the actual key
alias are **not** in this backup. GitHub Actions secrets are write-only, so they cannot be exported
through the GitHub API. No replacement key was generated and the production signing configuration
was not changed.

## Required manual recovery step

Restore the original keystore from the project owner's separate encrypted offline/password-manager
backup. Then recreate these GitHub Actions secrets without changing the key:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

The Gradle configuration defaults the alias to `studentmodulehub` only when the environment variable
is absent; the actual alias must come from the owner's secure records.

If the original keystore is lost, existing installations cannot be updated with a new key. A new key
would require a new application identity/signing lineage and is not a recovery of this release.
