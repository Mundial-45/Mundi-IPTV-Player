plugins { id("com.android.application"); kotlin("android") }

val dropX86=if(project.hasProperty("deviceTest")) "0" else "1"
val nextlibAar by configurations.creating { isTransitive=false }
val mpvAar by configurations.creating { isTransitive=false }
val prepareNextlib by tasks.registering {
 val aars=nextlibAar
 val outDir=layout.buildDirectory.dir("generated/nextlib")
 inputs.files(aars)
 inputs.property("dropX86", dropX86)
 outputs.dir(outDir)
 doLast {
  val dest=outDir.get().asFile
  val aar=aars.files.first{it.extension=="aar"}
  val script=rootProject.file("scripts/rename_nextlib_ffmpeg.py")
  project.exec {
   commandLine("python3", script.absolutePath, aar.absolutePath, dest.absolutePath, dropX86)
  }
 }
}
val prepareMpv by tasks.registering {
 val aars=mpvAar
 val outDir=layout.buildDirectory.dir("generated/mpv")
 inputs.files(aars)
 inputs.property("dropX86", dropX86)
 outputs.dir(outDir)
 doLast {
  val dest=outDir.get().asFile
  val aar=aars.files.first{it.extension=="aar"}
  val script=rootProject.file("scripts/prepare_mpv_natives.py")
  project.exec {
   commandLine("python3", script.absolutePath, aar.absolutePath, dest.absolutePath, dropX86)
  }
 }
}

android {
 namespace="com.mundi.iptvplayer"
 compileSdk=35
 val lite=project.hasProperty("lite")
 val deviceTest=project.hasProperty("deviceTest")
 buildFeatures { buildConfig=true; aidl=true }
  packaging {
  jniLibs {
   // strongSwan JNI_OnLoad dlopens libstrongswan.so by name; extracted libs make that reliable.
   useLegacyPackaging=true
   if(!deviceTest) excludes.addAll(listOf("**/x86/**","**/x86_64/**","lib/x86/**","lib/x86_64/**"))
   if(lite) excludes.addAll(listOf(
    "**/libvlc*.so","**/libc++_shared.so","**/libmpv_shared.so",
    "**/libmpv.so","**/libplayer.so",
    "**/libavcodec.so","**/libavdevice.so","**/libavfilter.so","**/libavformat.so","**/libavutil.so",
    "**/libswresample.so","**/libswscale.so","**/libpostproc.so"
   ))
  }
 }
 defaultConfig {
  buildConfigField("boolean","LITE",lite.toString())
  buildConfigField("boolean","TCL",project.hasProperty("tcl").toString())
  applicationId="com.mundi.iptvplayer"
  minSdk=26
  testInstrumentationRunner="androidx.test.runner.AndroidJUnitRunner"
  targetSdk=35
  versionCode=137
  versionName="0.1.137"
 }
 compileOptions {
  sourceCompatibility=JavaVersion.VERSION_17
  targetCompatibility=JavaVersion.VERSION_17
  isCoreLibraryDesugaringEnabled=true
 }
 kotlinOptions { jvmTarget="17" }
 splits { abi {
  isEnable= !deviceTest
  reset()
  include("armeabi-v7a","arm64-v8a")
  isUniversalApk=true
 } }
 sourceSets.getByName("main") {
  jniLibs.srcDir(layout.buildDirectory.dir("generated/nextlib/jni"))
  jniLibs.srcDir(layout.buildDirectory.dir("generated/mpv/jni"))
 }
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
 nextlibAar("com.github.anilbeesetti.nextlib:nextlib-media3ext:v0.8.4")
 mpvAar("dev.jdtech.mpv:libmpv:0.5.1")
 implementation(files(layout.buildDirectory.file("generated/nextlib/classes.jar")).builtBy(prepareNextlib))
 implementation(files(layout.buildDirectory.file("generated/mpv/classes.jar")).builtBy(prepareMpv))
 implementation("org.videolan.android:libvlc-all:3.6.5")
 implementation("com.google.zxing:core:3.5.3")
 implementation("com.journeyapps:zxing-android-embedded:4.3.0"){exclude(group="com.google.zxing",module="core")}
 implementation("com.squareup.okhttp3:okhttp:4.12.0")
 implementation("com.google.code.gson:gson:2.11.0")
 implementation("com.wireguard.android:tunnel:1.0.20230706")
 implementation("commons-net:commons-net:3.11.1")
 coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.0.4")
 implementation("androidx.core:core:1.9.0")
 for(module in listOf("exoplayer","exoplayer-hls","exoplayer-dash","exoplayer-rtsp","datasource-rtmp","datasource-okhttp","exoplayer-smoothstreaming","ui"))
  implementation("androidx.media3:media3-$module:1.5.1")
 implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
 androidTestImplementation("androidx.test:runner:1.6.2")
 androidTestImplementation("androidx.test:core:1.6.1")
 testImplementation("junit:junit:4.13.2")
}
tasks.named("preBuild").configure { dependsOn(prepareNextlib, prepareMpv) }

val spainLogos by tasks.registering(Exec::class) {
 inputs.dir(rootProject.file("Logos"))
 inputs.file(rootProject.file("scripts/spain_logos.py"))
 outputs.dir(layout.buildDirectory.dir("generated/spainLogos"))
 commandLine("python3",rootProject.file("scripts/spain_logos.py").absolutePath)
}
android.sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/spainLogos"))
tasks.named("preBuild").configure { dependsOn(spainLogos) }
