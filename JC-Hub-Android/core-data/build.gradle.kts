plugins { id("com.android.library"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.jc.hub.data"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    defaultConfig { minSdk = 28 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isIncludeAndroidResources = true }
}
dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16")
}
tasks.withType<Test>().configureEach {
    dependsOn(rootProject.tasks.named("prepareRobolectricSdks"))
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir", rootProject.file(".local/robolectric-sdks").absolutePath)
    val isolatedHome = rootProject.file(".local/test-home")
    systemProperty("user.home", isolatedHome.absolutePath)
    val isolatedTemp = rootProject.file(".local/data-test-tmp")
    systemProperty("java.io.tmpdir", isolatedTemp.absolutePath)
    doFirst { isolatedHome.mkdirs(); isolatedTemp.mkdirs() }
}
