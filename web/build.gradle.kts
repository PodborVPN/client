/*
 * Веб-морда Linux-клиента: те же экраны и тот же ViewModel, что на телефоне; мозг — в демоне, за WebSocket.
 */

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

/** Версия на странице — из `version.txt` (его ведёт release-please), та же, что у APK и образа. */
val generateVersion by tasks.registering {
    val versionFile = rootProject.file("version.txt")
    val out = layout.buildDirectory.dir("generated/version/kotlin")
    inputs.file(versionFile)
    outputs.dir(out)
    doLast {
        val v = versionFile.readText().trim()
        check(Regex("""^\d+\.\d+\.\d+$""").matches(v)) { "version.txt: ожидается X.Y.Z, получено «$v»" }
        out.get().file("podbor/web/Version.kt").asFile.apply {
            parentFile.mkdirs()
            writeText("package podbor.web\n\n/** Версия Podbor из version.txt. */\ninternal const val APP_VERSION = \"$v\"\n")
        }
    }
}

kotlin {
    jvmToolchain(21)
    wasmJs {
        browser { commonWebpackConfig { outputFileName = "podbor.js" } }
        binaries.executable()
    }

    sourceSets {
        wasmJsMain.configure { kotlin.srcDir(generateVersion) }
        wasmJsMain.dependencies {
            implementation(project(":ui"))
            implementation(project(":remote"))
            implementation(project.dependencies.platform(libs.arrow.stack))
            implementation(libs.arrow.core)
            implementation(libs.kotlinx.coroutines.core)
        }
    }
}
