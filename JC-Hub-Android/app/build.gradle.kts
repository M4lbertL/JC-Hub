plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
android {
    namespace = "com.jc.hub"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    defaultConfig {
        applicationId = "com.jc.hub.preview"
        minSdk = 28
        targetSdk = 36
        versionCode = 49
        versionName = "0.10.10-tools"
    }
    buildFeatures { compose = true }
    androidResources { noCompress += "apk" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isIncludeAndroidResources = true }
}
dependencies {
    implementation(project(":core-model"))
    implementation(project(":core-data"))
    implementation(project(":core-ui"))
    implementation(project(":budget-feature"))
    testImplementation(project(":passwords-feature"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("androidx.compose.ui:ui-test-junit4")
}
tasks.withType<Test>().configureEach {
    dependsOn(rootProject.tasks.named("prepareRobolectricSdks"))
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir", rootProject.file(".local/robolectric-sdks").absolutePath)
    val isolatedHome = rootProject.file(".local/test-home")
    systemProperty("user.home", isolatedHome.absolutePath)
    systemProperty("robolectric.graphicsMode", "NATIVE")
    systemProperty("jc.screenshot.dir",rootProject.file("evidence/screenshots").absolutePath)
    val isolatedTemp = rootProject.file(".local/ui-test-tmp")
    systemProperty("java.io.tmpdir", isolatedTemp.absolutePath)
    doFirst { isolatedHome.mkdirs(); isolatedTemp.mkdirs() }
}
