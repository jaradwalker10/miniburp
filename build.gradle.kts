import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.gradle.jvm.tasks.Jar

plugins {
    // This version must match the one in settings.gradle.kts
    id("org.jetbrains.kotlin.jvm") version "2.3.0"
    id("org.jetbrains.intellij.platform")
    id("org.jetbrains.changelog")
}

group = "org.miniburp.httprequestmaker"
version = "1.0.6"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

val slf4jJar = file("slf4j-api-2.0.16.jar")
val gsonJar = file("gson-2.15.0.jar")

dependencies {
    // Compile against the local JARs. They are embedded manually below,
    // so they must not be added to the runtime classpath as dependencies.
    compileOnly(files(slf4jJar))
    compileOnly(files(gsonJar))

    testImplementation("junit:junit:4.13.2")

    intellijPlatform {
        // Target IntelliJ 2026.1
        intellijIdea("2026.1")

        // Stable Terminal API
        bundledPlugin("org.jetbrains.plugins.terminal")

        testFramework(TestFrameworkType.Platform)
    }
}

// Embed SLF4J and Gson classes into the plugin JAR(s) so org/slf4j/*.class
// and com/google/gson/*.class ship inside the plugin distribution.
tasks.withType<Jar>().configureEach {
    if (name == "jar" || name == "instrumentedJar") {
        from({ zipTree(slf4jJar) }) {
            // Avoid copying the SLF4J manifest over the plugin's manifest.
            exclude("META-INF/MANIFEST.MF")
        }
        from({ zipTree(gsonJar) }) {
            // Same for Gson's manifest and module-info (Java 9+ module descriptor
            // can confuse older classloaders on the platform side).
            exclude("META-INF/MANIFEST.MF")
            exclude("module-info.class")
        }
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    }
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            // Matches the 2026.1 platform.
            sinceBuild = "261"
        }
    }
}

changelog {
    version.set("${project.version}")
    path.set("${project.projectDir}/CHANGELOG.md")
}