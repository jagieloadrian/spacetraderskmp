import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.springframework.boot.gradle.tasks.run.BootRun
import java.util.Properties

plugins {
    kotlin("jvm") version "2.0.21"
    kotlin("plugin.jpa") version "2.0.21"
    kotlin("plugin.spring") version "2.0.21"
    id("org.springframework.boot") version "3.3.5"
    id("io.spring.dependency-management") version "1.1.6"
    id("org.springdoc.openapi-gradle-plugin") version "1.9.0"
    id("org.openapi.generator") version "7.9.0"
}

group = "com.anjo"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    //spring
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-webflux")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")

    //swagger-ui
    implementation("org.springdoc:springdoc-openapi-starter-common:2.6.0")
    implementation("org.springdoc:springdoc-openapi-starter-webflux-ui:2.6.0")

    //kotlin
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310:2.18.1")

    implementation("com.google.code.gson:gson:2.11.0")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("io.projectreactor.kotlin:reactor-kotlin-extensions")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-reactor")

    //database
    implementation("org.flywaydb:flyway-core")
    runtimeOnly("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")

    //test - spring
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")

    //test - kotlin
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testImplementation("com.ninja-squad:springmockk:4.0.2")
    testImplementation("io.kotest:kotest-assertions-core:5.9.1")

    //test-coroutines
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test")

    //test - containers
    testImplementation("org.testcontainers:junit-jupiter")
    testImplementation("org.testcontainers:postgresql")
    testImplementation("io.rest-assured:rest-assured")
    testImplementation("org.testcontainers:mockserver")
    testImplementation("org.mock-server:mockserver-netty:5.15.0")

    //test - platform
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test> {
    useJUnitPlatform()
}

tasks.register<BootRun>("runLocal") {
    group = "application"
    description = "Runs the service with a fixed local user instead of OIDC."
    mainClass = "com.anjo.spacetradersservice.LocalApplicationKt"
    classpath = sourceSets.test.get().runtimeClasspath
    args(
        "--spring.profiles.active=local",
        "--spring.config.additional-location=file:$rootDir/../.devops/application-local.yaml",
    )
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict")
    }
    jvmToolchain(17)
}

tasks.compileKotlin {
    dependsOn(tasks.openApiGenerate)
}

val generatedResourcesDir = "${layout.buildDirectory.get().asFile}/generated-resources"
kotlin.sourceSets["main"].kotlin.srcDir("$generatedResourcesDir/src/main/kotlin")

val adaptedSpec = layout.buildDirectory.file("specification/SpaceTraders.json")

val adaptSpec by tasks.registering {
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
fun adaptSpec(officialSpec: String, responseNames: Properties): String {
    val spec = JsonSlurper().parseText(officialSpec) as Map<String, Any>
    val authorization = mapOf(
        "name" to "Authorization",
        "in" to "header",
        "required" to true,
        "schema" to mapOf("type" to "string"),
    )
    (spec["paths"] as Map<String, MutableMap<String, Any>>).values.forEach { path ->
        val pathParameters = path.remove("parameters") as List<Any>? ?: emptyList()
        path.values.map { it as MutableMap<String, Any> }.forEach { operation ->
            val id = operation["operationId"] as String
            val security = operation["security"] as List<Map<String, Any>>?
            val needsToken = security == null || security.none { it.isEmpty() }
            val operationParameters = operation["parameters"] as List<MutableMap<String, Any>>? ?: emptyList()
            operationParameters.forEach { parameter ->
                val variants = (parameter["schema"] as Map<String, Any>)["oneOf"] as List<Map<String, Any>>?
                variants?.first { it["type"] == "array" }?.let { parameter["schema"] = it }
            }
            operation["parameters"] = pathParameters +
                operationParameters +
                listOfNotNull(authorization.takeIf { needsToken })
            val success = (operation["responses"] as Map<String, Map<String, Any>>)
                .entries.first { it.key.startsWith("2") && "content" in it.value }.value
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
    inputSpec = adaptedSpec.map { it.asFile.path }
    outputDir = generatedResourcesDir
    generatorName = "kotlin"
    packageName = "com.anjo.spacetradersservice.generated"
    configOptions.putAll(
            mapOf(
                    "serializationLibrary" to "jackson",
                    "useSpringBoot3" to "true",
                    "library" to "jvm-spring-webclient",
                    "dateLibrary" to "java8",
                    "reactive" to "true"
            )
    )
}

openApi {
    apiDocsUrl.set("http://localhost:8080/v3/api-docs.yaml")
    outputFileName.set("openapi.yaml")
}