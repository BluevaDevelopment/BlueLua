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
    maven("https://repo.extendedclip.com/releases/") { content { includeGroup("me.clip") } }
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

    compileOnly("io.papermc.paper:paper-api:1.18.2-R0.1-SNAPSHOT")
    compileOnly("me.clip:placeholderapi:2.11.6")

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

tasks.test { useJUnitPlatform() }

tasks.shadowJar {
    archiveClassifier.set("")
    val libs = "net.blueva.lua.libs"
    relocate("net.blueva.luak", "$libs.luak")
    relocate("net.blueva.foundation", "$libs.foundation")
    relocate("net.kyori", "$libs.kyori")
    relocate("kotlin", "$libs.kotlin")
    exclude("META-INF/maven/**", "META-INF/*.kotlin_module")
    mergeServiceFiles()
}

tasks.jar { archiveClassifier.set("thin") }
tasks.build { dependsOn(tasks.shadowJar) }
