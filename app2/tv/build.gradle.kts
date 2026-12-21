plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.bilalgnd.saracapptv"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.bilalgnd.saracapptv"
        minSdk = 21
        targetSdk = 35
        versionCode = 800002
        versionName = "8.0.2"
    }

    signingConfigs {
        getByName("debug") {
            enableV1Signing = true
            enableV2Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    kotlinOptions {
        jvmTarget = "1.8"
    }

    androidResources {
        ignoreAssetsPattern = "!.svn:!.git:!.ds_store:!*.scc:.*:<dir>_*:!CVS:!thumbs.db:!picasa.ini:!*~:!desktop.ini:!*.ini"
    }

    packaging {
        resources {
            excludes += "**/desktop.ini"
            excludes += "desktop.ini"
        }
    }
}

tasks.matching {
    it.name.contains("merge", ignoreCase = true) ||
        it.name.contains("package", ignoreCase = true) ||
        it.name.contains("process", ignoreCase = true) ||
        it.name.contains("compile", ignoreCase = true)
}.configureEach {
    doFirst {
        fileTree(layout.buildDirectory).matching {
            include("**/desktop.ini")
            include("desktop.ini")
        }.forEach { it.delete() }
        fileTree(project.file("src")).matching {
            include("**/desktop.ini")
            include("desktop.ini")
        }.forEach { it.delete() }
    }
}

dependencies {
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.core:core:1.15.0")
}
