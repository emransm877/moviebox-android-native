# Development and release checks

JDK 17, Android SDK platform 36, Gradle wrapper 8.9 and Android Gradle Plugin 8.7.3
are used. Configure your SDK through ANDROID_HOME or an untracked local.properties.
Run `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest`.
The committed wrapper verifies its distribution SHA256.

The optional manually dispatched GitHub workflow runs unit tests, Android lint, debug APK compilation and
instrumentation APK compilation. It neither contacts a live service for tests nor
publishes an application. Device/emulator instrumentation is a separate maintainer
step; optional live observation classes are not automatic CI acceptance checks.
Run routine validation locally. Never enable or trigger GitHub Actions without
the maintainer's explicit confirmation for that run.

For a release, `tools/build_release.py` accepts `--identity` pointing to an existing
private signing identity outside this repository and `--output` for local outputs.
It reads private signing credentials locally without printing them, runs release
unit/lint/build plus debug/test compilation, and writes the versioned APK and
SHA256 file. It does not create a signing key or publish anything. Never commit
identity JSON, keystores, passwords or local build logs. Keep the existing signing
certificate for in-place updates. Do not configure release signing in public CI
until a separately reviewed secret-storage workflow is ready.

Before publication: run source checks, inspect permissions and non-debuggable
release status, verify the signing certificate and checksum, run the selected
physical/emulator scenarios, inspect screenshots against the exact source, update
release notes and known limits, then upload the approved APK and checksum together.

See [fixture provenance and explicit skips](TEST_FIXTURES.md) before running
instrumentation. A compilation pass is not a captured-art scenario pass.

The instrumentation component is `org.emransm.moviebox.phone.test/org.emransm.moviebox.phone.OwnedQaRunner`. It isolates automatic update metadata checks from the public GitHub quota, snapshots optional-update preferences and restores them after QA. Use a disposable emulator for destructive or upgrade probes. Public source omits the private future-APK fixture; those archive scenarios explicitly skip when it is absent. Metadata-only prompt/cooldown scenarios still run without it.

## Optional Firebase configuration for 0.1.5

The public source builds without a Firebase project; push then stays unavailable while manual update checks and playback remain usable. To configure your own Android Firebase app, set `MOVIEBOX_FIREBASE_CONFIG` to a private, local `google-services.json` whose package matches `org.emransm.moviebox.phone`. Gradle generates client resource values at build time. Set `MOVIEBOX_PUSH_BACKEND_URL` (or `MOVIEBOX_PUSH_REGISTRY_URL`) to the reviewed HTTPS followed-show service. Configuration is part of the candidate identity.

Never include a Firebase Admin/service-account key, OAuth token, registration token or private signing identity in the APK/source/archive. Sender authorization belongs only in a separately approved private server secret store. The native SDK is firebase-messaging 25.1.3 to retain API 23 support; its resolved runtime inventory and mixed license texts are bundled and checked locally.

LivePushRegistrationObservation and LivePushArtworkObservation are explicitly invoked, disposable-emulator observations. Their token files remain private and must never be copied into public screenshots or source. A native notification-render fixture is not real FCM delivery. Android 13+ host-grant/revoke policy checks are separate from visual permission-prompt evidence.
