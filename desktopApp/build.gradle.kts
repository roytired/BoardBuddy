import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    sourceSets {
        jvmMain.dependencies {
            implementation(project(":shared"))
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutines.swing)
        }
        jvmTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

tasks.withType<Test>().configureEach {
    jvmArgs("--enable-native-access=ALL-UNNAMED")
}

compose.desktop {
    application {
        mainClass = "com.boardbuddy.desktop.MainKt"
        jvmArgs("--enable-native-access=ALL-UNNAMED")

        val currentJavaHome = File(System.getProperty("java.home"))
        val hasJpackage = File(currentJavaHome, "bin/jpackage.exe").exists() ||
            File(currentJavaHome, "bin/jpackage").exists()
        if (!hasJpackage) {
            project.extensions.findByType(JavaToolchainService::class.java)?.let { toolchains ->
                listOf(25, 22, 17).firstNotNullOfOrNull { version ->
                    runCatching {
                        toolchains.launcherFor {
                            languageVersion.set(JavaLanguageVersion.of(version))
                        }.get().metadata.installationPath.asFile.absolutePath
                    }.getOrNull()
                }?.let { resolvedJavaHome ->
                    javaHome = resolvedJavaHome
                }
            }
        }

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "BoardBuddy"
            packageVersion = providers.gradleProperty("packageVersion").orElse("1.0.0").get()
            description = "Offline-first student planner and companion app"
            vendor = "BoardBuddy"
            copyright = "Copyright (c) 2026 Roy"
            licenseFile.set(rootProject.file("LICENSE"))

            modules("java.instrument", "java.naming", "java.sql", "jdk.unsupported")

            windows {
                iconFile.set(project.file("src/jvmMain/resources/boardbuddy-logo.ico"))
                menu = true
                menuGroup = "BoardBuddy"
                shortcut = true
                dirChooser = true
                perUserInstall = true
                upgradeUuid = "4a8b9d3e-7c21-4f6a-9b12-8e5c3d4f1a20"
            }
        }
    }
}
