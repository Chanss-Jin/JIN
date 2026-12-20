plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.chanssjin.apptechstamp"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.chanssjin.apptechstamp"
        minSdk = 26
        targetSdk = 34
        versionCode = 4
        versionName = "1.0.3"
    }

    signingConfigs {
        getByName("debug") {
            // CI에서 복원한 고정 서명키(~/.android/debug.keystore)를 명시적으로 사용한다.
            // AGP는 XDG_CONFIG_HOME(~/.config)을 우선하므로 기본 위치 추론 대신 직접 경로를 지정한다.
            val fixedKeystore = file("${System.getProperty("user.home")}/.android/debug.keystore")
            if (fixedKeystore.exists()) {
                storeFile = fixedKeystore
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // 의존성 없음: Android 프레임워크 API만 사용해 빌드를 단순하고 안정적으로 유지한다.
}
