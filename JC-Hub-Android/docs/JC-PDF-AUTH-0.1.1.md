# JC Hub · PDF & Authenticator 0.1.1
**December 23, 2026** — Update the two plugins only. Hub remains 0.10.10; Budget, Vault, Notes, Tasks, Auto Scroll and all games remain unchanged.

![Selected Authenticator concept sheet — A + B](AUTHENTICATOR-CONCEPTS.png)

The concept sheet is a design illustration, not a screenshot of the compiled APK. The chosen List/Grid modes are implemented in native UI with a saved layout preference.

## Installation
- In JC Hub → Tools → Choose APK, select the new PDF and Authenticator APKs; approve Android's updates without uninstalling either tool. Both are code 2 (0.1.1-plugin), same package and original certificate as 0.1.0.
- PDF also appears as a candidate when opening a PDF from a content provider (e.g., Samsung My Files). Select JC PDF in **Open with** and choose Just once or Always. If an existing default viewer opens automatically, open the chooser explicitly or clear that app's PDF default first.
- Open Authenticator from JC Hub. Unlock with existing master password, tap Enable fingerprint unlock, and complete Android's strong biometric prompt. Next launch uses biometric unlock when available; master-password fallback remains. No secrets or master password are stored in clear text. Keep the existing master password, encrypted backup and service recovery codes, and verify the updated app before relying on it.
- Press Scan QR; grant camera permission and point the phone at the service's standard TOTP setup QR. Confirm account details and save. Manual setup and image import remain in Settings as fallback. Copy a code by tapping it; manage account via its overflow.
- List and Grid selections are remembered. Favorites are first, and timers reflect each account's configured period. The grid has countdown rings; the compact list includes a shared refresh bar when all displayed periods match.
- In-app PDF navigation, editing, merge/split/export and password-protected copies remain. External PDF entry accepts content URIs only; a separate signature-protected Hub entry remains unchanged in behavior.

## Security
The authenticator keeps the JCA1 encrypted file and master password derivation from the previous release. Fingerprint unlock wraps its existing derived encryption key using an Android Keystore AES key requiring a fresh strong biometric; enrollment changes can invalidate the wrapper. A confirmed master-password session can re-enable it. The wrapped key is salt-bound, and a wrong/corrupted key cannot decrypt the store. The original master password remains necessary for backup recovery. No Internet permission was added. The two APKs are non-debuggable, signed by the original certificate. This is not an independent security audit; hardware biometrics, camera, Samsung chooser and real-phone UI remain untested.

## Build
Restore the original private signing/preview-debug.keystore from the prior private JC-Hub-0.10.10-Tools-Source.zip to signing/preview-debug.keystore. It is deliberately NOT included here. Never commit it to GitHub.
Standard project paths and package IDs are intact. Android SDK 36, build-tools 36.0.0, JDK 21, Gradle 8.14.3:
```sh
./gradlew :tools:pdf:assembleDebug :tools:authenticator:assembleDebug
./gradlew :tools:pdf:testDebugUnitTest :tools:authenticator:testDebugUnitTest
```
Gradle dependency resolution was too slow in the current environment. The delivered binaries were instead compiled from the final Kotlin source with the Gradle distribution's Kotlin 2.0.21 compiler, Android SDK 36 AAPT2, D8, zipalign, and apksigner. The normal Gradle project continues to use Kotlin 2.2.10. PDF and Authenticator no longer pull Compose transitively because neither uses Compose; their small module-local signature-checked Hub navigators preserve original semantics.
See CLI-BUILD.md for the independent build procedure. Normal Gradle/Robolectric UI tests were added/updated but not run this pass. The separate JVM smoke tests use Android framework classes from android-all (API 35) and synthetic data, not hardware.
