pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/")
        maven("https://maven.kikugie.dev/releases")
    }
}
plugins { id("dev.kikugie.stonecutter") version "0.10.1" }
stonecutter {
    create(rootProject) {
        for (v in listOf("1.21.4", "1.21.5", "1.21.6", "1.21.7", "1.21.8", "1.21.9", "1.21.10", "1.21.11")) version(v).buildscript("build.obf.gradle.kts")
        for (v in listOf("26.1", "26.1.1", "26.1.2", "26.2", "26.3", "26.4", "26.4.1")) version(v)
        vcsVersion = "26.3"
    }
}
rootProject.name = "factory-blueprints"
