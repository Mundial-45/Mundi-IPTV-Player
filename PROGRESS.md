# Plan de implementación

## 0.1.129 · Idioma guardado e identidad IKEv2

En 0.1.128 la interfaz podía quedar en francés aunque el idioma guardado fuera español. `tr()`, `words` y las demás tablas leían `Locale.getDefault()`, y `MundiApplication.onCreate` aplicaba el idioma guardado después de IKEv2, athan y OpenVPN. `Ikev2Vpn.onProcessStart` puede llamar a `tr()` en ese hueco. Android también puede devolver `Locale.getDefault()` al idioma del sistema al crear la actividad; el selector seguía mostrando el valor guardado, así que volver a pulsar el mismo idioma no recreaba la pantalla. En 0.1.44 el mismo síntoma («solo francés») venía de aplicar el locale solo en `Application.onCreate`. Ahora el idioma guardado se aplica al inicio de `attachBaseContext` y de `onCreate` en todos los procesos, `tr()` y las cachés siguen el idioma resuelto por `AppLocale` y no un `Locale.getDefault()` atrasado, y un cambio de configuración vuelve a imponer ese idioma. El diagnóstico VPN mezcla etiquetas `tr()` con textos fijos en español del motor (`charon no pudo iniciarse` y similares), así que podía verse distinto del resto. En el registro real de 0.1.128 la cadena GoDaddy R1 ya es de confianza y la autenticación RSA termina bien; charon rechazaba `remote_id` `*.vpn.wlvpn.com` porque el servidor presenta IDr `vpn.wlvpn.com`. La identidad pedida pasa a `vpn.wlvpn.com`, que está en el SAN junto al comodín, y la verificación del certificado sigue activa. El CRL `http://crl.godaddy.com/gd_tls_root-r1.crl` trae la extensión crítica `issuingDistributionPoint`, que las nativas 6.2.0 empaquetadas no interpretan; con revocación no estricta el estado queda «not available» y no corta. No se reconstruyen las `.so`. 255 pruebas JVM en Full y en Lite, sin fallos. `check_native_packaging.py` correcto. APK universal sin firmar 86153825 bytes; Lite 22745725 bytes. Sin emulador en este entorno.

## 0.1.128 · Confianza IKEv2 de FastVPN

En 0.1.127 un CPH2449 llegaba a IKE_AUTH y charon registraba el certificado `CN=*.vpn.wlvpn.com`, el intermedio `GoDaddy TLS Intermediate CA DV - R1v1` y la raíz `GoDaddy TLS Root CA - R1`, y fallaba con `no trusted RSA public key found for 'mrs-c05.vpn.wlvpn.com'`. Esa raíz R1 (SHA-256 `25CF3DA8E9B97ADDBF92543C2B82527C8A4E2CFF2062A6483040D4B64ACE719F`) no está en el almacén CA de Android 14; el servidor envía la raíz autofirmada, que strongSwan no acepta si no estaba ya en el almacén. El certificado actual de `*.vpn.wlvpn.com` (crt.sh, 2026-09-10) lo emite R1v1 con RSA SHA-256; hasta septiembre de 2026 la misma SAN la firmaba G2. strongSwan 6.2.0 no empareja el nombre `mrs-c05.vpn.wlvpn.com` con la SAN `*.vpn.wlvpn.com`, así que `remote_id` pasa a `*.vpn.wlvpn.com`. Se añaden como anclas, además del almacén Android, las raíces públicas R1 y G2 de GoDaddy y Starfield, con huella comprobada contra el repositorio de GoDaddy, CCADB/crt.sh y el bundle de Mozilla/curl. No se desactiva la verificación. El usuario EAP queda `usuario@namecheap`. Estado muestra el motivo del fallo. El cierre de `:vpn` lleva hora y solo se lista si es posterior al último arranque correcto de charon. Los plugins `x509`, `pkcs1`, `openssl` y `revocation` siguen en las nativas; `revocation` no corta si OCSP/CRL no responde (`strict_revocation` sigue apagado). El plugin `constraints` no forma parte del frontend Android oficial 6.2.0; la identidad del certificado la sigue comprobando `x509`. 251 pruebas JVM en Full y en Lite, sin fallos. `check_native_packaging.py` correcto. APK universal sin firmar 86153229 bytes; Lite 22745493 bytes. Sin emulador en este entorno.

## 0.1.127 · Plugins IKEv2 y diagnóstico de charon

En 0.1.126 el registro de charon en un CPH2449 mostraba `android_log_plugin_create` / `socket_default_plugin_create` / EAP `not found` y `failed to load 4 critical plugin features`. Las `.so` sí exportaban esos símbolos, pero `dlsym(RTLD_DEFAULT)` no los veía: Mundi cargaba cada biblioteca con `System.loadLibrary` y el cargador de plugins vive en `libstrongswan`, que no depende de `libcharon`. Se reconstruyen las nativas con el `ndk-build` de strongSwan 6.2.0 (`MONOLITHIC`, OpenSSL estático) y constructores estáticos que registran los plugins de la lista Android. Java carga solo `androidbridge`, como el frontend oficial, para que `JNI_OnLoad` haga `dlopen(..., RTLD_GLOBAL)`. Si charon no inicia, Estado y Diagnóstico VPN muestran el error y no hay reintento en bucle. El manejador de excepciones de `:vpn` se instala en `attachBaseContext` y escribe el archivo con `fsync`. En API 30+ el cierre incluye `ApplicationExitInfo.getDescription()`. Se mantiene EAP FastVPN: identidad = usuario, `remote_id` = nombre del servidor aunque se marque la IP, certificados del almacén CA de Android. 244 pruebas JVM en Full y en Lite, sin fallos. `check_native_packaging.py` correcto. APK universal sin firmar 86143641 bytes; Lite 22735441 bytes. Sin emulador en este entorno (no hay `/dev/kvm`). `qemu-aarch64-static` no puede ejecutar las `.so` Android (señal 4).

## 0.1.126 · IKEv2 sin cierre del proceso :vpn

El cierre de `:vpn` al elegir IKEv2 era un `NullPointerException` de Java: `CharonVpnService` construía `BuilderAdapter` en un inicializador de campo y llamaba a `getPackageName()`, `new Intent(service, Main)` y `PendingIntent.getActivity()` antes de `attachBaseContext()`. El servicio nace con contexto nulo; el proceso `:vpn` moría, la interfaz seguía abierta y el guarda devolvía Sin VPN. El adaptador se crea ahora en `onCreate()`, como el frontend de strongSwan 6.2.0. El registro de charon va a `noBackupFilesDir`. El estado exige CHILD_SA arriba y una red `TRANSPORT_VPN` de esta aplicación. Un fallo de autenticación o de red no apaga IKEv2. Tras un cierre real, el aviso abre Diagnóstico VPN. 241 pruebas JVM en Full y en Lite, sin fallos. `check_native_packaging.py` correcto. APK universal sin firmar 86139181 bytes; Lite 22731357 bytes. Sin emulador en este entorno (no hay `/dev/kvm`).

## 0.1.125 · IKEv2 sin cierre en bucle

El servicio Charon pasa al proceso `:vpn`, así un fallo nativo no tumba la interfaz. Al abrir, si el arranque anterior de IKEv2 no terminó o el proceso cayó, el modo vuelve a Sin VPN y se conservan cuenta, servidores, favoritos y listas. JNI de strongSwan 6.2.0 coincide con las clases Java presentes; VpnStateService, VpnProfile y Constants no los busca libandroidbridge sin BYOD. Las `.so` no piden `libcrypto`/`libssl` y están alineadas a 16 KB. 236 pruebas JVM en Full y en Lite, sin fallos. `check_native_packaging.py` correcto. APK universal sin firmar 86131345 bytes; Lite 22723245 bytes. Sin prueba en emulador ni en teléfono.

## 0.1.124 · IKEv2 integrada

VPN IKEv2 dentro de Mundi con strongSwan 6.2.0 (GPLv2 o posterior) y OpenSSL 3.4.1, en Full y Lite, `armeabi-v7a` y `arm64-v8a`. El usuario guarda la cuenta FastVPN cifrada y una lista ordenada de servidores. Se conecta siempre al primero; al caer reintenta el mismo host y la IP fijada. Solo tras varios fallos pasa al siguiente. Mi Freebox sigue usando su túnel WireGuard: al entrar se para IKEv2 y al salir se recupera el mismo servidor. OpenVPN for Android se conserva como opción. 233 pruebas JVM en Full y en Lite, sin fallos. `check_native_packaging.py` correcto. APK universal sin firmar 174030493 bytes; Lite 37811841 bytes. Sin prueba en emulador ni en el TCL.


1. Preparar compilación API 26 y publicación reproducible.
2. Proveedores, almacenamiento protegido, guía y catálogo.
3. Reproducción, controles de mando y recuperación.
4. DSP de voz, perfiles y validación con señales sintéticas.
5. Validar APK, rendimiento y compatibilidad en TCL.

## 0.1.58 · Colección internacional

