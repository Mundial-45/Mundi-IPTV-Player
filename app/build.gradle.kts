plugins { id("com.android.application"); kotlin("android") }
android {
 namespace="com.mundi.iptvplayer"
 compileSdk=35
 defaultConfig {
  applicationId="com.mundi.iptvplayer"
  minSdk=26
  targetSdk=35
  versionCode=System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1
  versionName="0.1.$versionCode"
 }
 compileOptions {
  sourceCompatibility=JavaVersion.VERSION_17
  targetCompatibility=JavaVersion.VERSION_17
 }
 kotlinOptions { jvmTarget="17" }
 splits { abi {
  isEnable=true
  reset()
  include("armeabi-v7a","arm64-v8a")
  isUniversalApk=true
 } }
 if(System.getenv("KEYSTORE")!=null) {
  signingConfigs.create("stable") {
   storeFile=file(System.getenv("KEYSTORE"))
   storePassword=System.getenv("STORE_PASS")
   keyAlias=System.getenv("KEY_ALIAS")
   keyPassword=System.getenv("KEY_PASS")
  }
  buildTypes.getByName("release").signingConfig=signingConfigs.getByName("stable")
 }
}
dependencies {
 for(module in listOf("exoplayer","exoplayer-hls","exoplayer-dash","exoplayer-rtsp","ui"))
  implementation("androidx.media3:media3-$module:1.5.1")
 implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
 testImplementation("junit:junit:4.13.2")
}
