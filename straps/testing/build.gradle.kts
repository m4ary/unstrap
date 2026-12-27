import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.detekt)
}

// The tests every strap has to pass, and a pretend Bluetooth link to run them on. Used by tests only, never shipped.
kotlin {
    jvmToolchain(21)
    jvm {
        // Bytecode level matches the Android app module.
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    iosArm64()
    iosSimulatorArm64()
    // For the Bluetooth test app (bluetooth-test), which runs on a Mac.
    macosArm64()

    compilerOptions {
        allWarningsAsErrors.set(true)
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":core"))
            api(kotlin("test"))
            api(libs.coroutines.test)
        }
        jvmMain.dependencies {
            api(kotlin("test-junit"))
        }
    }
}

// Same rules as :app (config/detekt.yml).
detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt.yml"))
}

dependencies {
    detektPlugins(libs.compose.rules.detekt)
}