36 retratos y 141 imágenes de televisión. [Pruebas unitarias y compilaciones](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/52153916244) correctas, incluido reconocimiento árabe y latino de Islam Sobhi. Índice y firmas verificados. Los fondos opacos siguen presentes. Pendiente de comprobación en TCL.

## 0.1.57 · Separadores visibles

Se conservan las entradas con ### sin solicitar imágenes. [Pruebas unitarias y compilaciones](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/52151450560) correctas, incluida lista sintética con separadores y logos. Firmas verificadas. Pendiente de prueba en TCL.

## 0.1.56 · Separadores y logos

Filtro de ### en importación y consultas de canales guardados. Se comprobó en SQLite con el marcador al inicio, en medio y al final. Actualizados [AMC Western](https://amcglobalmedia.es/wp-content/uploads/2026/02/AMCWESTERN_COLOR-1.png) y [National Geographic](https://commons.wikimedia.org/wiki/File:National-Geographic-Logo.svg). [Pruebas unitarias y compilaciones](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/52150038356) correctas. Firmas verificadas. Pendiente de prueba en TCL.

## 0.1.55 · Logos de Mundi España

724 WebP renombrados sin cambiar los bytes. Referencias de index.json verificadas. Índice generado para ambas ediciones y comparado con los APK firmados. [Pruebas unitarias y compilaciones](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/52147551390) correctas. Comprobada descarga de Antena 3, DMAX y AMC Break desde la rama de desarrollo. Pendiente de prueba física en TCL.

## 0.1.54 · Logos de GitHub

Selector de prioridad, respaldo y desconexión de la colección. Se respeta Solo carpeta. [Pruebas unitarias y compilaciones](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/52118317570) correctas. Comprobados PNG remotos de DMAX, Mega, TF1 y France 2 desde el entorno de desarrollo y firma permanente de ambos APK. Pendiente de prueba en TCL. No se repitió la prueba general de reproducción.

## 0.1.53 · Directo y legibilidad

Tarjeta compartida en catálogo y reproductor, EPG sin etiquetas de estilo, barra bajo el nombre, tamaños de texto separados, siete paletas y retorno al grupo. Pendiente de comprobación en TCL.

[Compilación y pruebas unitarias](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/52094666310) correctas. APK Universal y Lite verificados con la firma permanente y minSdk 26. [Emuladores API 26](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/52094665083) superaron las comprobaciones nuevas de filas y Atrás. El escenario completo de vídeo falló en los tres al validar el motor 4 (Mundi Classic, estado READY). La aserción conjunta incluye el decodificador FFmpeg y no identifica cuál condición falló.

## 0.1.52 · Logotipos persistentes, catálogo por categorías y barra Media3

La caché de logotipos pasa de `cacheDir/logos` a `filesDir/logos` para que Android TV no la borre al reiniciar. Cada imagen se guarda ya reducida a un máximo de 96 px, en WebP, y las filas visibles se precargan sin bloquear el mando. Al abrir Directo o Películas con categorías, solo aparecen los grupos. OK o → entra en la categoría: canales a la izquierda y guía a la derecha, que cambia al recorrer canales. Atrás o ← vuelve al grupo de origen. ↑ en el primero y ↓ en el último dan la vuelta en categorías y en canales. **Ajustes → Ajustes de listas → Anchura de tarjetas** vale 40 % de inicio (30–100 %). → sobre un canal abre la lista EPG; un programa futuro ofrece **Empezar a reproducir cuando empiece el programa**, con temporizador en la aplicación y `AlarmManager`. La barra de progreso queda bajo la línea EPG, no a lo ancho de la tarjeta. El menú Media3 es una barra inferior con Audio, Pistas, Formato, Favoritos, Android, VLC (solo Full) y Lector interno; el resto sigue en el mando, la barra y Ajustes. La cabecera omite fps o bitrate desconocidos. 171 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. El APK universal completo mide 153080231 bytes y Lite 16861587 bytes. Full incluye `libvlc.so`, `libc++_shared.so` original de LibVLC, `libmpv.so` y `libmpv_shared.so` en `armeabi-v7a` y `arm64-v8a`. Lite no incluye VLC, MPV ni esos runtime C++. Pendiente la validación en TCL físico.

## 0.1.51 · LibVLC original y libc++ aislado de MPV

En 0.1.50 Full sustituyó el `libc++_shared.so` de LibVLC 3.6.5 por el de libmpv 0.5.1. En `armeabi-v7a` el de VLC es Clang 9 (554808 bytes, 2280 símbolos dinámicos) y el de MPV es Clang 18/19 (850380 bytes, 2341 símbolos). `libvlc.so` y `libvlcjni.so` del APK coinciden con el AAR original; el fallo `VLC · ABI` aparece al cargar esas bibliotecas contra el runtime de MPV. `libmpv.so` importa `_ZNSt6__ndk18to_charsEPcS0_d` y `_f`, que el libc++ de VLC no exporta. En `arm64-v8a` ambas copias exportan el mismo conjunto, pero siguen siendo binarios distintos. Full vuelve a depender de `org.videolan.android:libvlc-all:3.6.5` sin reescribir el AAR. `scripts/prepare_mpv_natives.py` renombra el libc++ de MPV a `libmpv_shared.so` (16 bytes, igual que `libc++_shared.so`) y actualiza SONAME y DT_NEEDED de las `.so` de MPV. Lite excluye `libmpv_shared.so`, VLC y el libc++ de VLC. Las `.so` de NextLib (`libmedia3ext.so`, `libnxcodec.so`, `libnlutil.so`, `libnlresample.so`, `libnxscale.so`) no declaran `DT_NEEDED` de `libc++_shared.so` y sus símbolos indefinidos restantes pertenecen a bionic; el cierre DT_NEEDED de Lite 0.1.50 ya estaba completo y las `.so` coinciden con 0.1.49. Los lectores Media3, TiVi, OttN, NextLib y Android no quedan desactivados en Lite. Si VLC vuelve a lanzar `LinkageError`, Diagnóstico muestra un fragmento del motivo. 164 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. El APK universal completo mide 153063819 bytes y Lite 16845175 bytes. Full incluye `libvlc.so`, `libc++_shared.so` original de LibVLC, `libmpv.so` y `libmpv_shared.so` en `armeabi-v7a` y `arm64-v8a`. Lite no incluye VLC, MPV ni esos runtime C++. Pendiente la validación en TCL físico.

## 0.1.50 · TiVi, OttN, reproductor externo y MPV ABI

Se añaden al final del selector, sin mover los índices 0..8, los lectores **TiVi** (9), **OttN** (10) y **Reproductor externo** (11). TiVi fija SurfaceView, MediaCodec de vídeo, FFmpeg de NextLib solo para audio, extractores TS de directo, búfer ≥5 s, arranque a 0,8 s, velocidad en vivo 1,0×, bypass de DSP cuando el tono es Normal y túnel en TV con reapertura sin túnel si falla `DECODER_INIT_FAILED` o el AudioSink. OttN arranca en Media3 hardware y, si no abre o no pinta el canal, pasa a LibVLC en Full o a Media3 por software en Lite. El reproductor externo lanza `ACTION_VIEW` `video/*` y avisa si no hay aplicación. En `armeabi-v7a`, `libmpv.so` importa `_ZNSt6__ndk18to_charsEPcS0_d` y `_f`; el `libc++_shared.so` de LibVLC 3.6.5 (Clang 9) no exporta esos símbolos y el de libmpv 0.5.1 (Clang 18/19) sí. El APK Full conserva el libc++ de MPV y retira el de VLC. En `arm64-v8a` ambas copias exportan el mismo conjunto. El APK universal Full incluye `libc++_shared.so` de MPV, sin símbolos C++ pendientes ni `DT_NEEDED` ausentes en `armeabi-v7a` y `arm64-v8a`. 163 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. El APK universal completo mide 143080763 bytes y Lite 16659905 bytes. Lite no incluye VLC ni MPV. Pendiente la validación en TCL físico.

## 0.1.49 · Directo HD, congelación y MPV

Los canales `.ts` de alta calidad arrancaban con 200–250 ms de búfer y un máximo de 8–12 s, así que el directo se vaciaba, saltaba fotogramas o se paraba y seguía. Classic, NextLib y el audio por software preferían FFmpeg de vídeo (`EXTENSION_RENDERER_MODE_PREFER`), demasiado pesado en un TCL Android TV 8. El `PlayerView` queda fijado a `SurfaceView`. El directo pide al menos 5 s de búfer, arranca a 0,8–1 s y no acelera ni frena la velocidad en vivo. MediaCodec va primero; FFmpeg de NextLib queda para audio o respaldo. VLC sube `network-caching`/`live-caching`, activa hardware y deja de tirar fotogramas tardíos. Si el directo está activo y los fotogramas o la posición no avanzan durante 7 s, se suelta el decodificador y se reabre el mismo canal con los reintentos ya configurados. MPV no llamaba a `loadfile` después de tener `Surface`: `vo=gpu` arrancaba sin `wid` y el lector no mostraba imagen. Ahora espera a `surfaceCreated`, usa `hwdec=mediacodec-copy,mediacodec` y `force-window` solo con superficie válida. 157 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. El APK universal completo mide 150950093 bytes y Lite 16845139 bytes. El APK completo incluye `libmpv.so`, `libplayer.so` y `libc++_shared.so` en `armeabi-v7a` y `arm64-v8a`; Lite no incluye VLC ni MPV. Pendiente la validación en TCL físico.

