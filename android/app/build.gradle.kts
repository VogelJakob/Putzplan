plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Die Web-App (index.html im Repo-Root) ist die einzige Quelle der Wahrheit.
// Sie wird beim Build in die App-Assets kopiert und von der WebView geladen.
val webAssetsDir = layout.buildDirectory.dir("generated/webAssets")

val copyWebAssets by tasks.registering(Copy::class) {
    from(rootProject.projectDir.parentFile.resolve("index.html"))
    into(webAssetsDir)
}

android {
    namespace = "io.github.vogeljakob.putzplan"
    compileSdk = 36

    defaultConfig {
        // Auf Google Play unveränderlich – vor dem ersten Upload prüfen!
        applicationId = "io.github.vogeljakob.putzplan"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        // Nur aktiv, wenn ein Keystore per Umgebungsvariablen bereitsteht
        // (lokal oder als GitHub-Secrets in CI, siehe README).
        if (System.getenv("KEYSTORE_FILE") != null) {
            create("release") {
                storeFile = file(System.getenv("KEYSTORE_FILE")!!)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    // Über den Task-Provider registriert, damit Gradle die Abhängigkeit
    // auf copyWebAssets automatisch kennt.
    sourceSets["main"].assets.srcDir(copyWebAssets.map { it.destinationDir })

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    lint {
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.webkit:webkit:1.14.0")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
}
