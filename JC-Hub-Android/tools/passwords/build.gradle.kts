plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
android {
 namespace="com.jc.hub"
 compileSdk=36
 buildToolsVersion="36.0.0"
 defaultConfig { applicationId="com.jc.tools.passwords"; minSdk=28;targetSdk=36;versionCode = 5;versionName = "0.7.15-plugin" }
 buildFeatures { compose=true }
 compileOptions {sourceCompatibility=JavaVersion.VERSION_17;targetCompatibility=JavaVersion.VERSION_17}
 kotlinOptions {jvmTarget="17"}
}
dependencies {implementation(project(":core-ui"));implementation(project(":passwords-feature"))}
