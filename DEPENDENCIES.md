# Dependencias directas y herramientas

| Componente | Versión | Licencia y origen |
| --- | --- | --- |
| Kotlin, stdlib y plugin Android | 2.0.21 | [Apache 2.0](https://github.com/JetBrains/kotlin/blob/master/license/LICENSE.txt) |
| kotlinx-coroutines-android | 1.9.0 | [Apache 2.0](https://github.com/Kotlin/kotlinx.coroutines/blob/master/LICENSE.txt) |
| Media3 exoplayer, exoplayer-hls, exoplayer-dash, exoplayer-rtsp, datasource-rtmp, ui | 1.5.1 | [Apache 2.0](https://github.com/androidx/media/blob/release/LICENSE) |
| LibVLC Android | 3.6.5 | [VideoLAN](https://code.videolan.org/videolan/libvlcjni) · [LGPL 2.1](app/src/main/assets/licenses/LibVLC-LGPL-2.1.txt) |
| NextLib Media3 FFmpeg | v0.8.4 (`com.github.anilbeesetti.nextlib:nextlib-media3ext`) | [GPLv3](https://github.com/anilbeesetti/nextlib) · JitPack. Compilado contra Media3 1.5.1. Las versiones Maven Central `io.github.anilbeesetti:nextlib-media3ext` empiezan en Media3 1.7.1. |
| strongSwan | 6.2.0 (`libstrongswan`, `libcharon`, `libipsec`, `libandroidbridge`) | [GPLv2 or later](https://download.strongswan.org/strongswan-6.2.0.tar.bz2). Cliente IKEv2 dentro de Mundi. El tarball no incluye el frontend Android; `scripts/build_ikev2_natives.sh` toma `src/frontends/android` de la etiqueta 6.2.0, compila con `ndk-build` (`MONOLITHIC`, constructores estáticos de plugins, OpenSSL 3.4.1 estático) para `armeabi-v7a` y `arm64-v8a`, sin BYOD. Plugins: android-log, socket-default, openssl, nonce, pkcs1, pem, x509, xcbc, kdf, revocation, eap-identity, eap-mschapv2, eap-md5, eap-gtc, eap-tls. Full y Lite. |
| OpenSSL | 3.4.1 (`libcrypto` enlazado en `libstrongswan`) | [Apache 2.0](https://www.openssl.org/source/license.html). Solo el archivo estático usado por strongSwan. |
| libmpv Android | 0.5.1 (`dev.jdtech.mpv:libmpv`) | [MIT](https://github.com/jarnedemeulemeester/libmpv-android) el envoltorio; libmpv/FFmpeg bajo GPL. minSdk 26, `armeabi-v7a` y `arm64-v8a`. Compatible con compileSdk 35. Las versiones 1.0.0 y 1.1.0 piden compileSdk 36. Solo edición completa. |
| RTMP Client | 3.2.0 | [Ant Media](https://github.com/ant-media/Librtmp-Client-for-Android) · Apache 2.0 según el POM |
| Gson streaming | 2.11.0 | [Apache 2.0](https://github.com/google/gson/blob/main/LICENSE) |
| JUnit para pruebas | 4.13.2 | [EPL 1.0](https://github.com/junit-team/junit4/blob/main/LICENSE-junit.txt) |
| AndroidX Test runner y core | 1.6.2 y 1.6.1 | [Apache 2.0](https://github.com/android/android-test) |
| Gradle y Wrapper | 8.9 | [Apache 2.0](https://github.com/gradle/gradle/blob/v8.9.0/LICENSE) |
| Android Gradle Plugin | 8.7.3 | [Apache 2.0](https://android.googlesource.com/platform/tools/base/) |

El SDK de Android requiere aceptar los [términos de Google](https://developer.android.com/studio/terms). SQLite, Android Keystore, codecs y vistas son servicios del sistema. El banner usa texto rasterizado con DejaVu Sans Bold. [Licencia de DejaVu](https://dejavu-fonts.github.io/License.html). No se redistribuye la fuente.

Para conocer las versiones transitivas resueltas ejecuta `./gradlew :app:dependencies --configuration debugRuntimeClasspath`. Los flujos de CI utilizan actions/checkout, actions/setup-java, gradle/actions/setup-gradle, actions/upload-artifact y reactivecircus/android-emulator-runner. No se incluyen en el APK.

## Inventario resuelto por Gradle en debugRuntimeClasspath

Licencias declaradas en los POM de la compilación.

| Artefacto | Versión | Licencia declarada |
|---|---|---|
| androidx.annotation:annotation | 1.6.0 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.annotation:annotation-experimental | 1.3.1 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.annotation:annotation-jvm | 1.6.0 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.arch.core:core-common | 2.1.0 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.arch.core:core-runtime | 2.1.0 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.collection:collection | 1.2.0 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.concurrent:concurrent-futures | 1.0.0 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.core:core | 1.9.0 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.core:core-ktx | 1.9.0 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.customview:customview | 1.0.0 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.customview:customview-poolingcontainer | 1.0.0 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.exifinterface:exifinterface | 1.3.6 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.lifecycle:lifecycle-common | 2.3.1 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.lifecycle:lifecycle-runtime | 2.3.1 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.media:media | 1.7.0 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.media3:media3-common | 1.5.1 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.media3:media3-container | 1.5.1 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.media3:media3-database | 1.5.1 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.media3:media3-datasource | 1.5.1 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.media3:media3-decoder | 1.5.1 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.media3:media3-exoplayer | 1.5.1 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.media3:media3-exoplayer-dash | 1.5.1 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.media3:media3-exoplayer-hls | 1.5.1 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.media3:media3-exoplayer-rtsp | 1.5.1 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.media3:media3-extractor | 1.5.1 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.media3:media3-ui | 1.5.1 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.recyclerview:recyclerview | 1.3.0 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| androidx.versionedparcelable:versionedparcelable | 1.1.1 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| com.google.code.gson:gson | 2.11.0 | [Apache-2.0](https://www.apache.org/licenses/LICENSE-2.0.txt) |
| com.google.errorprone:error_prone_annotations | 2.27.0 | [Apache 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| com.google.guava:failureaccess | 1.0.2 | [Apache 2.0 de Guava](https://github.com/google/guava/blob/master/COPYING) |
| com.google.guava:guava | 33.3.1-android | [Apache 2.0 de Guava](https://github.com/google/guava/blob/master/COPYING) |
| com.google.guava:listenablefuture | 9999.0-empty-to-avoid-conflict-with-guava | [Apache 2.0 de Guava](https://github.com/google/guava/blob/master/COPYING) |
| org.jetbrains:annotations | 23.0.0 | [The Apache Software License, Version 2.0](https://www.apache.org/licenses/LICENSE-2.0.txt) |
| org.jetbrains.kotlin:kotlin-bom | 1.8.0 | [The Apache Software License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| org.jetbrains.kotlin:kotlin-stdlib | 2.0.21 | [The Apache License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0.txt) |
| org.jetbrains.kotlinx:kotlinx-coroutines-android | 1.9.0 | [The Apache Software License, Version 2.0](https://www.apache.org/licenses/LICENSE-2.0.txt) |
| org.jetbrains.kotlinx:kotlinx-coroutines-bom | 1.9.0 | [The Apache Software License, Version 2.0](https://www.apache.org/licenses/LICENSE-2.0.txt) |
| org.jetbrains.kotlinx:kotlinx-coroutines-core | 1.9.0 | [The Apache Software License, Version 2.0](https://www.apache.org/licenses/LICENSE-2.0.txt) |
| org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm | 1.9.0 | [The Apache Software License, Version 2.0](https://www.apache.org/licenses/LICENSE-2.0.txt) |

## 0.1.24

El código de Mundi IPTV Player se distribuye bajo [GPLv3](LICENSE). Las bibliotecas conservan sus licencias respectivas. Las fuentes correspondientes al código distribuido se encuentran en la etiqueta de esta versión, con los scripts de compilación y los siguientes proyectos externos.

- [NextLib media3ext v0.8.4](https://github.com/anilbeesetti/nextlib/tree/v0.8.4), GPLv3. JitPack `com.github.anilbeesetti.nextlib:nextlib-media3ext:v0.8.4`. Es la única extensión FFmpeg de Media3 desde 0.1.43. El script `scripts/rename_nextlib_ffmpeg.py` renombra sus `.so` de FFmpeg 6.0 (`libnxcodec.so`, `libnlutil.so`, `libnlresample.so`, `libnxscale.so`) para no sustituir las de libmpv (FFmpeg n8.1). El APK no incluye `libffmpegJNI.so`.
- [LibVLC 3.6.5](https://code.videolan.org/videolan/libvlc-android), Maven Central `org.videolan.android:libvlc-all:3.6.5`. Full empaqueta el AAR original, incluidos `libvlc.so`, `libvlcjni.so` y su `libc++_shared.so`. Lite excluye esas `.so`.
- [libmpv-android 0.5.1](https://github.com/jarnedemeulemeester/libmpv-android), Maven Central `dev.jdtech.mpv:libmpv:0.5.1`. El AAR declara MIT; los binarios nativos de mpv/FFmpeg son GPL. Se elige 0.5.1 porque 1.0.0 exige compileSdk 36 y el proyecto conserva compileSdk 35. Lite excluye `libmpv.so`, `libplayer.so`, `libmpv_shared.so` y las `.so` FFmpeg de MPV. El script `scripts/prepare_mpv_natives.py` renombra el `libc++_shared.so` de libmpv a `libmpv_shared.so` y actualiza SONAME y DT_NEEDED para que MPV no sustituya el runtime de LibVLC. En `armeabi-v7a` el libc++ de LibVLC 3.6.5 no exporta `to_chars`, que `libmpv.so` necesita.
- [OkHttp 4.12.0](https://github.com/square/okhttp/tree/parent-4.12.0) bajo Apache 2.0 y [Media3 datasource-okhttp y exoplayer-smoothstreaming 1.5.1](https://github.com/androidx/media/tree/1.5.1) bajo Apache 2.0.

- [strongSwan 6.2.0](https://github.com/strongswan/strongswan/tree/6.2.0), GPLv2 or later. Bibliotecas nativas IKEv2 y las clases JNI `NetworkManager`, `Scheduler` y `SimpleFetcher`. Licencia en `app/src/main/assets/licenses/strongSwan-COPYING.txt`.
- Raíces públicas FastVPN en `app/src/main/assets/ikev2-cas/`. Solo certificados públicos, descargados de [certs.godaddy.com/repository](https://certs.godaddy.com/repository). Huellas SHA-256 comprobadas también en CCADB, crt.sh y, cuando el almacén las incluye, en el bundle Mozilla/curl y en Android 14 AOSP:
  - GoDaddy TLS Root CA - R1 · `25CF3DA8E9B97ADDBF92543C2B82527C8A4E2CFF2062A6483040D4B64ACE719F` · [gd_tls_root-r1.crt.pem](https://certs.godaddy.com/repository/gd_tls_root-r1.crt.pem) · [crt.sh](https://crt.sh/?q=25CF3DA8E9B97ADDBF92543C2B82527C8A4E2CFF2062A6483040D4B64ACE719F). CCADB: Microsoft incluido; Mozilla, Apple y Chrome aún no. Ausente del almacén Android 14 AOSP y del bundle curl.se.
  - Go Daddy Root Certificate Authority - G2 · `45140B3247EB9CC8C5B4F0D7B53091F73292089E6E5A63E2749DD3ACA9198EDA` · [gdroot-g2.crt.pem](https://certs.godaddy.com/repository/gdroot-g2.crt.pem). Coincide con CCADB, curl.se y Android 14 (`bc3f2570.0`).
  - Starfield Root Certificate Authority - G2 · `2CE1CB0BF9D2F9E102993FBE215152C3B2DD0CABDE1C68E5319B839154DBB7F5` · [sfroot-g2.crt.pem](https://certs.godaddy.com/repository/sfroot-g2.crt.pem). Coincide con CCADB, curl.se y Android 14 (`85cde254.0`).
  - Starfield TLS Root CA - R1 · `97366DA00BAF6730A84D1A8CBA5BAD7961C46BCE707E09241CC9C4C7E3C64F10` · [sf_tls_root-r1.crt.pem](https://certs.godaddy.com/repository/sf_tls_root-r1.crt.pem). CCADB: Microsoft incluido; Mozilla aún no. Ausente del bundle curl.se.
- [OpenSSL 3.4.1](https://www.openssl.org/source/openssl-3.4.1.tar.gz), Apache 2.0, enlazado de forma estática en strongSwan. Licencia en `app/src/main/assets/licenses/OpenSSL-LICENSE.txt`.
- ZXing core 3.5.3 (com.google.zxing:core), Apache License 2.0. Lectura local de QR desde imágenes. [Licencia](https://github.com/zxing/zxing/blob/zxing-3.5.3/LICENSE).
- JourneyApps ZXing Android Embedded 4.3.0, Apache 2.0. Cámara opcional para QR. [Licencia](https://github.com/journeyapps/zxing-android-embedded/blob/v4.3.0/COPYING).
