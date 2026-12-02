import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType

plugins {
    kotlin("jvm") version "2.4.21"
    id("org.jetbrains.intellij.platform") version "2.19.0"
}

group = "com.nezhraba.myformatter"
version = providers.gradleProperty("releaseVersion").getOrElse("0.0.0-dev")

repositories {
    mavenCentral()
    intellijPlatform { defaultRepositories() }
}

dependencies {
    intellijPlatform {
        goland("2026.2.4")
        bundledPlugin("org.jetbrains.plugins.go")
        bundledPlugin("com.jetbrains.sh")
        plugin("com.jetbrains.php", "262.12573.28")
        testFramework(org.jetbrains.intellij.platform.gradle.TestFrameworkType.Platform)
    }
    testImplementation("junit:junit:4.13.2")
}

kotlin { jvmToolchain(25) }

intellijPlatform {
    pluginConfiguration {
        ideaVersion { sinceBuild = "262" }
    }
}

// The Go and PHP plugins cannot load in the same IDE sandbox, so each language is tested in its own IDE.
tasks.test { exclude("**/PhpFormatterPlatformTest*") }

intellijPlatformTesting {
    testIde {
        register("testPhpStorm") {
            type = IntelliJPlatformType.PhpStorm
            version = "2026.2.4"
            task {
                useJUnit()
                testClassesDirs = sourceSets.test.get().output.classesDirs
                classpath += sourceSets.test.get().output + sourceSets.main.get().output
                include("**/PhpFormatterPlatformTest*")
            }
        }
    }
}

// The configuration only exists once the test IDE above is registered.
dependencies {
    intellijPlatform {
        testFramework(
            org.jetbrains.intellij.platform.gradle.TestFrameworkType.Platform,
            configurationName = "intellijPlatformTestDependencies_testPhpStorm",
        )
    }
}
