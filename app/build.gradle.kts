import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.khcloudfile.kdrive"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.khcloudfile.kdrive"
    minSdk = 26
    targetSdk = 36
    versionCode = 7
    versionName = "1.6"

    val targetAbi = project.findProperty("kdrive.abi")?.toString()?.trim().orEmpty()
    ndk {
      if (targetAbi.isNotEmpty()) {
        abiFilters += targetAbi
      } else {
        abiFilters += listOf("arm64-v8a", "armeabi-v7a")
      }
    }

    val tgMask = intArrayOf(
      0x5A, 0x3C, 0x91, 0x4E, 0x77, 0x2B, 0xD4, 0x19,
      0x83, 0x6F, 0xA2, 0x05, 0xE1, 0x48, 0xC6, 0x33
    )
    fun xorHexEncode(plain: String): String {
      if (plain.isEmpty()) return ""
      val bytes = plain.toByteArray(Charsets.UTF_8)
      val sb = StringBuilder(bytes.size * 2)
      for (i in bytes.indices) {
        val xored = (bytes[i].toInt() and 0xFF) xor (tgMask[i % tgMask.size] and 0xFF)
        sb.append("%02x".format(xored))
      }
      return sb.toString()
    }
    val envProps = mutableMapOf<String, String>()
    listOf(rootProject.file(".env"), project.file(".env")).forEach { f ->
      if (f.exists()) {
        f.readLines().forEach { rawLine ->
          val line = rawLine.trim()
          if (line.isNotEmpty() && !line.startsWith("#") && "=" in line) {
            val idx = line.indexOf('=')
            val k = line.substring(0, idx).trim()
            val v = line.substring(idx + 1).trim().trim('"').trim('\'')
            if (v.isNotEmpty()) envProps[k] = v
          }
        }
      }
    }
    val rawTgId = System.getenv("TELEGRAM_API_ID")?.trim().orEmpty()
      .ifEmpty { envProps["TELEGRAM_API_ID"].orEmpty() }
    val rawTgHash = System.getenv("TELEGRAM_API_HASH")?.trim().orEmpty()
      .ifEmpty { envProps["TELEGRAM_API_HASH"].orEmpty() }
    val hasDirectEnv = (rawTgId.toIntOrNull() ?: 0) > 0 &&
      rawTgHash.length >= 16 &&
      rawTgHash != "YOUR_TELEGRAM_API_HASH"

    var obfId = if (hasDirectEnv) xorHexEncode(rawTgId) else ""
    var obfHash = if (hasDirectEnv) xorHexEncode(rawTgHash) else ""
    if (obfId.isEmpty() || obfHash.isEmpty()) {
      val existingBuildConfig = layout.buildDirectory
        .file("generated/source/buildConfig/debug/com/khcloudfile/kdrive/BuildConfig.java")
        .get()
        .asFile
      if (existingBuildConfig.exists()) {
        val text = existingBuildConfig.readText()
        if (obfId.isEmpty()) {
          obfId = Regex("""TG_ID_OBF\s*=\s*"([0-9a-fA-F]+)" """)
            .find(text.replace("\";", "\" ;"))?.groupValues?.getOrNull(1).orEmpty()
          if (obfId.isEmpty()) {
            val plainId = Regex("""TELEGRAM_API_ID\s*=\s*"([0-9]+)" """)
              .find(text.replace("\";", "\" ;"))?.groupValues?.getOrNull(1).orEmpty()
            if ((plainId.toIntOrNull() ?: 0) > 0) obfId = xorHexEncode(plainId)
          }
        }
        if (obfHash.isEmpty()) {
          obfHash = Regex("""TG_HASH_OBF\s*=\s*"([0-9a-fA-F]+)" """)
            .find(text.replace("\";", "\" ;"))?.groupValues?.getOrNull(1).orEmpty()
          if (obfHash.isEmpty()) {
            val plainHash = Regex("""TELEGRAM_API_HASH\s*=\s*"([^"]+)" """)
              .find(text.replace("\";", "\" ;"))?.groupValues?.getOrNull(1).orEmpty()
            if (plainHash.length >= 16 && plainHash != "YOUR_TELEGRAM_API_HASH") {
              obfHash = xorHexEncode(plainHash)
            }
          }
        }
      }
    }
    buildConfigField("String", "TG_ID_OBF", "\"$obfId\"")
    buildConfigField("String", "TG_HASH_OBF", "\"$obfHash\"")

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
  packaging {
    jniLibs {
      useLegacyPackaging = true
    }
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
  ignoreList.add("TELEGRAM_API_ID")
  ignoreList.add("TELEGRAM_API_HASH")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// ---------------------------------------------------------------------------
// CloudStream 3 runtime
//
// app/libs/cloudstream3.jar is the real CloudStream core (compiled against the
// desktop/JVM target). Extensions are .cs3 DEX archives loaded at runtime with
// a PathClassLoader; they link against these classes. A few classes in the jar
// are desktop-only landmines in an Android app and are replaced by host
// shadows in app/src/main/java/com/lagradost/cloudstream3:
//   * WebViewResolver / CloudflareKiller — JVM no-op stubs, replaced by real
//     Android WebView implementations.
//   * CloudStreamApp — implements Coil 3, which this app does not ship; the
//     shadow provides the context + persisted key/value store plugins use.
//   * MainActivity — CloudStream's own screen; the shadow forwards to KDrive.
//   * plugins/Plugin — newer extensions read the Compose `$stable` field.
// The R classes of the jar are dropped so they cannot collide with this app's.
val cloudstreamRawJar = file("libs/cloudstream3.jar")
val cloudstreamCleanJar = tasks.register<org.gradle.api.tasks.bundling.Jar>("cloudstreamJarClean") {
  archiveFileName.set("cloudstream3-clean.jar")
  destinationDirectory.set(layout.buildDirectory.dir("intermediates/cloudstream-clean"))
  from(zipTree(cloudstreamRawJar)) {
    exclude { element ->
      val path = element.path
      val name = path.substringAfterLast('/')
      val isRClass = name == "R.class" || (name.startsWith("R$") && name.endsWith(".class"))
      val isCloudStreamR = path == "com/lagradost/cloudstream3/R.class" ||
        (path.startsWith("com/lagradost/cloudstream3/R$") && name.endsWith(".class"))
      isRClass && !isCloudStreamR
    }
    exclude("com/lagradost/cloudstream3/network/WebViewResolver*.class")
    exclude("com/lagradost/cloudstream3/network/CloudflareKiller*.class")
    exclude("com/lagradost/cloudstream3/CloudStreamApp*.class")
    exclude("com/lagradost/cloudstream3/MainActivity.class")
    exclude("com/lagradost/cloudstream3/MainActivity\$*.class")
    exclude("com/lagradost/cloudstream3/databinding/ToastBinding.class")
    exclude("com/lagradost/cloudstream3/plugins/Plugin.class")
  }
  duplicatesStrategy = org.gradle.api.file.DuplicatesStrategy.EXCLUDE
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(files(cloudstreamCleanJar))
  implementation(files("libs/quickjs-kt-android-1.0.5-nuvio.aar"))
  // CloudStream extension runtime dependencies (the jar is compiled against
  // these, extensions expect them in the host, and none are bundled).
  implementation("androidx.appcompat:appcompat:1.7.0")
  implementation("com.google.android.material:material:1.12.0")
  implementation("androidx.preference:preference-ktx:1.2.1")
  implementation("com.google.code.gson:gson:2.11.0")
  implementation("org.jsoup:jsoup:1.22.2")
  implementation("com.github.Blatzar:NiceHttp:0.4.18")
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.exoplayer.hls)
  implementation(libs.androidx.media3.ui)
  implementation(libs.androidx.media3.session)
  implementation(libs.nanohttpd)
  implementation(libs.androidx.biometric)
  implementation(libs.androidx.security.crypto)
  implementation(libs.tdlib.android.core)
  implementation(libs.androidx.emoji2.emojipicker)
  // implementation(libs.tdlib.android.ktx)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