## 0.1.48 · Foco del mando y guía compacta

El foco del mando se perdía o quedaba invisible al pasar entre la barra lateral, las categorías, los canales y el panel de Directo. El `ScrollView` de la barra, la guía de la derecha y los textos pulsables de la descripción podían recibir el foco sin un recuadro visible. Al recargar el catálogo, `refresh()` devolvía el foco a la lista de canales aunque el usuario estuviera en la barra o en las categorías. El resaltado de foco y el de selección usaban el mismo azul, y el borde luminoso estaba apagado de inicio. Ahora los contenedores no interactivos no reciben el mando, izquierda y derecha recorren barra ↔ categorías ↔ canales, y si el foco se pierde vuelve al panel activo. El elemento enfocado lleva un borde menta distinto de la fila solo seleccionada. En la ficha de Directo, **A continuación** se ancla abajo con menos padding y títulos de una línea; el número de programas siguientes sigue entre 1 y 8. 150 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. El APK universal completo mide 150933189 bytes y Lite 16828235 bytes. Pendiente la validación en TCL físico.

## 0.1.47 · Actualización desde Ajustes

En **Ajustes → Ajustes avanzados → Sistema → Actualizar aplicación** y también junto a **Consultar versiones**, Mundi muestra la versión instalada y la edición Full o Lite. Al pulsarla consulta `releases/latest` fuera del hilo principal, ignora borradores y preliminares, compara la versión semántica y elige `app-universal-release.apk` o `app-lite-release.apk`. La descarga se escribe en streaming a `cacheDir/updates/*.part` y se renombra al terminar, sin cargar el APK entero en memoria. En API 26–35, si falta el permiso de orígenes desconocidos se abre el ajuste del sistema y el APK queda listo para un segundo toque en Instalar. Al arrancar se borran restos de más de un día o de una versión ya instalada. No hay descarga ni instalación automática. Las cadenas nuevas están en ES, EN, FR y AR. 144 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. El APK universal completo mide 150933189 bytes y Lite 16828235 bytes. Pendiente la validación en TCL físico.

## 0.1.46 · Decodificador y zapping en Android 8

`ERROR_CODE_DECODER_INIT_FAILED` seguía llegando a varios lectores Media3 porque `EXTENSION_RENDERER_MODE_ON` elige MediaCodec cuando el equipo declara el formato, y un fallo de inicio no salta solo al renderer FFmpeg de NextLib. `setEnableDecoderFallback` solo prueba otro MediaCodec. En el primer intento el respaldo dependía del ajuste `fallback`, y el error se mostraba antes de reabrir. Ahora el respaldo entre MediaCodec está siempre activo. Un fallo de inicio, consulta, decodificación o `AudioSink` suelta el reproductor, restablece la superficie y reabre sin gastar reintento: primero el modo contrario (FFmpeg o hardware) y después códecs software. En API 26–28 MediaCodec trabaja en modo síncrono. El zapping en directo ya no reutiliza el `ExoPlayer` con `stop()` asíncrono: desacopla la superficie, llama a `release()` y espera el cierre de VLC, MPV o Android con un tope de 2,5 s. Cada apertura incrementa la sesión; un callback viejo no oculta ni suelta el canal nuevo. Si el directo llega a `READY` con vídeo y no hay primer fotograma en 3 s, se reasigna la superficie y, si sigue en negro, se escala el decodificador. VLC reintenta sin decodificador hardware y MPV pasa a `hwdec=no` tras el primer fallo. 139 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. El APK universal completo mide 150916069 bytes y Lite 16811115 bytes. Pendiente la validación en TCL físico.

## 0.1.45 · Caché de idioma y navegación fluida

En 0.1.44 las etiquetas, `tr()`, `words`, `options` y `byKey` pasaron a resolverse en cada lectura para que el cambio de idioma fuera inmediato. Cada `opt()` reconstruía la tabla completa de ajustes, incluidos mandos y letras A–Z, y cada fila del catálogo llama a `opt()` varias veces al pintar y al pedir el logotipo. En un TCL Android TV 8 eso retrasaba el foco, las acciones y la aparición de logos. Las tablas vuelven a vivir en memoria por idioma activo y solo se invalidan al cambiar de idioma o al recrear `Main`. `AppLocale` guarda el código elegido en memoria, evita `SharedPreferences` y `createConfigurationContext()` en el camino caliente, y envuelve el contexto sin separar `cacheDir` del cargador de logos. ES, EN, FR, AR con RTL y el idioma del sistema siguen aplicándose al momento y al reiniciar en API 26–35. 130 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. El APK universal completo mide 150916069 bytes y Lite 16811115 bytes. Pendiente la validación en TCL físico.

## 0.1.44 · Idioma de la aplicación

El selector guardaba `es`, `en`, `fr` o `ar` y solo llamaba a `Locale.setDefault` en `Application.onCreate`. Android vuelve a imponer el idioma del sistema al crear la actividad, así que en un equipo en francés la interfaz permanecía en francés. Las cadenas `words`, `tr()` y los ajustes se calculaban una sola vez al cargar las clases, el cambio pedía un reinicio en frío y la dirección RTL no seguía al árabe. `AppLocale` envuelve el contexto de la aplicación, de `Main` y de los servicios, aplica locale y `layoutDirection` en API 26–35 y recrea la actividad al elegir idioma. Las etiquetas se resuelven en cada lectura. El valor vacío sigue el sistema; un idioma del sistema no soportado cae en español. 127 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. El APK universal completo mide 150899685 bytes y Lite 16794731 bytes. Pendiente la validación en TCL físico.

## 0.1.43 · Media3 con NextLib y cierre serializado de MPV

Todos los lectores Media3 (`0`, Fast, Classic, automático, Live+ y NextLib) usan `NextRenderersFactory`. Se retira `org.jellyfin.media3:media3-ffmpeg-decoder:1.5.0+1` y `libffmpegJNI.so`, cuyos símbolos FFmpeg chocaban con `libavcodec.so` de libmpv y provocaban `DECODER_INIT_FAILED` en hardware. `EXTENSION_RENDERER_MODE_PREFER` queda para NextLib, Classic, `softAudio` y el reintento con `preferSoftware`. El resto usa `EXTENSION_RENDERER_MODE_ON`: MediaCodec primero y FFmpeg de NextLib si el hardware falla. Los reintentos activan `setEnableDecoderFallback`. MPV espera a `mpvClosing` antes de `MPVLib.create`, incrementa `mpvSessionId` y ignora callbacks de una sesión anterior. El cambio de canal con MPV en reproducción ya no destruye el `mpv_handle` mientras arranca la sesión siguiente. 119 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. El APK universal completo mide 150916069 bytes y Lite 16811115 bytes. Ambos son solo `armeabi-v7a` y `arm64-v8a`, sin `libffmpegJNI.so`. Lite no incluye `libvlc*`, `libmpv.so`, `libplayer.so`, `libav*` ni `libsw*`. Pendiente la validación en TCL físico.

## 0.1.42 · Recorte ARM, NextLib y libmpv

El APK universal y Lite dejan de incluir `x86` y `x86_64`. Quedan `armeabi-v7a` para TCL Android TV 8 de 32 bits y `arm64-v8a` para equipos de 64 bits. El paquete, `versionCode` 42 y la instalación encima de 0.1.41 no cambian. **NextLib · FFmpeg** (`com.github.anilbeesetti.nextlib:nextlib-media3ext:v0.8.4`, Media3 1.5.1) se añade como lector 7 en las dos ediciones, con `NextRenderersFactory` y `EXTENSION_RENDERER_MODE_PREFER`. Jellyfin sigue usando `libffmpegJNI.so` y el paquete `androidx.media3.decoder.ffmpeg`. Las bibliotecas FFmpeg de NextLib se renombran (`libnxcodec.so`, `libnlutil.so`, `libnlresample.so`, `libnxscale.so`) para no chocar con las de libmpv. **MPV · libmpv** (`dev.jdtech.mpv:libmpv:0.5.1`, compileSdk 35) es el lector 8 de la edición completa. En Lite se oculta como VLC y, si se invoca, muestra un aviso y vuelve a Media3. 113 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. El APK universal completo mide 153,75 MB y Lite 19,65 MB. Lite no incluye `libvlc`, `libvlcjni` ni `libmpv`. Pendiente la validación en TCL físico.

## 0.1.41 · Zapping TS, DSP y compatibilidad Media3

