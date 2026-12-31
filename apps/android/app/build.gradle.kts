import org.gradle.api.artifacts.dsl.LockMode

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

val wifi = providers.gradleProperty("wifi").isPresent

android {
    namespace = "com.cossa.remoteplay"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.cossa.remoteplay"
        minSdk = 21
        targetSdk = 35
        testInstrumentationRunner = "com.cossa.remoteplay.BridgeInstrumentation"
        versionCode = 1
        versionName = "0.1.0-dev"
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".dev"
        }
        create("demo") {
            initWith(getByName("debug"))
            applicationIdSuffix = if (wifi) ".wifi" else ".visual"
            matchingFallbacks += listOf("debug")
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a")
            isUniversalApk = false
        }
    }

    sourceSets {
        getByName("main").jniLibs.srcDir(layout.buildDirectory.dir("rustJni"))
        getByName("demo").apply {
            if (wifi) manifest.srcFile("src/demo/WifiManifest.xml")
            java.srcDir("../../../assets/translations/android")
            assets.srcDir("../../../target/inter")
            res.srcDir("../../../assets/icons/android")
        }
        getByName("test").java.srcDir("src/sharedTest/java")
        getByName("androidTest").java.srcDir("src/sharedTest/java")
    }

    testOptions.unitTests.isIncludeAndroidResources = true

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
}

// Use an explicit JVM search path. AGP may supply its own native test paths.
tasks.withType<Test>().configureEach {
    val nativeDir = rootProject.file("../../target/debug")
    inputs.file(nativeDir.resolve("libremoteplay_jni.so"))
    if (name == "testDemoUnitTest") {
        maxHeapSize = "2g"
        systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
    } else {
        jvmArgs("-Xcheck:jni")
    }
    doFirst { systemProperty("java.library.path", nativeDir.absolutePath) }
    testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
}

dependencies {
    add("demoImplementation", libs.compose.foundation)
    add("demoImplementation", libs.activity.compose)
    add("testDemoImplementation", libs.robolectric)
    implementation(libs.compose.runtime)
    testImplementation(libs.junit)
}

// Lock application and test classpaths. Build plugins are pinned in the catalog.
dependencyLocking {
    lockMode.set(LockMode.STRICT)
}

val lockedClasspaths = listOf("debug", "release", "debugUnitTest", "debugAndroidTest", "demo", "demoUnitTest")
    .flatMap { listOf("${it}CompileClasspath", "${it}RuntimeClasspath") }

configurations.configureEach {
    // JVM variants already receive common declarations via kotlin-stdlib.
    if (name.startsWith("demo") && name in lockedClasspaths) {
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-common")
    }
    if (name in lockedClasspaths) resolutionStrategy.activateDependencyLocking()
}

// Force every locked configuration to resolve, even when a variant is not assembled.
tasks.register("resolveClasspaths") {
    doLast {
        for (name in lockedClasspaths) {
            val graph = configurations.getByName(name).incoming.resolutionResult
            graph.allDependencies.filterIsInstance<org.gradle.api.artifacts.result.UnresolvedDependencyResult>()
                .forEach { throw it.failure }
            println("$name: ${graph.allComponents.size} components")
        }
    }
}
