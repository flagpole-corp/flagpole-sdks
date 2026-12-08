import com.vanniktech.maven.publish.JavaLibrary
import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.SonatypeHost

plugins {
    `java-library`
    id("com.vanniktech.maven.publish") version "0.30.0"
    id("com.diffplug.spotless") version "6.25.0"
}

group = "dev.useflagpole"
version = "0.1.0"

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

val jacksonVersion = "2.17.2"
val servletVersion = "6.0.0"
val springVersion = "6.1.13"
val springBootVersion = "3.3.4"

dependencies {
    api("com.fasterxml.jackson.core:jackson-databind:$jacksonVersion")

    // Framework glue is optional — only on the classpath if the consumer already has it.
    compileOnly("jakarta.servlet:jakarta.servlet-api:$servletVersion")
    compileOnly("org.springframework:spring-webmvc:$springVersion")
    compileOnly("org.springframework.boot:spring-boot:$springBootVersion")
    compileOnly("org.springframework.boot:spring-boot-autoconfigure:$springBootVersion")
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor:$springBootVersion")

    testImplementation(platform("org.junit:junit-bom:5.11.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("jakarta.servlet:jakarta.servlet-api:$servletVersion")
    testImplementation("org.springframework:spring-webmvc:$springVersion")
    testImplementation("org.springframework:spring-test:$springVersion")
    testImplementation("org.springframework.boot:spring-boot:$springBootVersion")
    testImplementation("org.springframework.boot:spring-boot-autoconfigure:$springBootVersion")
}

tasks.test {
    useJUnitPlatform()
}

// Javadoc is published (Maven Central requires it); don't fail the release on doc lint.
tasks.withType<Javadoc>().configureEach {
    (options as StandardJavadocDocletOptions).addStringOption("Xdoclint:none", "-quiet")
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-parameters")
}

spotless {
    java {
        googleJavaFormat("1.22.0")
        target("src/**/*.java")
    }
}

// Maven Central (Central Portal). Credentials and the signing key come from the
// ORG_GRADLE_PROJECT_mavenCentral* / signingInMemoryKey* environment variables
// set by .github/workflows/release-java.yml.
mavenPublishing {
    configure(JavaLibrary(javadocJar = JavadocJar.Javadoc(), sourcesJar = true))
    publishToMavenCentral(SonatypeHost.CENTRAL_PORTAL, automaticRelease = true)
    signAllPublications()
    coordinates("dev.useflagpole", "flagpole-java", version.toString())

    pom {
        name.set("Flagpole Java SDK")
        description.set("Feature-flag client for Java servers, with Servlet and Spring Boot glue")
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
