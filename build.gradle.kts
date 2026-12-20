import java.util.Properties

plugins {
    kotlin("jvm") version "2.5.0"
    id("com.gradleup.shadow") version "9.6.1"
}

val buildProps = Properties().apply { file("build.properties").inputStream().use { load(it) } }

group = "net.blueva.lua"
version = "${buildProps["year"]}.${buildProps["build"]}"

repositories {
    mavenCentral()
    maven("https://repo.blueva.net/releases") { content { includeGroupByRegex("net\\.blueva.*") } }
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://jitpack.io") { content { includeGroup("com.github.PlaceholderAPI") } }
}

val luakVersion = "26.14"
val foundationVersion = "26.49"
val adventureVersion = "4.26.1"

dependencies {
    // Everything under implementation is downloaded at startup: list it in RuntimeLibraries too.
    implementation("net.blueva:luak-jvm:$luakVersion") {
        exclude(group = "org.apache.bcel") // only for luajc, which is not used
    }
    implementation("net.blueva.foundation:BlueFoundation:$foundationVersion")
    implementation("net.kyori:adventure-text-minimessage:$adventureVersion")
    implementation("net.kyori:adventure-text-serializer-gson:$adventureVersion") {
        exclude(group = "com.google.code.gson")
    }
    implementation("net.kyori:adventure-text-serializer-legacy:$adventureVersion")
    implementation("net.kyori:adventure-text-serializer-plain:$adventureVersion")

    implementation("org.bstats:bstats-bukkit:3.2.1")

    compileOnly("io.papermc.paper:paper-api:1.18.2-R0.1-SNAPSHOT")
    compileOnly("com.github.PlaceholderAPI:PlaceholderAPI:2.11.6") { isTransitive = false }

    testImplementation(kotlin("test"))
    testImplementation("io.papermc.paper:paper-api:1.18.2-R0.1-SNAPSHOT")
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        freeCompilerArgs.add("-Xjdk-release=17")
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.processResources {
    val props = mapOf("version" to project.version.toString())
    inputs.properties(props)
    filesMatching("plugin.yml") { expand(props) }
}

tasks.test {
    useJUnitPlatform()
    val classpath = configurations.runtimeClasspath.get().incoming.artifacts.artifacts
        .map { it.id.componentIdentifier.displayName }
    systemProperty("bluelua.runtimeClasspath", classpath.joinToString(","))
    systemProperty("bluelua.updateStubs", System.getProperty("bluelua.updateStubs") ?: "false")
}

// Only the downloader itself and bStats, which refuses to run unrelocated, go inside the jar.
val bundled: Configuration by configurations.creating

dependencies {
    bundled("net.blueva.foundation:BlueFoundation-Common:$foundationVersion") { isTransitive = false }
    bundled("org.bstats:bstats-bukkit:3.2.1")
}

tasks.shadowJar {
    archiveClassifier.set("")
    configurations = listOf(bundled)
    exclude {
        it.path.startsWith("net/blueva/foundation/") && !it.path.startsWith("net/blueva/foundation/dependencies")
    }
    exclude("META-INF/**")
    relocate("org.bstats", "net.blueva.lua.libs.bstats")
}

tasks.jar { archiveClassifier.set("thin") }
tasks.build { dependsOn(tasks.shadowJar) }
