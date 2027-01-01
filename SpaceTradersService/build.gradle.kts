import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import kotlinx.kover.gradle.plugin.dsl.CoverageUnit
import org.springframework.boot.gradle.plugin.SpringBootPlugin
import org.springframework.boot.gradle.tasks.run.BootRun
import java.util.Properties

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.jpa)
    alias(libs.plugins.kotlin.spring)
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.springdoc)
    alias(libs.plugins.openapi.generator)
    alias(libs.plugins.jib)
    alias(libs.plugins.kover)
    alias(libs.plugins.ktlint)
}

apply(from = "../gradle/specification.gradle.kts")

group = "com.anjo"
version = "0.0.1-SNAPSHOT"

repositories {
    mavenCentral()
}

val local: SourceSet by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}
configurations[local.implementationConfigurationName].extendsFrom(configurations.implementation.get())
configurations[local.runtimeOnlyConfigurationName].extendsFrom(configurations.runtimeOnly.get())

dependencies {
    implementation(platform(SpringBootPlugin.BOM_COORDINATES))
    implementation(libs.spring.boot.starter.actuator)
    implementation(libs.spring.boot.starter.data.jpa)
    implementation(libs.spring.boot.starter.flyway)
    implementation(libs.spring.boot.starter.oauth2.resource.server)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.boot.starter.webclient)
    implementation(libs.spring.boot.starter.webflux)
    implementation(libs.springdoc.webflux.ui)
    implementation(libs.jackson.module.kotlin)
    implementation(libs.jackson2.module.kotlin)
    implementation(libs.jackson2.datatype.jsr310)
    implementation(libs.kotlin.logging)
    implementation(libs.kotlin.reflect)
    implementation(libs.kotlinx.coroutines.reactor)
    runtimeOnly(libs.flyway.postgresql)
    runtimeOnly(libs.micrometer.registry.prometheus)
    runtimeOnly(libs.postgresql)

    testImplementation(local.output)
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.boot.testcontainers)
    testImplementation(kotlin("test"))
    testImplementation(libs.kotest.assertions)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.mockserver.client)
    testImplementation(libs.rest.assured)
    testRuntimeOnly(libs.rest.assured.gpath)
    testImplementation(libs.testcontainers.junit)
    testImplementation(libs.testcontainers.mockserver)
    testImplementation(libs.testcontainers.postgresql)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.withType<Test> {
    useJUnitPlatform()
    systemProperty("jdk.httpclient.allowRestrictedHeaders", "host")
}

tasks.register<BootRun>("runLocal") {
    group = "application"
    description = "Runs the service with a fixed local user instead of OIDC."
    mainClass = "com.anjo.spacetradersservice.LocalApplicationKt"
    classpath = local.runtimeClasspath
    args(
        "--spring.profiles.active=local",
        "--spring.config.additional-location=file:$rootDir/../.devops/application-local.yaml",
    )
}

listOf("jib", "jibDockerBuild").forEach { name ->
    tasks.named(name) {
        if (localImage) {
            dependsOn(local.classesTaskName)
            doFirst { check(webPage.resolve("index.html").exists()) { "Build the web UI first: :composeApp:wasmJsBrowserDistribution" } }
        }
    }
}

kotlin {
    compilerOptions {
        allWarningsAsErrors = true
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xwarning-level=DEPRECATION:warning")
    }
    jvmToolchain(21)
}

ktlint {
    version = libs.versions.ktlint.cli
    filter {
        exclude { "/build/" in it.file.path }
    }
}

kover {
    reports {
        filters {
            excludes {
                packages("com.anjo.spacetradersservice.generated")
            }
        }
        verify {
            rule("lines") { minBound(80, CoverageUnit.LINE) }
            rule("branches") { minBound(75, CoverageUnit.BRANCH) }
        }
    }
}

