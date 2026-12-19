import java.util.Properties

pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/")
        gradlePluginPortal()
        maven("https://maven.neoforged.net/releases")
        maven("https://maven.kikugie.dev/releases")
    }
    plugins {
        id("net.neoforged.moddev") version "2.0.149"
        id("net.neoforged.moddev.legacyforge") version "2.0.149"
        id("fabric-loom") version "1.16.3"
    }
}
plugins {
    id("dev.kikugie.stonecutter") version "0.9.7"
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "EmberSDL"
include("common")
val matrix = Properties()
settingsDir.resolve("gradle/targets.properties").inputStream().use { matrix.load(it) }
val portsOnly = providers.gradleProperty("ember.portsOnly").orNull.toBoolean()
stonecutter {
    create(rootProject) {
        for (node in matrix.stringPropertyNames().sorted()) {
            val loader = node.substringBefore('-')
            val mc = node.substringAfter('-')
            val full = matrix.getProperty(node).substringBefore('|') == "full"
            if (portsOnly && full) continue
            val adapter = if (full) loader else "bridge"
            version(node, mc).buildscript("build.$adapter.gradle.kts")
        }
        vcsVersion = "fabric-26.1.2"
    }
}
