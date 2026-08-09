import com.android.build.api.artifact.SingleArtifact
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services)
}

/**
 * Release signing is read from `keystore.properties`, which is gitignored (see
 * `keystore.properties.template`). When the file is absent — fresh checkout, CI, or anyone who
 * only builds debug — the release variant is simply left unsigned rather than failing the build.
 */
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use(::load)
}

android {
    namespace = "com.nova.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.nova.app"
        minSdk = 36
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        if (keystoreProperties.isNotEmpty()) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Left unminified deliberately: R8 costs ~40s a build and breaks line numbers, which
            // is the wrong trade for the edit-run loop. The cost is a ~75 MB APK, almost all of
            // it unused Material icons — see the `sideload` variant below.
        }

        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }

        /**
         * A small, installable build for sideloading onto a real device.
         *
         * `release` cannot serve this purpose: unsigned without a keystore, and even signed with
         * one it attests via Play Integrity, which rejects anything not distributed through Play
         * — so the AI features would fail on a manually copied APK. `sideload` is therefore
         * minified like release but signed with the debug key and using the debug App Check
         * provider, so it behaves like the real thing at a twentieth of the size.
         *
         * Not for distribution. Register this install's App Check debug token to use AI.
         */
        create("sideload") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
        }
    }

    // The sideload variant reuses debug's App Check provider rather than duplicating the file.
    sourceSets.getByName("sideload") {
        kotlin.srcDir("src/debug/kotlin")
    }

    buildFeatures {
        compose = true
        // NovaApplication branches on BuildConfig.DEBUG to pick an App Check provider.
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ai"))
    implementation(project(":core:reminders"))
    implementation(project(":feature:tasks"))
    implementation(project(":feature:calendar"))
    implementation(project(":feature:settings"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.serialization.json)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.foundation)

    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.appcheck.playintegrity)
    // Play Integrity cannot attest an emulator or an unsigned debug build, so debug builds get
    // the debug provider instead (§6.4 still requires Play Integrity for anything shipped).
    debugImplementation(libs.firebase.appcheck.debug)
    "sideloadImplementation"(libs.firebase.appcheck.debug)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
}

/**
 * Stages shareable APKs in a root-level `dist/` directory (gitignored) so there is one
 * predictable place to grab an installable from.
 *
 * Only `sideload` and `release` are staged. The debug APK is deliberately excluded: it is ~75 MB
 * because R8 is off, so nearly all of `material-icons-extended` ships, and putting it here
 * alongside a 5 MB build only invites installing the wrong one.
 */
val distDir = rootProject.layout.projectDirectory.dir("dist")
val distributableVariants = setOf("sideload", "release")

androidComponents.onVariants { variant ->
    if (variant.name !in distributableVariants) return@onVariants

    val variantName = variant.name.replaceFirstChar(Char::uppercase)
    val copyTask = tasks.register<Copy>("copy${variantName}ApkToDist") {
        group = "distribution"
        description = "Copies the ${variant.name} APK into dist/ for manual installation."
        from(variant.artifacts.get(SingleArtifact.APK)) {
            include("*.apk")
        }
        into(distDir)
        rename { "nova-${android.defaultConfig.versionName}-${variant.name}.apk" }
    }
    tasks.matching { it.name == "assemble$variantName" }.configureEach {
        finalizedBy(copyTask)
    }
}
