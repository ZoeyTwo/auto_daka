import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

val localProps = Properties().apply {
  val f = rootProject.file("local.properties")
  if (f.exists()) f.inputStream().use { load(it) }
}
val amapKey: String = localProps.getProperty("AMAP_KEY") ?: ""

android {
  namespace = "com.hepburn.autodaka"
  compileSdk = 37
  defaultConfig {
    applicationId = "com.hepburn.autodaka"
    minSdk = 29
    targetSdk = 37
    versionCode = 10
    versionName = "1.4.0"
    manifestPlaceholders["AMAP_KEY"] = amapKey
    manifestPlaceholders["AMAP_WEB_KEY"] = localProps.getProperty("AMAP_WEB_KEY") ?: ""
  }

  signingConfigs {
    create("release") {
      storeFile = rootProject.file(localProps.getProperty("RELEASE_STORE_FILE") ?: "keystore/auto-daka-release.jks")
      storePassword = localProps.getProperty("RELEASE_STORE_PASSWORD")
      keyAlias = localProps.getProperty("RELEASE_KEY_ALIAS")
      keyPassword = localProps.getProperty("RELEASE_KEY_PASSWORD")
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // 当前用调试密钥签 release 包：可与已安装的 debug 包覆盖安装、保留数据（方案 B）。
      // 若将来要换成正式密钥（需卸载重装、数据会清空），改为 signingConfigs.getByName("release")。
      signingConfig = signingConfigs.getByName("debug")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = false
    shaders = false
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  compilerOptions {
    jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
  }
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // AMap（3dmap 已内置定位 SDK）
  implementation(libs.amap.maps)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Navigation
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)
}
