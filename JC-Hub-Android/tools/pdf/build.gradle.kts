plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
 namespace="com.jc.pdf"
 compileSdk=36
 buildToolsVersion="36.0.0"
 defaultConfig { applicationId="com.jc.tools.pdf"; minSdk=28; targetSdk=36; versionCode=8; versionName="0.6.0-plugin" }
 buildTypes.getByName("debug") { isDebuggable=false }
 compileOptions {sourceCompatibility=JavaVersion.VERSION_17;targetCompatibility=JavaVersion.VERSION_17}
 kotlinOptions {jvmTarget="17"}
}
dependencies { implementation("com.tom-roush:pdfbox-android:2.0.27.0"); implementation("com.google.mlkit:text-recognition:16.0.1"); testImplementation("junit:junit:4.13.2") }
android { testOptions { unitTests.isIncludeAndroidResources = true } }
dependencies { testImplementation("org.robolectric:robolectric:4.16") }
tasks.withType<Test>().configureEach {
 dependsOn(rootProject.tasks.named("prepareRobolectricSdks"))
 systemProperty("robolectric.offline","true")
 systemProperty("robolectric.dependency.dir",rootProject.file(".local/robolectric-sdks").absolutePath)
 systemProperty("robolectric.graphicsMode","NATIVE")
 systemProperty("jc.screenshot.dir",rootProject.file("evidence/screenshots").absolutePath)
}

dependencies { implementation("me.zhanghai.android.libarchive:library:1.1.7") }