Cada `ExoPlayer` recibe un `Dsp` propio. `Main` guarda `activeDsp` para el tono en vivo y lo anula en `release()`. `Render.buildAudioSink` reenvía `enableFloatOutput` y `enableAudioTrackPlaybackParams`. El perfil Normal en PCM estéreo deja el procesador inactivo (`NOT_SET`); al cambiar el tono se reconfigura el lector. `queueInput` ignora tramas incompletas y lee los ocho canales 7.1 en orden. `Voice` usa 44,1 kHz si la frecuencia no es positiva. El directo Media3 reutiliza el `ExoPlayer` caliente cuando no cambian motor, DSP, códecs, búfer ni tipo de emisión. OkHttp mantiene el grupo de conexiones, redirecciones HTTP/HTTPS y lectura de 15 s. El arranque en vivo pide 200–250 ms de búfer. Los extractores TS activan unidades de acceso, fotogramas no IDR y DTS HDMV. Un `.ts` no se reintenta como HLS. Los fallos de decodificador o de `AudioSink` pueden pasar a software/FFmpeg. 108 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. Lite no incluye `libvlc` ni `libvlcjni`. Pendiente la validación en TCL físico.

## 0.1.40 · 24H TVE, tvg-id erróneo y logotipos XMLTV

`epgNameKey` deja de convertir cada `tve` en `la`. `TVE 1`/`TVE1` siguen hacia `la1` y `TVE 2`/`TVE2` hacia `la2`. Los alias `24H`, `24H TVE` y equivalentes apuntan a `24horas`. `France 24` no cambia. `Clan TVE` apunta a `clan`. Si el tvg-id de la lista coincide con un canal XMLTV cuyos nombres no coinciden con el título, y el título sí encuentra otro canal del mismo feed y país, gana el título. Un tvg-id manual (`customEpg = 1`) no se sustituye. Si el título no coincide, se conserva el tvg-id. `reloadGuides` escribe `guideLogo` cuando está vacío o nulo, después de enlazar el `epg`, y vuelve a aplicar los iconos de la fuente ganadora tras compartir guía. Un feed de menor prioridad no pisa el icono ya guardado en la misma recarga. Una recarga nueva pone `guideLogo` a nulo y puede actualizar un valor antiguo. En modos 1 y 2 se prueba primero la lista o XMLTV y, si falta o falla, el otro origen, salvo logotipos desactivados o solo carpeta. Tras recargar la guía se olvidan las filas ya mostradas y los fallos recientes. 98 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. Lite no incluye `libvlc` ni `libvlcjni`. Pendiente la validación en TCL físico.

## Estado preliminar de la rama main

Los porcentajes estiman cobertura del alcance solicitado por área. No representan cobertura de líneas, certificación del fabricante ni garantías de uso. La columna API 26 distingue compilación, ejecución en emulador y pruebas físicas. No hay un TCL conectado a ADB.

| Función | Estado y estimación | Evidencia | Pendiente y Android 8 |
|---|---|---|---|
| Identidad y proyecto | 90 % | Icono y banner propios, Kotlin, Wrapper, paquete y lanzadores comprobados con aapt | Ver banner y densidades en TCL |
| Plataformas | 30 % | APK minSdk 26, universal, ARMv7, ARM64 | Probar TV, Google TV, Fire TV, móviles y tablets. Sin adaptación Tizen/webOS |
| M3U y M3U8 | 65 % | 10.000 filas sintéticas en parser JVM, atributos y rutas relativas. Archivos SAF y HTTP implementados | Medir importación masiva con Keystore y listas reales en API 26. Faltan QR y más dialectos |
| Xtream Codes | 40 % | Prueba de API con JSON generado, escape de credenciales, categorías y directo. Código VOD y get.php | Probar servidores autorizados, series y límites de sesión |
| Web local | 0 % | Sin implementación | Requiere validar autenticación local |
| Proveedores | 50 % | Varias fuentes, activar, desactivar, borrar, recargar, User-Agent y Referer, sincronización durante actividad. Descarta URL repetida por fuente | Cabeceras arbitrarias, fusión entre fuentes, reglas de concurrencia, refresco con aplicación cerrada |
| Directo | 60 % | Catálogo paginado, categorías, búsqueda, historial, favoritos, ocultar, renombrar, último canal, CH y anterior, vista lateral, número y categoría editables | Validar mando físico y zapping fuera de página, orden manual libre, logotipos y fuentes alternativas |
| Guía | 60 % | XMLTV local y remoto, GZIP, fecha con desplazamiento comprobada en JVM, coincidencia tvg-id, asociación manual, descripción, porcentaje, búsqueda, lista y cuadrícula por horas | Probar recarga y corrección horaria en TCL. Faltan avisos y caducidad de caché |
| VOD | 25 % | Prueba de clasificación de rutas. Filtro por películas, posición, continuar, favoritos y búsqueda en catálogo | Carátulas, géneros avanzados, temporadas, episodios, metadatos, lista pendiente, reproducción automática y orden por valoración |
| Catch-up y timeshift | 25 % | Prueba de plantillas HTTP por segundos UTC y duración. Controles de pausa y desplazamiento de Media3 según ventana de la fuente | De 1 a 14 días para catchup-source absoluto. Faltan más dialectos y búfer temporal propio. No se almacenan emisiones |
| PiP y multipantalla | 10 % | Solicitud de PiP del sistema con captura de incompatibilidad | Sin mosaico, medición de decodificadores ni distribución de audio entre pantallas |
| Motor | 50 % | Media3 para HLS, DASH, RTSP y extracción progresiva. Selector de pistas, estilo de subtítulos, velocidad, formato, estadísticas parciales, reproductor externo, reintentos configurables | Validar vídeo y reconexión en hardware. Códecs según dispositivo. No se garantiza UDP/multicast. Sin LibVLC, ajuste de refresco, subtítulos externos, desfase A/V ni desentrelazado manual |
| Audio PCM | 60 % | Pruebas JVM de señal, limitador y respuesta relativa. Diez filtros, compresión, balance, ocho perfiles, selección por canal, mezcla central 5.1/7.1 | Validar latencia, canal central y calidad en TCL. Sin normalización LUFS, separación de voz/música ni control de objetos de diálogo. Passthrough puede omitir DSP |
| Interfaz | 60 % | Vistas Android, menú lateral, foco de sistema, pulsación larga, tamaño de texto, etiquetas en español, inglés, francés y árabe, RTL declarado | Verificar traducciones y accesibilidad. Se añadieron temas del catálogo, cuadrícula y reasignación. Falta ayuda integrada extensa |
| Perfiles | 60 % | Bases y preferencias separadas por perfil. URL y cabeceras cifradas con Keystore | PIN local compartido por perfiles, bloqueos explícitos y filtro básico de nombres. Validar todos los accesos y no confiar solo en coincidencias de texto |
| Transferencia | 50 % | Exportación por perfil con contraseña y autenticación AES-GCM. Prueba JVM de ida y vuelta y alteración del contenedor. Migración SQLite hasta esquema 5 | Probar restauración completa en dos equipos, límite de lectura 12 MiB, sin copias automáticas ni permisos SAF portables |
| Rendimiento | 30 % | Páginas de 25 a 200 elementos, parseo incremental, trabajo en IO, búfer objetivo de 10 MiB hasta 2 GB de RAM y de 16 MiB en equipos mayores, un reproductor | Medir memoria real, tiempos de arranque, CPU y ANR en 1 y 2 GB. No hay caché configurable |
| Arquitectura | 45 % | Un módulo Gradle app con archivos de proveedores, DSP, datos, transferencia e interfaz. Coroutines y SQLite | Separar más lógica de Main, añadir ViewModel, módulos Gradle independientes y diagnóstico exportable |
| Actualizaciones | 30 % | Consulta manual de 5 versiones mediante API de GitHub, notas y enlace a Releases, sumas publicadas | Falta detección automática, descarga interna y verificación de firmante instalado |
| Entrega | 80 % | Publicación automatizada de debug y sumas, firma v2 comprobada. Compilación local y en Actions | Falta clave de producción y probar release firmado |
| QA | 30 % | 21 pruebas JVM y ejecución de instrumentación en API 26, lintDebug con 0 errores y 16 advertencias. APK de instrumentación compilado | Ampliar reproducción, reconexión, recuperación, pruebas de carga sostenida y mando real |

### Criterios de validación

- El parser procesa 10.000 entradas generadas. La prueba no mide SQLite, red, descifrado ni memoria del televisor.
- El DSP se prueba con señales sintéticas. La relación de energía de dos frecuencias no demuestra inteligibilidad en películas.
- Las firmas de depuración son provisionales. Las variantes resultan idénticas en ausencia de código nativo específico de ABI.
- La primera prueba de API 26 informó un fallo al cerrar el socket auxiliar. Se añadió salida XML y manejo explícito del cierre para conservar la excepción original.
- La ejecución posterior identificó una conversión de SQLiteOpenHelper a AutoCloseable incompatible con Android 8 en la prueba de importación. Library declara Closeable explícitamente desde 9b2aef5.
- [GitHub Actions 0.1.5](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/50893945003) publicó las tres descargas debug. Tras descargarlas, sha256sum y apksigner verificaron las tres. SHA-256 común `ff584079f809f8856c3f419965e23d203909f286ce502a1d8c7fe0c013a65688`.
- assembleRelease y lintVitalRelease terminaron correctamente en el entorno remoto. Los tres archivos release locales son unsigned y se excluyen de la distribución pública.
- [Android 8.0.0 x86 en GitHub Actions](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/50893944950) ejecutó dos pruebas de instrumentación de 9b2aef5. Dos aprobadas, cero fallos, cero errores y cero omitidas. importAndNavigate verifica importación desde HTTP local, cifrado y lectura de la dirección, inserción XMLTV y foco tras una tecla D-pad izquierda. playGeneratedPcm verifica que Media3 llega al final de un WAV mono sintético de un segundo con el DSP Voces claras. No compara la salida acústica ni reproduce vídeo real.

