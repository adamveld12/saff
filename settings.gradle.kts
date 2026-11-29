pluginManagement {
    repositories {
        google()
        // Google's mirror of Maven Central first; Maven Central itself is the fallback.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        // Google's mirror of Maven Central first; Maven Central itself is the fallback.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}
rootProject.name = "saff"
include(":app")
include(":designsystem")
include(":lint-rules")
include(":konsist")
