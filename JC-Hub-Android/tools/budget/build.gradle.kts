plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
android {
 namespace="com.jc.hub"
 compileSdk=36
 buildToolsVersion="36.0.0"
 defaultConfig { applicationId="com.jc.tools.budget"; minSdk=28;targetSdk=36;versionCode = 31;versionName = "0.7.30-plugin" }
 buildFeatures { compose=true }
 compileOptions {sourceCompatibility=JavaVersion.VERSION_17;targetCompatibility=JavaVersion.VERSION_17}
 kotlinOptions {jvmTarget="17"}
}
dependencies {implementation(project(":core-model"));implementation(project(":core-data"));implementation(project(":core-ui"));implementation(project(":budget-feature"))}