val webPage = file("$rootDir/../SpaceTradersUI/composeApp/build/dist/wasmJs/productionExecutable")
val localImage = providers.gradleProperty("localImage").isPresent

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
        image = providers.gradleProperty("image").getOrElse(if (localImage) "spacetraders-local:dev" else "spacetraders-service:local")
    }
    if (localImage) {
        extraDirectories {
            paths {
                path {
                    setFrom(layout.buildDirectory.dir("classes/kotlin/local"))
                    into = "/app/classes"
                }
                path {
                    setFrom(webPage)
                    into = "/app/resources/static"
                }
                path {
                    setFrom("src/local/image")
                }
            }
            permissions = mapOf("/data" to "777")
        }
    }
    container {
        mainClass = "com.anjo.spacetradersservice." + if (localImage) "LocalApplicationKt" else "SpaceTradersServiceApplicationKt"
        if (localImage) {
            environment =
                mapOf(
                    "SPRING_PROFILES_ACTIVE" to "local",
                    "SPRING_WEB_RESOURCES_CACHE_CACHECONTROL_NOCACHE" to "true",
                    "SPRING_WEB_RESOURCES_CACHE_USELASTMODIFIED" to "false",
                    "OIDC_ISSUER_URI" to "http://localhost/local",
                    "OIDC_AUDIENCE" to "spacetraders",
                    "LOCAL_USER_SUB" to "local-user",
                    "LOCAL_USER_GROUPS" to "spacetraders-user",
                    "LOCAL_TOKEN_KEY_FILE" to "/data/token-key",
                    "APP_ACCOUNTTOKENFILE" to "/data/account-token",
                )
        }
        user = "10001"
        ports = listOf("8080")
        jvmFlags = listOf("-XX:MaxRAMPercentage=75", "-Dkotlin-logging.logStartupMessage=false")
    }
}

val generatedResourcesDir = "${layout.buildDirectory.get().asFile}/generated-resources"
kotlin.sourceSets["main"].kotlin.srcDir(tasks.openApiGenerate.map { "$generatedResourcesDir/src/main/kotlin" })

val adaptedSpec = layout.buildDirectory.file("specification/SpaceTraders.json")

val adaptSpec by tasks.registering {
    dependsOn("downloadSpec")
    val officialSpec = file("$rootDir/../docs/reference/SpaceTraders-2.3.0.json")
    val responseNames = file("$rootDir/specification/response-names.properties")
    inputs.files(officialSpec, responseNames)
    outputs.file(adaptedSpec)
    doLast {
        val names = Properties().apply { responseNames.inputStream().use(::load) }
        adaptedSpec.get().asFile.writeText(adaptSpec(officialSpec.readText(), names))
    }
}

@Suppress("UNCHECKED_CAST")
fun adaptSpec(
    officialSpec: String,
    responseNames: Properties,
): String {
    val spec = JsonSlurper().parseText(officialSpec) as Map<String, Any>
    (spec["paths"] as Map<String, MutableMap<String, Any>>).values.forEach { path ->
        val pathParameters = path.remove("parameters") as List<Any>? ?: emptyList()
        path.values.map { it as MutableMap<String, Any> }.forEach { operation ->
            val id = operation["operationId"] as String
            val security = operation["security"] as List<Map<String, Any>>?
            val authorization =
                mapOf(
                    "name" to "Authorization",
                    "in" to "header",
                    "required" to (security == null || security.none { it.isEmpty() }),
                    "schema" to mapOf("type" to "string"),
                )
            val operationParameters = operation["parameters"] as List<MutableMap<String, Any>>? ?: emptyList()
            operationParameters.forEach { parameter ->
                val variants = (parameter["schema"] as Map<String, Any>)["oneOf"] as List<Map<String, Any>>?
                variants?.first { it["type"] == "array" }?.let { parameter["schema"] = it }
            }
            operation["parameters"] = pathParameters + operationParameters + authorization
            val success =
                (operation["responses"] as Map<String, Map<String, Any>>)
                    .entries
                    .first { it.key.startsWith("2") && "content" in it.value }
                    .value
            val content = success["content"] as Map<String, Map<String, Any>>
            val schema = content.getValue("application/json")["schema"] as MutableMap<String, Any>
            schema["title"] = checkNotNull(responseNames.getProperty(id)) { "No response name for operation $id" }
        }
    }
    return JsonOutput.toJson(spec)
}

tasks.openApiGenerate {
    dependsOn(adaptSpec)
}

openApiGenerate {
    id = "SpaceTradersService"
    inputSpec = adaptedSpec
    outputDir = layout.buildDirectory.dir("generated-resources")
    generatorName = "kotlin"
    packageName = "com.anjo.spacetradersservice.generated"
    configOptions.putAll(
        mapOf(
            "serializationLibrary" to "jackson",
            "useSpringBoot3" to "true",
            "library" to "jvm-spring-webclient",
            "dateLibrary" to "java8",
            "reactive" to "true",
        ),
    )
}

openApi {
    apiDocsUrl.set("http://localhost:8080/v3/api-docs.yaml")
    outputFileName.set("openapi.yaml")
    customBootRun {
        args.set(listOf("--spring.config.additional-location=file:$rootDir/../.devops/application-local.yaml"))
    }
}
