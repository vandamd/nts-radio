pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven {
            name = "JitPack"
            url = uri("https://jitpack.io")
        }
    }
    versionCatalogs {
        create("libs") {
            from(files("sdk/gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "nts-radio"

// The Light SDK is a submodule; its modules build alongside the tool, as in the SDK repository.
includeBuild("sdk/plugin")
include(":lint-rules", ":sdk:shared", ":sdk:ui", ":sdk:client", ":tool")
project(":lint-rules").projectDir = file("sdk/lint-rules")
project(":sdk:shared").projectDir = file("sdk/sdk/shared")
project(":sdk:ui").projectDir = file("sdk/sdk/ui")
project(":sdk:client").projectDir = file("sdk/sdk/client")
