import org.jetbrains.intellij.platform.gradle.extensions.intellijPlatform

rootProject.name = "org.miniburp.httprequestmaker"

pluginManagement {
    plugins {
        // Align Kotlin version with what IntelliJ 2026.1 expects.
        id("org.jetbrains.kotlin.jvm") version "2.3.0"
        id("org.jetbrains.changelog") version "2.5.0"
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    // Use the latest IntelliJ Platform Gradle Plugin compatible with 2026.1
    id("org.jetbrains.intellij.platform.settings") version "2.19.0"
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        intellijPlatform {
            defaultRepositories()
        }
    }
}