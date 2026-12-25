plugins { id("com.android.application"); kotlin("android") }
android {
 namespace="com.mundi.iptvplayer"
 compileSdk=35
 val lite=project.hasProperty("lite")
 buildFeatures { buildConfig=true }
 if(lite)packaging.jniLibs.excludes.addAll(listOf("**/libvlc*.so","**/libc++_shared.so"))
 defaultConfig {
  buildConfigField("boolean","LITE",lite.toString())
  applicationId="com.mundi.iptvplayer"
  minSdk=26
  testInstrumentationRunner="androidx.test.runner.AndroidJUnitRunner"
  targetSdk=35
  versionCode=System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 35
  versionName="0.1.$versionCode"
 }
 compileOptions {
  sourceCompatibility=JavaVersion.VERSION_17
  targetCompatibility=JavaVersion.VERSION_17
 }
 kotlinOptions { jvmTarget="17" }
 splits { abi {
  isEnable= !project.hasProperty("deviceTest")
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
 implementation("com.google.zxing:core:3.5.3")
 implementation("com.journeyapps:zxing-android-embedded:4.3.0"){exclude(group="com.google.zxing",module="core")}
 implementation("org.videolan.android:libvlc-all:3.6.5")
 implementation("org.jellyfin.media3:media3-ffmpeg-decoder:1.5.0+1")
 implementation("com.squareup.okhttp3:okhttp:4.12.0")
 implementation("com.google.code.gson:gson:2.11.0")
 for(module in listOf("exoplayer","exoplayer-hls","exoplayer-dash","exoplayer-rtsp","datasource-rtmp","datasource-okhttp","exoplayer-smoothstreaming","ui"))
  implementation("androidx.media3:media3-$module:1.5.1")
 implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
 androidTestImplementation("androidx.test:runner:1.6.2")
 androidTestImplementation("androidx.test:core:1.6.1")
 testImplementation("junit:junit:4.13.2")
}
