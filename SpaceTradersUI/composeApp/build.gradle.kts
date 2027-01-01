import com.codingfeline.buildkonfig.compiler.FieldSpec.Type.STRING
import kotlinx.kover.gradle.plugin.dsl.CoverageUnit
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpackConfig

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.jetbrainsCompose)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.buildkonfig)
    alias(libs.plugins.koinCompiler)
    alias(libs.plugins.kover)
    alias(libs.plugins.ktlint)
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName = "composeApp"
        browser {
            commonWebpackConfig {
                outputFileName = "composeApp.js"
                devServer =
                    (devServer ?: KotlinWebpackConfig.DevServer()).apply {
                        static =
                            (static ?: mutableListOf()).apply {
                                add(project.projectDir.path)
                            }
                    }
            }
        }
        binaries.executable()
    }

    jvmToolchain(21)

    val desktop = jvm("desktop")
    desktop.compilations.matching { it.name == "dev" }.all { desktop.compilations.getByName("test").associateWith(this) }

    compilerOptions {
        allWarningsAsErrors = true
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        val desktopMain by getting
        val desktopTest by getting
        val skikoMain by creating { dependsOn(commonMain.get()) }
        desktopMain.dependsOn(skikoMain)
        wasmJsMain.get().dependsOn(skikoMain)

        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.koin.annotations)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.contentNegotiation)
            implementation(libs.ktor.serialization.json)
            implementation(libs.lifecycle.viewmodel.compose)
            implementation(libs.navigation.compose)
            implementation(libs.serialization.json)
        }
        desktopMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.coroutines.swing)
            implementation(libs.ktor.client.cio)
        }
        wasmJsMain.dependencies {
            implementation(libs.ktor.client.js)
        }
        desktopTest.dependencies {
            implementation(libs.compose.ui.test.junit4)
            implementation(libs.coroutines.test)
            implementation(libs.kotest.assertions)
            implementation(libs.kotlin.test.junit)
            implementation(libs.ktor.client.mock)
        }
    }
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
                annotatedBy("kotlinx.serialization.Serializable")
                packages("spacetradersui.composeapp.generated.resources")
            }
        }
        verify {
            rule("lines") { minBound(80, CoverageUnit.LINE) }
            rule("branches") { minBound(75, CoverageUnit.BRANCH) }
        }
    }
}

apply(from = "../../gradle/specification.gradle.kts")

tasks.withType<Test>().configureEach {
    dependsOn("downloadSpec")
    maxParallelForks = 2
    systemProperty("java.util.prefs.userRoot", temporaryDir.path)
}

buildkonfig {
    packageName = "com.anjo.spacetraders"

    defaultConfigs {
        listOf("backendUrl", "oidcIssuer", "oidcClientId").forEach { name ->
            buildConfigField(STRING, name, providers.gradleProperty(name).get())
        }
    }
}

compose.desktop {
    application {
        mainClass = "com.anjo.spacetraders.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            modules("java.instrument", "java.management", "java.prefs", "jdk.httpserver", "jdk.unsupported")
            packageName = "SpaceTradersKMP"
            packageVersion = providers.gradleProperty("appVersion").get()
            linux { iconFile = file("src/desktopMain/composeResources/drawable/app_icon.png") }
            windows { iconFile = file("icons/icon.ico") }
            macOS { iconFile = file("icons/icon.icns") }
        }
    }
}
