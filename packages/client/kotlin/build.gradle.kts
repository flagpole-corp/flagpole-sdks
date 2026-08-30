import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.0.21"
    kotlin("plugin.serialization") version "2.0.21"
    id("org.jlleitschuh.gradle.ktlint") version "12.1.1"
    `java-library`
    `maven-publish`
}

group = "dev.useflagpole"
version = "0.0.1"

repositories {
    mavenCentral()
}

dependencies {
    api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.3")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}

kotlin {
    jvmToolchain(17)
    compilerOptions {
        // Java 11 bytecode keeps the SDK usable from Android (AGP 4.2+) and older JVMs.
        jvmTarget = JvmTarget.JVM_11
    }
    explicitApi()
}

tasks.test {
    useJUnitPlatform()
}

java {
    withSourcesJar()
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            artifactId = "flagpole"
            from(components["java"])
            pom {
                name.set("Flagpole Kotlin SDK")
                description.set("Feature-flag client for Kotlin and Android")
                url.set("https://github.com/flagpole-corp/flagpole-sdks")
                licenses {
                    license {
                        name.set("MIT")
                        url.set("https://github.com/flagpole-corp/flagpole-sdks/blob/main/LICENSE")
                    }
                }
            }
        }
    }
}
