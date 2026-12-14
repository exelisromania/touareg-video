pluginManagement {
    repositories {
        google()
        // Oglinda Google a Maven Central: evită erorile 429 (prea multe cereri) de pe repo.maven.apache.org.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Oglinda Google a Maven Central: evită erorile 429 (prea multe cereri) de pe repo.maven.apache.org.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}
rootProject.name = "TouaregVideo"
include(":app")
