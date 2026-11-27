plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

// Robolectric normally downloads its ~200 MB Android framework jar from Maven Central while the
// tests run, once per test JVM. On CI runners that gets HTTP 429 (rate limited). Resolve the jar
// through Gradle instead (downloaded once, cached between runs) and run Robolectric offline
// against that copy.
val robolectricAndroidAll: Configuration by configurations.creating {
    isTransitive = false
}

dependencies {
    add(robolectricAndroidAll.name, libs.robolectric.android.all)
}

val robolectricJarsDir = layout.buildDirectory.dir("robolectric-jars")

val syncRobolectricJars by tasks.registering(Sync::class) {
    from(robolectricAndroidAll)
    into(robolectricJarsDir)
}

subprojects {
    tasks.withType<Test>().configureEach {
        dependsOn(syncRobolectricJars)
        systemProperty("robolectric.offline", "true")
        systemProperty("robolectric.dependency.dir", robolectricJarsDir.get().asFile.absolutePath)
    }
}
