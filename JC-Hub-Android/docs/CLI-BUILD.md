# Direct SDK build recipe

The delivered APKs are direct command-line source builds, not APK patches. The full standard Gradle source project is also included. The command-line script expects a local JDK 21, installed SDK and Gradle 8.14.3 distribution, plus these pinned unpacked/downloaded dependencies:

```
dependencies/
  pdf/
    pdfbox.aar            com.tom-roush:pdfbox-android:2.0.27.0
    bcprov-jdk15to18.jar   org.bouncycastle:bcprov-jdk15to18:1.72
    bcpkix-jdk15to18.jar   org.bouncycastle:bcpkix-jdk15to18:1.72
    bcutil-jdk15to18.jar   org.bouncycastle:bcutil-jdk15to18:1.72
  auth/
    zxing.aar             com.journeyapps:zxing-android-embedded:4.3.0
    core.jar              com.google.zxing:core:3.5.3
```

Use your original signing key; the script never generates a replacement. The SDK pipeline compiles all plugin Kotlin source, links app and scanner resources including the library R class, copies PDFBox assets and library Java resources, dexes classes/libs, aligns and signs. It excludes only the unused generic scanner activity, intent/contract wrappers and their dependencies from the embedded-camera AAR. Those wrappers are not used by the custom scanner; the embedded view classes and their resources are retained. Normal Gradle uses the standard AAR and removes the generic activity via manifest merge. Builds may differ in binary hash between Gradle and CLI; their package/version/certificate and source features are the same.

```sh
python3 docs/build-cli.py --sdk /path/to/android-sdk --gradle /path/to/gradle-8.14.3 --deps /path/to/dependencies --out ./build/cli
```

The direct build does not exercise physical-device camera or fingerprint.