## Revisión 0.1.6

- [Compilación en GitHub](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/50897361974) del commit 8b3e002. Se descargaron las tres variantes. Las tres pasan sha256sum y apksigner. SHA-256 común `f908dd9d15167503e03955fb4dc11c0bf1466a3ba9f2a74052d4b69580e1ad24`. El certificado debug difiere del usado en 0.1.5. Ver [migración](README.md#actualizar-desde-015).
- [Inventario de ajustes](AJUSTES.md) con 45 opciones distribuidas en seis grupos. Los tests JVM comprueban claves únicas, rangos, valores predeterminados y ocho expresiones de ordenación. No se ha comprobado cada combinación en un televisor.
- Verificación remota de testDebugUnitTest, assembleDebug, assembleDebugAndroidTest, lintDebug y assembleRelease. 11 pruebas JVM aprobadas. Lint con 0 errores y 16 advertencias. Las variantes release locales carecen de firma de producción.
- Nuevos ajustes exportables con una ampliación del formato anterior. La lectura acepta archivos sin la ampliación. Las versiones anteriores no pueden restaurar las copias nuevas. El temporizador, PIN y reglas de bloqueo se excluyen.
- La referencia de alcance es el listado solicitado para Mundi. No se ha verificado un inventario oficial exhaustivo de OTT Navigator. Siguen pendientes los módulos y verificaciones recogidos en la tabla. No se incluye grabación.
- [Emulador Android 8 API 26](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/50897362045) ejecutó 4 pruebas con 0 errores, 0 fallos y 0 omitidas. transferOptions restauró número de canal y columnas desde una copia nueva y verificó la exclusión del temporizador. categoryAndAdultFilter comprobó con datos generados las consultas de exclusión por nombre, categoría y canal. importAndNavigate y playGeneratedPcm volvieron a pasar. El ensayo no incluye la interacción completa del PIN, una copia real de 0.1.5 ni hardware TCL.

## Revisión 0.1.7

- Comparación estática con el manifiesto y recursos de OTT Navigator 1.7.6.1. El [informe](COMPARATIVA.md) agrupa 260 identificadores de texto relacionados con ajustes y separa las funciones identificadas de las verificadas en Mundi. Los recursos de referencia quedan fuera del repositorio.
- 58 opciones por perfil. Novedades en [AJUSTES.md](AJUSTES.md). Guía en franjas, botones de día y hora, filtro de favoritos, reloj en pantalla, presentación de subtítulos, margen del televisor, retardo de zapping, volumen interno y búfer de películas.
- [GitHub Actions](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/50899584353) para el commit 0f16330. Se verificaron los tres APK publicados con apksigner y sha256sum. SHA-256 común `cfca8b3f81c578452121cabfc5596bd2367e3906c075e58263174650a688f1ae`. Certificado diferente al de 0.1.6. La compilación local assembleRelease terminó sin firma de producción.
- 13 pruebas JVM aprobadas, incluidas las de recorte temporal de intervalos y formato de reloj. Lint con 0 errores y 27 advertencias, entre ellas internacionalización y posiciones físicas en RTL. La primera ejecución detectó una dependencia circular entre constantes al inicializar las opciones y se corrigió antes de publicar.
- Pendiente validar en TCL el foco de celdas cortas, la reproducción real de canales, los idiomas de subtítulos, el comportamiento de PiP, la carga de CPU y la restauración entre versiones.
- [Emulador API 26](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/50899584461) con 4 pruebas aprobadas, sin errores ni omisiones. La prueba de importación abre la cuadrícula y comprueba la presencia del canal de demostración. También se verificaron la transferencia de preferencias, el filtrado parental por consulta y la reproducción del WAV generado.

## Revisión 0.1.8

- [Compilación 7470a14](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/50902021553). Añadir por URL permite mostrar y ocultar la dirección, conserva el formulario al fallar, incluye mensajes sin URLs y mueve User-Agent y Referer a la sección avanzada. Al guardar abre Directo o VOD. Comprobación pendiente con un proveedor real y en el TCL.
- Las 17 pruebas JVM pasaron. Los casos añadidos cubren formatos de URL sin extensión con datos ficticios, respuestas HTML y JSON, GZIP, rutas relativas con espacios y manifiesto HLS. La compatibilidad con una estructura de dirección no acredita el acceso a un servidor privado. No se consultaron enlaces privados de usuarios.
- assembleDebug, assembleDebugAndroidTest y assembleRelease finalizaron correctamente. Lint con 0 errores y 27 advertencias. Verificadas las tres descargas con apksigner y sha256sum. SHA-256 común `1abd0e5bb45ba08e8fb903222d266a3db5b1281e3e2063343dad3f91d353c944`. Firma de depuración diferente a 0.1.7. Sin firma de producción.
- [Emulador Android 8](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/50902021737). Cuatro pruebas aprobadas sin omisiones ni fallos. importAndNavigate carga un canal desde una ruta HTTP local sin extensión y comprueba que mostrar y volver a ocultar el campo conserva todo el texto de una URL ficticia.

## Revisión 0.1.9

- [Compilación 47a5a8d](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/50903285677). La descarga de M3U, XMLTV y Xtream gestiona de forma explícita 301, 302, 303, 307 y 308. Conserva la dirección inicial para la recarga y resuelve las rutas relativas de M3U respecto al destino. No cambia el manejo de red de Media3.
- Límite de cinco redirecciones, detección de bucles, rechazo de destinos sin dirección válida y de HTTPS a HTTP. Se retiran las cabeceras personalizadas al cambiar de servidor.
- Pasaron 21 pruebas JVM. Cuatro casos con conexiones simuladas cubren cambio a HTTPS, rutas relativas, consulta, cambio de servidor, límite, bucles y destinos rechazados. El proveedor privado no se consultó. Sin confirmación de su destino real ni prueba física en TCL.
- assembleDebug, assembleDebugAndroidTest y assembleRelease completados en el entorno remoto. Lint con 0 errores y 27 advertencias. Sin firma de producción.
- Los tres APK publicados se descargaron y verificaron con sha256sum y apksigner. SHA-256 común `63ba76e6f13c4aff39272fe9b47350be688c3fbdea3f9e6260571dffcf1520f1`. Firma de depuración distinta de 0.1.8.
- [Emulador Android 8](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/50903284001). Cuatro pruebas aprobadas sin omisiones ni fallos. importAndNavigate siguió un HTTP 302 de un servidor local, importó la lista y confirmó la dirección del canal relativa a la carpeta final.

## Revisión 0.1.12

[Capturas](docs/screenshots/README.md) · [APK](https://github.com/Mundial-45/Mundi-IPTV-Player/releases/tag/v0.1.12)

| Área | Estimación funcional | Prueba | Pendiente en Android 8 |
|---|---|---|---|
| Catálogo y orden | 70 % | SQLite y M3U con dos grupos reordenados en API 26 | Repetir con miles de entradas en TCL |
| Ajustes y navegación | 60 % | 60 preferencias, pruebas JVM de opciones y prueba de foco en API 26 | Verificar persistencia y teclas en cada pantalla |
| Reproducción | 65 % | HLS generado con vídeo y audio, control de avance Media3 y VideoView en API 26 x86 | Reproducir el bloqueo concreto en móvil y probar códecs ARM |
| Diagnóstico | 35 % | Compilación y lint | Probar copia y diagnóstico durante caídas |
| Aceptación visual | 0 % cerrado | 80 filas revisadas, 96 capturas propias, referencias parciales | Faltan versión confirmada de OTT y validación individual completa |

Los porcentajes funcionales son estimaciones, no resultados del checklist. Mantener el respaldo pre-checklist. Quedan fuera las grabaciones. Continúan pendientes mosaico, catálogo jerárquico de series, gestión de caché, logotipos y las limitaciones señaladas en las filas anteriores.

## Revisión 0.1.15 · lectores y preferencias

| Función | Avance estimado | Evidencia | Pendiente en Android 8 |
|---|---|---|---|
| Selector de lector | 75 % | Compilación con Media3, VideoView y LibVLC, selección global y excepción por canal | Comparar en TCL, comprobar zapping y reanudación prolongados |
| Ajustes y navegación | 70 % | 27 páginas y 112 preferencias indexadas. Prueba JVM de accesibilidad de cada clave desde la raíz y validez de opciones | Validación individual con mando físico. |
| Recuperación | 65 % | Pruebas de contador de fotogramas, orden de salto y vencimiento de canales omitidos | Provocar interrupciones reales de red en TCL |
| RTMP | 30 % | Parser de M3U y URL directa, dependencia AndroidX y binario JNI | Emisión real autorizada |
| Estilo y catálogo | 65 % | Opciones de columnas, tipografía, fondo, vista compacta, posición y orden. Pruebas de normalización de títulos | Logotipos, traducciones largas, consumo de RAM y rotación |
| Control de tamaño | 50 % | Pruebas JVM en el límite y por encima del límite de bytes M3U | Confirmar consumo máximo con fichero grande en TV |

Los lectores no comparten todas las prestaciones. El DSP de voces de Mundi y la recuperación por contador de vídeo son de Media3. Consulta [Lectores](docs/LECTORES.md). Se mantienen las tareas sin validar del checklist. Los porcentajes de área son estimaciones, no puntos de aceptación.

Las dos ejecuciones de Android 8 x86 pasaron las cinco pruebas de instrumentación y los tres escenarios adicionales con Media3, Android y VLC. Se comprobó la restauración de preferencias indexadas salvo el temporizador. [165 imágenes](docs/screenshots/v0.1.15/README.md) y [límites de la validación](QA.md). Se mantiene pendiente la aceptación integral de los 80 puntos.

## 0.1.16 · Propiedades del proveedor

| Función | Avance estimado | Evidencia | Pendiente |
|---|---|---|---|
| Elección por proveedor | 80 % | Prueba JVM de prioridad entre cuatro niveles | Alternar señales de diferentes proveedores en TCL |
| Editor de fuentes | 70 % | Nombre, URL remota, recarga transaccional, activar, desactivar y eliminar | Cambiar el archivo local en la misma ficha, vencimiento de cuenta |
| XMLTV | 75 % | Cinco entradas, recarga conjunta, corrección horaria y deduplicación | Pruebas con guías grandes y hardware ARM |
| Red | 60 % | Cabeceras de importación validadas, exclusión al redirigir a otro servidor comprobada en JVM | Cabeceras arbitrarias en todos los lectores, gestión de varias reproducciones |
| Archivo | 35 % | Ventana por fuente, plantilla M3U y desactivación independiente | Otros formatos del proveedor |

[Guía de configuración y limitaciones](docs/PROVEEDORES.md). Se mantiene una reproducción activa y no hay grabaciones.

Las cinco pruebas de instrumentación pasaron en cada emulador Android 8 x86. Los tres recorridos adicionales generaron [177 capturas](docs/screenshots/v0.1.16/README.md). [Resultados y limitaciones](QA.md).

## 0.1.17 · Firma estable

| Área | Estado | Evidencia | Pendiente |
|---|---|---|---|
| Firma de distribución | Implementada y verificada | Tres variantes release, certificado idéntico en dos compilaciones y validación de descargas | Custodiar la clave y su copia fuera del repositorio |
| Automatización de firma | Parcial | El flujo omite publicación sin secretos y rechaza certificados distintos | La integración no obtuvo acceso a los secretos de Actions (HTTP 403) |

[Guía de firma y actualización](docs/FIRMA.md). Los usuarios de la edición debug anterior deben exportar sus datos antes de cambiar a la versión release.

## 0.1.20 · Mando configurable

| Función | Avance estimado | Comprobación | Pendiente |
|---|---|---|---|
| Asignación por perfil | 85 % | Pruebas JVM de índices, valores iniciales, opciones y acceso desde la raíz | Mando físico TCL y transferencia entre dispositivos reales |
| Acciones de reproducción | 70 % | 50 opciones incluidas, con 23 teclas cortas y 6 largas en Media3 | Validación individual, controles de VLC y Android, múltiples imágenes, modo estudio y efectos de vídeo |
| Distribución Android 8 | 90 % | Compilación, API mínima 26 y certificado estable en las tres variantes | Verificar equipos ARM reales con memoria limitada |

No hay grabación. La lista de comprobaciones completa sigue abierta.

La [instrumentación en API 26](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51073413924) verificó pausa con azul, OK corto, silencio con OK largo y transferencia cifrada de preferencias. La [actualización de 17 a 20](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51073577067) conservó la identidad de instalación en Android 8 x86. [Capturas de las tres configuraciones](docs/screenshots/v0.1.20/README.md).

## 0.1.21 · Compatibilidad del mando y arranque

| Área | Avance estimado | Verificado en Android 8 x86 | Pendiente |
|---|---|---|---|
| Mando compartido | 85 % | OK, arriba, abajo y A abren Directo. Derecha e izquierda cambian entre dos canales en Media3, Android y VLC | Mando TCL, resto de asignaciones y paridad de controles específicos |
| Recuperación de inicio | 65 % | Se detectó una lista inválida y se pasó de Media3 a VLC | Medir el tiempo de inicio y probar la espera de Android con proveedores reales |
| Edición ligera | 90 % | Sin bibliotecas nativas de VLC. Se probaron los dos motores y el cambio de edición sin desinstalar | Validación en ARM físico |

[Pruebas, alcance y límites](QA.md) · [Selección de motor](docs/LECTORES.md)

## 0.1.24 · Panel de Directo y perfiles de Media3

| Área | Avance estimado | Evidencia en Android 8 | Pendiente |
|---|---|---|---|
| Panel sobre vídeo | 90 % | [Pruebas y capturas](QA.md), reproducción continua en los tres motores | Mando TCL, categorías muy grandes y equipos ARM |
| Fast, Classic y automático | 85 % | HLS, zapping, fallo inicial y audio FFmpeg | Medir arranque en redes reales y probar más formatos |
| SmoothStreaming | 40 % | Módulo incluido en la compilación | Reproducción de una fuente de prueba |

Se incorporaron la licencia GPLv3 y los enlaces a las fuentes de las dependencias. La extensión FFmpeg se usa para audio. No hay grabación.

## 0.1.25 · Directo, guía y mando

Estimaciones de implementación para estos cambios. Falta la validación con mando físico, listas reales y hardware TCL Android 8.

|Función|Estado|Implementación|Prueba en API 26|Pendiente|
|---|---|---:|---|---|
|Catálogo de Directo|En validación|90 %|Segundo grupo y vuelta desde la segunda fila|Comprobar listas de muchos grupos en TCL|
|Guía del canal resaltado|En validación|90 %|XMLTV de prueba, límites horarios, cuatro siguientes, datos ausentes|Proveedores reales y descripciones largas|
|Directo sobre el lector|En validación|90 %|Posición del lector, programa debajo del nombre, panel opaco|El subtítulo de la fila se calcula al cargar el grupo. La columna derecha sí se actualiza mientras permanece abierta|
|Cambio de canal|En validación|85 %|Flechas y CH± con observación antes del dibujo|Sesión larga de zapping en ARM y red lenta|

## Fase 1 · Recuperación de reproducción en directo

Rama `fix/phase1-playback`, código `cce88f2`. Porcentajes estimados de implementación de este alcance, sin certificar dispositivos físicos.

|Función|Estado|Implementación|Pruebas|Pendiente en Android 8|
|---|---|---:|---|---|
|Reconexión tras fin de señal en Android y VLC|Validada en emulador|90 %|HLS sintético de 8 segundos. Se verifica el mismo canal, nueva instancia del mismo lector y posición superior a 250 ms|Conexión real y TCL ARM|
|Detección de bloqueo y pausa|Parcial|75 %|Pruebas JVM de umbral inicial, posición detenida, pausa y avance|Flujo con reloj activo pero vídeo inmóvil, pausa durante carga, red intermitente en TV|
|Límite y espera de reintentos|Parcial|85 %|Espera fija y exponencial en JVM, reapertura con un reintento en API 26|Agotar varias tentativas con el mando físico|
|Media3 y cambio de lector|Regresión en emulador|90 %|HLS generado, error de apertura, paso de Fast a Classic y de Media3 a VLC en edición completa|Comprobar el audio audible y el consumo sostenido de RAM en TCL|

**Prueba manual pendiente**. En un perfil de prueba usar un canal autorizado de laboratorio. Elegir un reintento, fijar la espera en cinco segundos y cortar la fuente. Restaurarla durante la espera y comprobar audio y movimiento. Repetir cambiando de canal antes de cinco segundos. El anterior no debe reaparecer. Pausar más tiempo que el límite de carga y comprobar que el canal no se reinicia. Repetir con cero reintentos, con el cambio automático desactivado y con una película que llegue al final. No registrar enlaces ni credenciales.

35 pruebas JVM sin fallos. El análisis local terminó con 46 advertencias y cero errores. [Compilación en GitHub](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51266045128) y [ejecución en Android 8](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51266040556).

Pasaron los tres trabajos de API 26 en x86. Las ediciones completas a 720p y 1080p y la edición Lite ejecutaron cinco pruebas instrumentadas cada una. Se repitió el recorrido visual en horizontal a ambas resoluciones y en vertical a 720p. No se ha publicado una versión nueva.

## 0.1.26 · Fase 2, primera entrega

|Función|Estado|Implementación estimada|Pruebas|Android 8 y pendientes|
|---|---|---:|---|---|
|Aviso inferior y reintentos|En validación|90 %|Fin de HLS controlado, un reintento, permanencia del lector tras el segundo fin, nueva apertura desde Directo|Probar en TCL con errores de red y decodificación reales. VLC puede dar un motivo genérico|
|Cantidad de intentos|Validada en JVM|95 %|Valores 0 a 30 y compatibilidad con los índices de versiones anteriores|Probar mando físico y cortes prolongados|
|Controles diferenciados|En validación|90 %|Se comprueba que las acciones de pausa no detienen el directo en Media3|Revisar todos los mandos y controles de VOD y archivo en TCL|
|Franja y mando|Parcial|80 %|Duración inicial, título, guía y acciones configurables|Revisión visual de las siete variantes y teclas reservadas en TV|
|Gestos opcionales|Parcial|70 %|Lógica de zonas en JVM|Verificar brillo, volumen y pellizco en dispositivos táctiles reales|

[Compilación](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51269467373) · [Android 8](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51269463030) · [Actualización firmada](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51269688948). El código probado es 8ae775a. 37 pruebas JVM superadas. Lint local con 49 advertencias y cero errores. Instalación desde 0.1.25, cambio a Lite y regreso a la completa sin desinstalar en el emulador.

En el protocolo manual de la fase 1, omitir la pausa en directo desde esta entrega. Pulsar pausa y verificar que el canal sigue avanzando. Hacer la prueba de pausa y búsqueda temporal sobre una película. Para probar el aviso en directo, dejar finalizar una señal sintética, comprobar que la lista no aparece, pulsar OK y elegir el mismo canal. Repetir cambiando con CH+ durante la espera.

Siguen pendientes otros puntos de la fase 2, entre ellos MediaSession, reproducción con pantalla apagada, cambio de frecuencia, filtros de imagen, vista previa al recorrer canales y confirmación de reanudación. Sin cambios de firma, de identificador ni de base de datos. Sin grabaciones.

Pasaron las cinco pruebas instrumentadas de cada trabajo de Android 8 x86 (completa en 720p y 1080p y Lite). Se repitió el recorrido de pantalla a ambas resoluciones y en vertical a 720p. Se usaron medios sintéticos. No se verificó el audio audible en TCL.

## 0.1.27 · Fase 2, segunda entrega

|Función|Estado|Estimación|Prueba|Pendiente API 26|
|---|---|---:|---|---|
|Lector fijo y Live+|En validación|90 %|JVM para presupuesto, tres retornos y elección de frecuencia|Ventana real HLS en TCL|
|MediaSession y escucha|Parcial|80 %|Compilación y lint|Pantalla apagada, mando físico y restricciones de energía|
|Vista previa, imagen y reanudar|Parcial|80 %|Compilación y lint|Validar formato, grano, posición VOD y tiempos en ARM|

No se garantiza que cada TV acepte el cambio de frecuencia. El recorte automático de bandas y la resolución preferida requieren validación en pantalla física.

### Navegación y selección de canal · fase 3

Barra automática, lateral o inferior con 3–8 columnas, acceso a otra aplicación, ayudas, zoom, foco y fondo HTTPS opcional. Al confirmar otro canal se retira la imagen anterior antes de consultar la fuente. Falta validar la transición en un TCL físico.

|Función|Estado|Estimación|Prueba|Pendiente API 26|
|---|---|---:|---|---|
|Inicio y navegación|Parcial|80 %|JVM, compilación y lint|Mando físico, orientación y fondos|
|Guía actual y cuatro siguientes|En validación|90 %|Emuladores API 26 en fase 2|Ajuste compacto y transición en TCL|
|Logotipos y etiquetas|Parcial|65 %|JVM de URL, M3U y etiquetas|Carpeta local, imágenes de red en TV|
|Frecuencia de uso|Parcial|80 %|JVM de ordenación|Comprobar contadores con fuentes reales|

La migración 8 añade dos direcciones de imágenes cifradas y un contador. Tras restaurar una copia hay que volver a actualizar los orígenes para regenerar los logotipos. Los contadores son locales. Siguen pendientes QR y filtros avanzados de calidad y eventos.

### Validación de 0.1.27

- 42 pruebas JVM correctas en Lite, lint y compilación local. Las cuatro variantes tienen el certificado de la versión anterior.
- [Actualización en Android 8](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51273334470) correcta de 0.1.26 a 0.1.27, cambio a Lite y regreso a completa. Se comprobaron arranque, identidad de instalación y persistencia de un permiso del sistema. La prueba no verifica listas privadas.
- [Navegación](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51272357967) correcta en emulación, incluida la barra inferior.
- Recorte automático de bandas y resolución preferida en Media3, 80 % estimado. Pruebas JVM de bordes y frecuencias. Falta validar PixelCopy y cambios físicos de pantalla en TCL.
- [Prueba final con D-pad y OK](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51273441037) correcta en los tres trabajos API 26. Comprueba canal elegido y reproducción, sin análisis cuadro a cuadro de la transición.

## 0.1.28 · Fase 4

|Función|Estado|Estimación|Pruebas realizadas|Pendiente en API 26|
|---|---|---:|---|---|
|Intervalos por catálogo|En validación|85 %|JVM para herencia, plazos, reloj y catálogo|Sesión prolongada y reposo de TCL|
|QR desde archivo|Parcial|80 %|QR generado, lectura exacta y rechazo de URI local|Selector físico y QR de baja calidad. Sin cámara|
|Carpeta de logotipos|En validación|80 %|JVM de nombres, acentos y extensiones|Permisos y dispositivos USB en TV|

47 pruebas JVM correctas y lint local finalizado. No se han usado listas privadas. Permanecen pendientes filtros avanzados de calidad y eventos y combinación de categorías entre proveedores. Las opciones de horario se guardan por perfil y por tipo de catálogo, no por proveedor individual.

- [Actualización firmada API 26](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51386079381) correcta sobre 0.1.27 con intercambio de edición. No valida por sí sola el contenido de listas o perfiles existentes.
- [Compilación y pruebas de la rama](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51385729193) correctas. Comprobados certificado, integridad ZIP, minSdk 26, paquete, ABI, presencia de ZXing y exclusión de VLC en Lite.
- [Regresión API 26](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51385725270) y [protocolo manual de funciones nuevas](docs/PROVEEDORES.md). El selector de documentos y los intervalos largos siguen pendientes de validación física.

## 0.1.29 · Fase 4

Stalker y MAG quedan fuera del proyecto por petición del propietario. Se mantiene la exclusión de grabaciones.

|Función|Estado|Estimación|Prueba|Pendiente API 26|
|---|---|---:|---|---|
|Cámara QR opcional|Parcial|80 %|Compilación y validación de URL|Escaneo óptico, permiso denegado y rotación en dispositivo físico|
|Categorías combinadas|En validación|90 %|JVM de parámetros y selección|Foco en TCL con varios proveedores|
|Filtros SD, desfase y eventos|En validación|85 %|Prueba SQLite añadida con datos sintéticos|Variantes de nombres y coste en listas grandes|

48 pruebas JVM correctas y lint local correcto. La migración SQLite 9 añade un índice por proveedor y nombre. Los filtros se basan en etiquetas y datos de guía.

- [Actualización firmada](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51398854098) desde 0.1.28 y cambio de edición en API 26 correctos. Los cuatro manifiestos declaran cámara opcional. Prueba física de cámara pendiente.
- [Pruebas de Android 8](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51398607211). La prueba mergedGuideAndQuality comprueba dos fuentes, grupo común, ocultación de HD, programación de eventos y desactivación de un proveedor.
- SQLite en el entorno de compilación con 10 000 canales sintéticos. Se conservaron los favoritos y contadores al crear el índice. El filtro mostró las 5000 versiones HD y recuperó una SD al bloquear su alternativa. Reproducción de la prueba con JDK 17 y Python 3 mediante `./gradlew :app:compileDebugKotlin` y `python3 scripts/check-channel-filters.py`.

## 0.1.30 · Fase 5

|Función|Estado|Estimación|Prueba|Pendiente|
|---|---|---:|---|---|
|Ficha EPG y búsqueda|En validación|85 %|JVM de metadatos y ventanas|Validar XMLTV multilingüe y mando TCL|
|Guía configurable y franjas horarias|En validación|85 %|Pruebas de límites y compilación|Vista previa física en TV|
|Archivo, caducidad y reanudación|En validación|80 %|Ventanas, plantillas y prueba HLS sintética añadida|Tokens temporales de proveedores reales|
|Pendientes, seguimiento y posiciones|En validación|80 %|Prueba de copia cifrada ampliada|Comprobar rotación de títulos y horarios|
|Avisos locales|Parcial|70 %|Compilación y lint|Permisos Android 13+, suspensión y notificaciones físicas|

SQLite 10 añade marcadores, seguimiento, avisos e índice temporal. Copia cifrada con apéndice 4 y lectura de versiones anteriores. No contiene archivos de vídeo. Los marcadores de emisiones anteriores a 90 días pueden limpiarse al actualizar la guía. Se mantienen pendientes la validación física TCL y los ajustes de ahorro de energía por fabricante.

[Regresión de la fase 5 en Android 8](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51432164099) superada en Lite, 720p y 1080p. Siete pruebas instrumentadas por trabajo, sin fallos ni omisiones. Se usaron señales sintéticas para comprobar reproducción de archivo antes y después de detener y reanudar la actividad. También se verificaron plantilla, exclusión de proveedor inactivo, lectura XMLTV de año y clasificación, recuperación de marcadores y títulos seguidos desde copia cifrada. No se midió la exactitud del segundo de reanudación ni el disparo real de una alarma en reposo.

[Actualización firmada en Nexus 5 emulado con Android 8](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51433594072) superada. Se instaló la 0.1.30 sobre la 0.1.29, se cambió a Lite y se volvió a la completa, comprobando la identidad de instalación, el arranque y un permiso del sistema.

## 0.1.31 · EPG por proveedor y caché de canales

| Función | Estado estimado | Evidencia y límites |
|---|---|---|
| Selector de seis guías, EPG derivada y desactivación | 90 % | SQLite 11 y copia v5. Se comprobaron los seis XMLTV desde el entorno remoto. La cobertura depende de los identificadores del proveedor. Pendiente TCL físico. |
| Conservar lista ante fallo de actualización | 90 % | Transacción y validación de respuesta, formato y reducción de canales. Los truncamientos válidos sin señal HTTP y pérdidas inferiores al 25 % pueden pasar inadvertidos. Pendiente TCL físico. |

54 pruebas unitarias sin fallos, lint y compilación local de cuatro APK con la firma anterior. Pruebas de Android 8 en [emuladores](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51435785565) y [actualización](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51435994888).

Resultado en API 26. Pasaron Lite y los emuladores de 720 y 1080, incluida la conservación de canales, favorito e historial ante cuatro respuestas defectuosas. Pasó la actualización desde 0.1.30 sin desinstalar y el cambio posterior a Lite.

## 0.1.32 · Parche mundi-iconos

Iconos y nombres al enfocar, acceso Fuentes opcional y logotipos HTTP o HTTPS. Parche aplicado íntegramente en 20 archivos. Cobertura estimada del parche del 90 % a falta de una prueba física con el mando TCL. Pasaron 54 pruebas unitarias y lint. [Pruebas de API 26](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51455078716).

## 0.1.33 · Parche mundi-todo-junto

Compilados Universal y Lite con la firma permanente. Sin pruebas de funcionamiento. Pendiente comprobar la sincronización, la caché y la lectura de los datos anteriores en el dispositivo.

## 0.1.34 · Parche de logotipos y guía compartida

Aplica el parche de logotipos: valor inicial de logotipos en solo lista IPTV, opción para buscar logos que faltan, lectura de direcciones de imagen con caracteres que `URI` rechazaba, caché en disco con archivo temporal y préstamo de guía entre canales con el mismo nombre. 54 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. Pendiente la validación en TCL físico.

## 0.1.35 · LogoMatch mejorado y marco equilibrado para logos

Aplica el parche de coincidencia de logotipos: prefijos `ES|`, `ES-AV|` y `[UK]`, etiquetas `ENF|` y `DOC|`, calidad o país pegados al nombre, alias `jr`/`discovery` y código `ma` hacia `world-africa`, con respaldo si el canal solo está en otro país. El sufijo `-afr` de esa carpeta se recorta al indexar. Cada logo se pinta sobre un rectángulo `#6E7B8F` de 52×36 dp, radio 7 dp, borde `#A8B4C4` y margen interior de 4 dp, en el catálogo, Directo, guía, cuadrícula y franja. 66 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. Pendiente la validación en TCL físico.

## 0.1.39 · Fuentes EPG ordenables y EPG del proveedor opcional

La lista de fuentes EPG incluye **EPG de la fuente** junto a las ocho guías públicas. Cada fila se marca o desmarca y se mueve con ▲ ▼. El orden guardado en `epgOrder` decide la recarga: la primera fuente que aporta programas para un canal se conserva y las siguientes solo completan canales vacíos. Si la EPG de la fuente está desmarcada, no se descarga `xmltv.php` ni la URL derivada. Los bits 0–7 de `epgMask` y `epgAuto` no cambian. SQLite 12 añade `epgOrder` sin perder proveedores, favoritos ni historial. Las copias anteriores se restauran con el orden predeterminado. 88 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. Pendiente la validación en TCL físico.

## 0.1.38 · Fuentes ES dobleM, FR XMLTV FR y EPG sin duplicados

Se añaden al final de `guideFeeds` las guías públicas `ES · dobleM` (bit 6) y `FR · XMLTV FR` (bit 7). Los bits 0–5 de SQLite y de las copias no cambian. `feedCountry` reconoce España y Francia por la etiqueta. En la recarga, el primer feed que inserta programas para un `channel id` XMLTV gana; los siguientes omiten ese id y solo completan canales aún vacíos. El parseo sigue en streaming con `XmlPullParser`. 82 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. Pendiente la validación en TCL físico.

## 0.1.37 · Enlace automático de EPG (ES/FR)

La recarga de guías públicas lee `<channel>` y `<display-name>`, enlaza canales de directo sin depender solo del tvg-id literal y aísla España y Francia. Un tvg-id marcado como manual (`customEpg = 1`) no se sobrescribe. El filtro de programas sigue en streaming, sin acumular la guía en RAM. 81 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. Pendiente la validación en TCL físico.

## 0.1.36 · Marco Opción C sin deformar logotipos

El marco de logotipo pasa a un rectángulo `#AEB8C4` de 56×30 dp, radio 6 dp, borde `#CBD4DF` de 1 dp y margen interior de 2 dp. Se retira el padding XML y el `LayerDrawable` que aplastaba logos anchos. Un `Drawable` propio pinta la placa y el bitmap con `fitCenter`, sin bitmap extra. Si el canal no tiene imagen, no aparece un recuadro vacío. Las pruebas JVM cubren logos anchos, 16:9, cuadrados y altos. 72 pruebas JVM sin fallos. `assembleRelease` de la edición completa y Lite terminó sin errores y sin clave de firma. Pendiente la validación en TCL físico.

## 0.1.60 · Copia de todos los perfiles sin contraseña
- Exportación y restauración implementadas. Los datos de proveedores se vuelven a cifrar al importarlos. No se exportan el PIN ni las claves de Android Keystore.
- [Prueba en emulador Android 8, API 26](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/52178709373) superada. Se recuperaron ajustes, listado almacenado, favoritos, guía, posición, fondo y bloqueos. Una copia truncada no sustituyó los datos actuales.
- Validación pendiente en TCL físico y con distintos selectores de archivos. Los permisos locales deben otorgarse en el dispositivo de destino.

## 0.1.61 · Navegación
Se aplican los módulos antes de mostrar la barra. Se centra la selección al volver a la lista si hay espacio suficiente. [Prueba de navegación en emulador API 26](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/52262645802) superada. Pendiente en TCL físico.

## 0.1.62 · Atrás y ajustes
Pruebas unitarias de accesibilidad y unicidad de entradas y [navegación en emulador API 26](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/52264897083) superadas. Pendiente reproducir el cierre en hardware físico con vídeo real.

## 0.1.63 · Atrás en móvil
El [fallo reproducido](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/52266669076) pedía la fila -1 de GridView. Ahora se desplaza por píxeles en modo táctil. [Pruebas con HLS local y mando](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/52267194686) superadas en emuladores Android 8 y 14 con los lectores internos. Pendiente en dispositivos ARM físicos.

## 0.1.63 · Atrás en móvil
Pruebas unitarias de accesibilidad y unicidad de entradas y [navegación en emulador API 26](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/52264897083) superadas. Pendiente reproducir el cierre en hardware físico con vídeo real.

## 0.1.64 · Ajustes
Fuentes primero y copia en Sistema. Pruebas unitarias y compilación firmada de ambas ediciones superadas.

## 0.1.65 · Ajustes
Diez secciones con Fuentes primero. Pruebas unitarias y compilación firmada de ambas ediciones superadas.

## 0.1.66 · Ajustes
Actualizar una lista desde Fuentes. Pruebas unitarias y compilación firmada de ambas ediciones superadas.

## 0.1.67 · Historial y audio
Pruebas unitarias, compilación firmada y pruebas de barra y retorno de HLS superadas en emuladores Android 8 y 14. Pendiente comprobar las pistas y efectos de audio en dispositivos físicos.

## 0.1.68 · Mando
Pruebas de barra horizontal con HLS en emuladores Android 8 y 14. Se comprobó el foco a derecha e izquierda y la solicitud de cambio tras cerrar. Pendiente en TV física.

## 0.1.69 · NextLib y Directo
[Pruebas con servidor local](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/52314719586) en Android 8 y 14. Tras bloquear el TS, desde BUFFERING hasta una nueva conexión con audio y vídeo decodificados y posición superior a 500 ms se midieron 1430 y 1069 ms respectivamente. Se probaron HLS, foco lateral y aplazamiento mientras la lista está abierta. Pendiente en TV física y con el proveedor real.
