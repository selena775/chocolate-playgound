import java.net.URI

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.apollo)
}

val graphqlUrl = providers.gradleProperty("graphqlUrl").orElse("http://10.0.2.2:5000/graphql")
val releaseGraphqlUrl = providers.gradleProperty("releaseGraphqlUrl").orElse("https://localhost/graphql")
require(URI(graphqlUrl.get()).let { it.scheme in listOf("http", "https") && it.host != null }) {
  "graphqlUrl must be an absolute HTTP or HTTPS URL"
}
require(URI(releaseGraphqlUrl.get()).let { it.scheme == "https" && it.host != null }) {
  "releaseGraphqlUrl must be an absolute HTTPS URL"
}

android {
  namespace = "com.example.chocolate"
  compileSdk = 36
  defaultConfig {
    applicationId = "com.example.chocolate"
    minSdk = 26
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  buildTypes {
    debug {
      buildConfigField("String", "GRAPHQL_URL", "\"${graphqlUrl.get()}\"")
    }
    release {
      buildConfigField("String", "GRAPHQL_URL", "\"${releaseGraphqlUrl.get()}\"")
      isMinifyEnabled = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    shaders = false
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

apollo {
  service("catalog") {
    packageName.set("com.example.chocolate.graphql")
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
  implementation(libs.apollo.runtime)
  implementation(libs.okhttp)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.okhttp.mockwebserver)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

}
