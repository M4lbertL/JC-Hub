plugins {
    id("com.android.application") version "8.13.0" apply false
    id("com.android.library") version "8.13.0" apply false
    id("org.jetbrains.kotlin.android") version "2.2.10" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
}
val robolectricSdks by configurations.creating
dependencies {
    robolectricSdks("org.robolectric:android-all-instrumented:15-robolectric-13954326-i7") { isTransitive = false }
}
tasks.register<Sync>("prepareRobolectricSdks") {
    from(robolectricSdks)
    into(layout.projectDirectory.dir(".local/robolectric-sdks"))
}
