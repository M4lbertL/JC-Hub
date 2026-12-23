plugins { id("com.android.library"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
android {
 namespace="com.jc.budget"
 compileSdk=36
 buildToolsVersion="36.0.0"
 defaultConfig {minSdk=28}
 buildFeatures {compose=true}
 testOptions {unitTests.isIncludeAndroidResources=true}
 compileOptions {sourceCompatibility=JavaVersion.VERSION_17;targetCompatibility=JavaVersion.VERSION_17}
 kotlinOptions {jvmTarget="17"}
}
dependencies {
 implementation(project(":core-data"));implementation(project(":core-model"));implementation(project(":core-ui"))
 implementation("com.google.mlkit:text-recognition:16.0.1")
 testImplementation("junit:junit:4.13.2")
 testImplementation("org.robolectric:robolectric:4.16")
 testImplementation("androidx.compose.ui:ui-test-junit4")
}

tasks.withType<Test>().configureEach {
 dependsOn(rootProject.tasks.named("prepareRobolectricSdks"))
 systemProperty("robolectric.offline","true")
 systemProperty("robolectric.dependency.dir",rootProject.file(".local/robolectric-sdks").absolutePath)
 systemProperty("robolectric.graphicsMode","NATIVE")
 systemProperty("jc.screenshot.dir",rootProject.file("evidence/screenshots").absolutePath)
 systemProperty("user.home",rootProject.file(".local/test-home").absolutePath)
 systemProperty("java.io.tmpdir",rootProject.file(".local/ui-test-tmp").absolutePath)
 doFirst{rootProject.file(".local/test-home").mkdirs();rootProject.file(".local/ui-test-tmp").mkdirs()}
}
