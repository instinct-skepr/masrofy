plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "me.skepr.masrofy"
    compileSdk = 37

    defaultConfig {
        applicationId = "me.skepr.masrofy"
        minSdk = 26
        targetSdk = 34
        versionCode = 16
        versionName = "2.6.0"
        resourceConfigurations += listOf("ar", "en")
    }

    // التوقيع مش في المستودع: المفاتيح وكلمات السر بتتحدد من gradle.properties
    // أو من متغيرات البيئة. من غيرهم الـrelease يتبني غير موقّع.
    val keystorePath: String? =
        (project.findProperty("MASROFY_STORE_FILE") as String?) ?: System.getenv("MASROFY_STORE_FILE")
    val hasSigning = keystorePath != null

    signingConfigs {
        if (hasSigning) {
            create("release") {
                storeFile = file(keystorePath!!)
                storePassword = (project.findProperty("MASROFY_STORE_PASSWORD") as String?)
                    ?: System.getenv("MASROFY_STORE_PASSWORD")
                keyAlias = (project.findProperty("MASROFY_KEY_ALIAS") as String?)
                    ?: System.getenv("MASROFY_KEY_ALIAS")
                keyPassword = (project.findProperty("MASROFY_KEY_PASSWORD") as String?)
                    ?: System.getenv("MASROFY_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (hasSigning) signingConfigs.getByName("release") else null
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
                "DebugProbesKt.bin",
                "kotlin-tooling-metadata.json"
            )
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.6")
    implementation("androidx.savedstate:savedstate-ktx:1.2.1")
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3:1.5.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
