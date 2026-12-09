import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.KotlinJvm
import com.vanniktech.maven.publish.SonatypeHost

plugins {
    kotlin("jvm") version "2.0.21"
    kotlin("plugin.serialization") version "2.0.21"
    id("org.jlleitschuh.gradle.ktlint") version "12.1.1"
    `java-library`
    id("com.vanniktech.maven.publish") version "0.30.0"
}

group = "dev.useflagpole"
version = "0.1.0"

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
    explicitApi()
}

tasks.test {
    useJUnitPlatform()
}

// Maven Central (Central Portal), same setup as the Java SDK. Credentials and the
// signing key come from the ORG_GRADLE_PROJECT_mavenCentral* / signingInMemoryKey*
// environment variables set by .github/workflows/release-kotlin.yml.
mavenPublishing {
    // Maven Central needs a javadoc jar; a Kotlin-only library has no Javadoc, so it's empty.
    configure(KotlinJvm(javadocJar = JavadocJar.Empty(), sourcesJar = true))
    publishToMavenCentral(SonatypeHost.CENTRAL_PORTAL, automaticRelease = true)
    signAllPublications()
    coordinates("dev.useflagpole", "flagpole", version.toString())

    pom {
        name.set("Flagpole Kotlin SDK")
        description.set("Feature-flag client for Kotlin and Android")
        url.set("https://github.com/flagpole-corp/flagpole-sdks")
        inceptionYear.set("2026")
        licenses {
            license {
                name.set("MIT")
                url.set("https://github.com/flagpole-corp/flagpole-sdks/blob/main/LICENSE")
            }
        }
        developers {
            developer {
                id.set("flagpole")
                name.set("Flagpole")
                email.set("flagpole.cloud@gmail.com")
                url.set("https://useflagpole.dev")
            }
        }
        scm {
            url.set("https://github.com/flagpole-corp/flagpole-sdks")
            connection.set("scm:git:https://github.com/flagpole-corp/flagpole-sdks.git")
            developerConnection.set("scm:git:ssh://git@github.com/flagpole-corp/flagpole-sdks.git")
        }
    }
}
