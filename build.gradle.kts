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
    implementation("net.blueva:luak-jvm:$luakVersion")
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
    systemProperty("bluelua.updateStubs", System.getProperty("bluelua.updateStubs") ?: "false")
}

// BlueFoundation talks to the server's own Adventure, so it is relocated apart from our bundled copy.
val foundation: Configuration by configurations.creating

dependencies {
    foundation("net.blueva.foundation:BlueFoundation:$foundationVersion")
}

val libs = "net.blueva.lua.libs"

val foundationJar = tasks.register<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("foundationJar") {
    archiveClassifier.set("foundation")
    configurations = listOf(foundation)
    relocate("net.blueva.foundation", "$libs.foundation")
    exclude("META-INF/**")
}

tasks.shadowJar {
    archiveClassifier.set("shaded")
    dependencies { exclude(dependency("net.blueva.foundation:.*:.*")) }
    relocate("net.blueva.luak", "$libs.luak")
    relocate("net.blueva.foundation", "$libs.foundation")
    relocate("net.kyori", "$libs.kyori")
    relocate("kotlin", "$libs.kotlin")
    relocate("org.bstats", "$libs.bstats")
    exclude("META-INF/maven/**", "META-INF/*.kotlin_module")
    mergeServiceFiles()
}

val pluginJar = tasks.register<Jar>("pluginJar") {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(tasks.shadowJar.map { zipTree(it.archiveFile) })
    from(foundationJar.map { zipTree(it.archiveFile) })
}

tasks.jar { archiveClassifier.set("thin") }
tasks.build { dependsOn(pluginJar) }
