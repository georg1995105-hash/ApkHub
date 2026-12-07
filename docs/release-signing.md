# Protected Phantom Center release signing

The application ID is permanently `com.apkhub.app`. Debug builds deliberately use
`com.apkhub.app.debug` and must never be published as official releases.

## Signing environment

Configure the GitHub Actions environment `release-signing` with a custom deployment
branch policy allowing only `main`. Use the same dedicated owner key for every
subsequent release. Store the following encrypted environment secrets:

- `PHANTOM_CENTER_KEYSTORE_B64` — base64-encoded owner keystore.
- `PHANTOM_CENTER_STORE_PASSWORD` — keystore password.
- `PHANTOM_CENTER_KEY_ALIAS` — alias of the signing entry.
- `PHANTOM_CENTER_KEY_PASSWORD` — entry password.

Set the public environment variable `PHANTOM_CENTER_CERT_SHA256` to the exact SHA-256
digest of the DER-encoded owner certificate. Never commit or print private material.
Keep an encrypted offline recovery copy of the owner keystore and its password in
separate owner-controlled storage; GitHub Actions secrets cannot be retrieved.

The manual workflow **Signed APK candidate** runs on `main` only. The build job
runs tests and assembles the unsigned APK with no signing secrets. A separate
protected job verifies the artifact digest, checks the signing identity against
the pinned certificate, signs the aligned APK, verifies its package identity,
version and nondebuggable status, and uploads the signed candidate together with
its SHA-256 digest and identity metadata. Missing configuration or a mismatched
certificate is a build failure; no debug-key fallback exists.

## First stable installation and release

The signed release package is separate from the earlier debug application. To
transfer configuration, export a JSON backup from the debug application, install
the signed candidate, and import that backup. Confirm that the important data is
present before removing the obsolete debug application. If the earlier app
version does not export OTA URLs or other new fields, retain them separately.

The first candidate must be verified on Android phones/tablets and Android TV,
including install confirmation, update over the permanent signed package,
retention of data and downgrade/signature rejection. The candidate workflow
does not publish a GitHub Release or create an OTA channel by itself. Publication
is a separate authorized action after those release gates have passed.
