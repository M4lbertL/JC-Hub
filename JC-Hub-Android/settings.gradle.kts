pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
 repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
 repositories { google(); mavenCentral() }
}
rootProject.name = "JC Hub - Orbit Flow"
include(":app", ":core-model", ":core-data", ":core-ui", ":budget-feature", ":passwords-feature")
include(":tools:budget", ":tools:budget-standalone", ":tools:passwords")

include(":tools:authenticator", ":tools:pdf")
