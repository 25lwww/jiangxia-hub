import java.util.Properties

plugins {
    id("com.android.application") version "8.7.3"
    kotlin("android") version "2.0.21"
    kotlin("plugin.compose") version "2.0.21"
    kotlin("plugin.serialization") version "2.0.21"
}
val localProps = Properties()
rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { localProps.load(it) }
fun wyProp(key:String):String = localProps.getProperty(key)?.trim()?.replace("\\","\\\\")?.replace("\"","\\\"") ?: ""
android {
    namespace = "edu.fjjxu.hub"
    compileSdk = 35
    defaultConfig {
        applicationId = "edu.fjjxu.hub"
        minSdk = 26
        targetSdk = 35
        versionCode = 36
        versionName = "0.3.5"
        buildConfigField("String","WEIYAN_BASE_URL","\"${wyProp("weiyan.baseUrl")}\"")
        buildConfigField("String","WEIYAN_APITOKEN","\"${wyProp("weiyan.apitoken")}\"")
        buildConfigField("String","WEIYAN_APPKEY","\"${wyProp("weiyan.appkey")}\"")
        buildConfigField("String","WEIYAN_ANNOUNCE_ID","\"${wyProp("weiyan.id.announce")}\"")
        buildConfigField("String","WEIYAN_UPDATE_ID","\"${wyProp("weiyan.id.update")}\"")
        buildConfigField("String","WEIYAN_VAR_ID","\"${wyProp("weiyan.id.var")}\"")
        buildConfigField("String","WEIYAN_ENCRYPTION","\"${wyProp("weiyan.encryption")}\"")
        buildConfigField("String","WEIYAN_APPID","\"${wyProp("weiyan.appid")}\"")
        buildConfigField("String","WEIYAN_SUCCESS_CODE","\"${wyProp("weiyan.successcode")}\"")
    }
    signingConfigs {
        create("hub") {
            storeFile = rootProject.file("keystore/jiangxia-hub.jks")
            storePassword = "jiangxiahub"
            keyAlias = "jiangxia"
            keyPassword = "jiangxiahub"
        }
    }
    buildTypes {
        getByName("debug") { signingConfig = signingConfigs.getByName("hub") }
        getByName("release") { signingConfig = signingConfigs.getByName("hub") }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    testImplementation("junit:junit:4.13.2")
}
