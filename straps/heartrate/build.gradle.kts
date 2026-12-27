import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.detekt)
}

// A strap uses :core and nothing else of ours. See docs/adding-a-strap.md.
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
            implementation(project(":core"))
        }
        commonTest.dependencies {
            implementation(project(":straps:testing"))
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
