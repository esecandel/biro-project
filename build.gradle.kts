plugins {
    id("com.android.application") version "8.9.2" apply false
    kotlin("android") version "2.1.20" apply false
    kotlin("jvm") version "2.1.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.20" apply false
    id("com.google.devtools.ksp") version "2.1.20-1.0.32" apply false
    id("com.diffplug.spotless") version "7.0.2"
}
subprojects {
    apply(plugin = "com.diffplug.spotless")
    configure<com.diffplug.gradle.spotless.SpotlessExtension> {
        kotlin { target("src/**/*.kt"); ktfmt("0.54").kotlinlangStyle() }
        kotlinGradle { target("*.gradle.kts"); ktfmt("0.54").kotlinlangStyle() }
    }
}
