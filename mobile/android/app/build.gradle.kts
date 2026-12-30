import java.util.Base64

plugins {
    id("com.android.application")
    // The Flutter Gradle Plugin must be applied after the Android and Kotlin Gradle plugins.
    id("dev.flutter.flutter-gradle-plugin")
}

/** Application de démonstration publiée par Google : sans identifiant dans le manifeste, AdMob arrête l'application au démarrage. */
val adMobDemoAppId = "ca-app-pub-3940256099942544~3347511713"

/** Valeurs de `--dart-define`, que Flutter transmet encodées. */
val dartDefines =
    (findProperty("dart-defines") as String?).orEmpty().split(",").filter(String::isNotEmpty).associate {
        val define = String(Base64.getDecoder().decode(it))
        define.substringBefore("=") to define.substringAfter("=")
    }
val adMobAppId = dartDefines["JOBKIBAR_ADMOB_APP_ID"].orEmpty()
val adMobUnitId = dartDefines["JOBKIBAR_ADMOB_UNIT_ID"].orEmpty()
if (adMobAppId.isNotEmpty() || adMobUnitId.isNotEmpty()) {
    require(Regex("ca-app-pub-\\d{16}~\\d{10}").matches(adMobAppId)) {
        "JOBKIBAR_ADMOB_APP_ID absent ou invalide : ca-app-pub-0000000000000000~0000000000 attendu"
    }
    require(Regex("ca-app-pub-\\d{16}/\\d{10}").matches(adMobUnitId)) {
        "JOBKIBAR_ADMOB_UNIT_ID absent ou invalide : ca-app-pub-0000000000000000/0000000000 attendu"
    }
}

android {
    namespace = "bf.jobkibar.app"
    compileSdk = flutter.compileSdkVersion
    ndkVersion = flutter.ndkVersion

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        // Identifiant définitif dès la première publication sur Google Play.
        applicationId = "bf.jobkibar.app"
        minSdk = flutter.minSdkVersion
        targetSdk = flutter.targetSdkVersion
        versionCode = flutter.versionCode
        versionName = flutter.versionName
        // Les versions d'essai gardent toujours l'identifiant de démonstration.
        manifestPlaceholders["adMobAppId"] = adMobDemoAppId
    }

    buildTypes {
        release {
            if (adMobAppId.isNotEmpty()) manifestPlaceholders["adMobAppId"] = adMobAppId
            // Clé de test : suffisante pour essayer un APK, refusée par Google Play.
            // La clé de publication sera ajoutée avec le compte Google Play, hors de Git.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

flutter {
    source = "../.."
}
