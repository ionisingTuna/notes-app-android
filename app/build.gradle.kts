import java.util.Properties

plugins { id("com.android.application") }

// Stable signing so a new APK installs as an update over the old app.
// Android only allows that when package name, signing certificate and a
// higher versionCode all match. The keystore itself must never be committed:
// point to it from keystore.properties (gitignored, see
// keystore.properties.example) or NOTES_KEYSTORE_* environment variables.
val keystoreProps = Properties().apply {
    val propsFile = rootProject.file("keystore.properties")
    if (propsFile.exists()) propsFile.inputStream().use { load(it) }
}
fun signingValue(prop: String, env: String): String? =
    System.getenv(env) ?: keystoreProps.getProperty(prop)

val signingStoreFile = signingValue("storeFile", "NOTES_KEYSTORE_FILE")
val signingStorePassword = signingValue("storePassword", "NOTES_KEYSTORE_PASSWORD")
val signingKeyAlias = signingValue("keyAlias", "NOTES_KEY_ALIAS")
val signingKeyPassword = signingValue("keyPassword", "NOTES_KEY_PASSWORD")
val hasStableSigning = listOf(
    signingStoreFile, signingStorePassword, signingKeyAlias, signingKeyPassword
).all { !it.isNullOrBlank() }

android {
    namespace = "dev.mannion.notes"
    compileSdk = 35
    defaultConfig {
        applicationId = "dev.mannion.notes"
        minSdk = 26
        targetSdk = 35
        // Bump versionCode on every APK handed out, or Android will refuse
        // to install it over an existing copy.
        versionCode = 3
        versionName = "0.2.1"
    }
    signingConfigs {
        if (hasStableSigning) {
            create("stable") {
                storeFile = file(signingStoreFile!!)
                storePassword = signingStorePassword
                keyAlias = signingKeyAlias
                keyPassword = signingKeyPassword
            }
        }
    }
    buildTypes {
        debug {
            // Same certificate for debug and release, so any build updates
            // any other. Without keystore.properties Gradle falls back to
            // the machine debug key, which will NOT update Bren's install.
            if (hasStableSigning) signingConfig = signingConfigs.getByName("stable")
        }
        release {
            if (hasStableSigning) signingConfig = signingConfigs.getByName("stable")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
