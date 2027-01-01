import kotlinx.kover.gradle.plugin.dsl.CoverageUnit

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.jib)
    alias(libs.plugins.kover)
    alias(libs.plugins.ktlint)
    application
}

apply(from = "../gradle/specification.gradle.kts")

group = "com.anjo"
version = "0.0.1-SNAPSHOT"

repositories {
    mavenCentral()
}

dependencies {
    implementation(libs.exposed.jdbc)
    implementation(libs.flyway.postgresql)
    implementation(libs.hikari)
    implementation(libs.kotlin.logging)
    implementation(libs.ktor.server.config.yaml)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.metrics.micrometer)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.request.validation)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.logback.classic)
    implementation(libs.micrometer.prometheus)
    implementation(libs.serialization.json)
    runtimeOnly(libs.logstash.encoder)
    runtimeOnly(libs.postgresql)

    testImplementation(libs.coroutines.test)
    testImplementation(libs.json.schema)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotest.assertions)
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.testcontainers.postgresql)
    testRuntimeOnly(libs.junit.launcher)
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        allWarningsAsErrors = true
    }
}

application {
    mainClass = "com.anjo.spacetradersserver.ApplicationKt"
}

tasks.test {
    dependsOn("downloadSpec")
    useJUnitPlatform()
    maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
    inputs.file("../docs/reference/SpaceTraders-2.3.0.json")
}

kover {
    reports {
        filters { excludes { annotatedBy("kotlinx.serialization.Serializable") } }
        verify {
            rule("lines") { minBound(80, CoverageUnit.LINE) }
            rule("branches") { minBound(75, CoverageUnit.BRANCH) }
        }
    }
}

ktlint {
    version = libs.versions.ktlint.cli
}

jib {
    from {
        image = "eclipse-temurin:21-jre"
        platforms {
            platform {
                os = "linux"
                architecture = "amd64"
            }
            platform {
                os = "linux"
                architecture = "arm64"
            }
        }
    }
    to {
        image = providers.gradleProperty("image").getOrElse("spacetraders-server:dev")
    }
    container {
        user = "10001"
        ports = listOf("8080")
        jvmFlags = listOf("-XX:MaxRAMPercentage=75", "-Dkotlin-logging.logStartupMessage=false")
    }
}
