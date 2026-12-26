# Lectores internos

[Configurar el lector por proveedor](PROVEEDORES.md)

**Ajustes → Reproductor → Lector interno** cambia el motor al abrir la próxima emisión. En francés, **Réglages → Lecteur → Lecteur interne**. En un canal, mantén pulsado y elige **Lector interno**. **Auto** quita la excepción del canal y vuelve al valor del proveedor o, si es automático, al valor del perfil. **Reproductor → Preferencias de códecs → Recordar lector por canal** permite guardar la elección hecha en ese selector. Las acciones directas **Reproducir con Android** y **Reproducir con VLC** son temporales.

| Motor | Uso | Límites de esta revisión |
|---|---|---|
| Media3 · ExoPlayer | Predeterminado en Lite. HLS, DASH, RTSP, TS y archivos compatibles. Controles de Mundi, filtros PCM, guía, reintentos, vista previa y PiP. `NextRenderersFactory` deja MediaCodec primero y usa FFmpeg de NextLib si el hardware falla. | Códecs según el dispositivo. Para comprobar un bloqueo, probar sin efectos y consultar Diagnóstico. |
| Android · MediaPlayer | VideoView con controles nativos. Usa los códecs del sistema. | Puede fallar con los mismos formatos que el hardware de Media3. Sin filtros de voz de Mundi. |
| VLC · LibVLC | Predeterminado en la edición completa desde 0.1.21. Motor de VideoLAN integrado. No requiere instalar otra aplicación. Selección de audio y subtítulos, formato, pausa, saltos en medios que admitan búsqueda y ajuste del desfase de audio. | Sin ecualizador de Mundi, vista previa ni PiP propios. Puede necesitar más memoria y CPU. |
| NextLib · FFmpeg | Media3 1.5.1 con `NextRenderersFactory`. MediaCodec primero; FFmpeg de NextLib si el hardware no abre el formato, también para audio. Conserva OkHttp, extractores TS y el DSP por reproductor. Disponible en Lite. | Las bibliotecas nativas se renombran para convivir con libmpv. |
| MPV · libmpv | Edición completa. Espera a `SurfaceView`, `vo=gpu`, `gpu-context=android`, `hwdec=mediacodec-copy,mediacodec` y respaldo por software. Caché, tiempo de red, User-Agent y Referer. El cierre nativo espera a `destroy()` antes de crear otra sesión. | Ausente en Lite. Sin vista previa ni PiP de Media3. Las bibliotecas nativas aumentan el APK. |
| TiVi | Media3 para directo `.ts` HD/FHD. `SurfaceView`, MediaCodec de vídeo, FFmpeg de NextLib solo para audio, extractores TS, búfer ≥5 s, arranque 0,8 s y velocidad 1,0×. En TV, túnel si el DSP está en Normal, con reapertura sin túnel si falla el inicio. DSP omitido cuando el tono es Normal. Vigilancia de congelación a 7 s. | No usa vídeo por software. Si el hardware no abre el formato, el canal no pasa a FFmpeg de vídeo. |
| OttN | Media3 hardware primero, mismos extractores y búfer de directo. Si no abre o no muestra el canal, Full pasa a LibVLC y Lite reabre Media3 con respaldo por software. | El cambio es automático en esa sintonización. No sustituye al lector global. |
| Reproductor externo | `ACTION_VIEW` con tipo `video/*`, título y cabeceras User-Agent/Referer. Disponible en Full y Lite, también por canal. | Requiere otra aplicación de vídeo. Sin DSP, guía ni zapping de Mundi mientras esa aplicación reproduce. |

## Perfiles de Media3 desde 0.1.24

En **Ajustes → Reproductor → Lector interno** hay tres perfiles adicionales. Comparten Media3 1.5.1. Son configuraciones propias de Mundi. La edición completa conserva VLC como valor inicial.

| Perfil | Red y reproducción |
|---|---|
| Mundi Fast | OkHttp con conexiones reutilizables, inicio del directo a partir de 800 ms de datos y recuperación a partir de 2500 ms. Son umbrales de búfer, no tiempos de arranque garantizados. MediaCodec primero; NextLib FFmpeg si el hardware no inicia. |
| Mundi Classic | OkHttp en directo, HTTP de Media3 en VOD, búfer inicial de 1000 ms en vivo y MediaCodec primero, con FFmpeg de NextLib si el hardware no inicia. |
| Automático · Mundi | Comienza en Fast y puede probar Classic ante un fallo inicial. |
| Mundi Live+ | Perfil de Media3 con tres retornos al directo y recuperación del presupuesto de reintentos tras un minuto estable. MediaCodec primero; NextLib FFmpeg si el hardware no inicia. |

Desde 0.1.43 todos los lectores Media3 (0, Fast, Classic, automático, Live+, NextLib, TiVi y OttN) usan `NextRenderersFactory`. TiVi limita FFmpeg de NextLib al audio y no añade el renderer de vídeo por software. Desde 0.1.49 `EXTENSION_RENDERER_MODE_ON` deja MediaCodec primero en todos esos lectores, incluido NextLib, Classic y audio por software. `EXTENSION_RENDERER_MODE_PREFER` queda para **Preferir vídeo por software** y para el reintento tras un fallo de decodificador. Los reintentos activan siempre el respaldo entre decodificadores. El APK ya no incluye Jellyfin `libffmpegJNI.so`. Media3 también admite SmoothStreaming. El nombre del decodificador activo se consulta en Diagnóstico. El modo automático de Mundi es diferente de heredar el lector del proveedor. Los accesos de Directo permiten navegar sobre el vídeo sin volver al catálogo.

## Inicio del directo en 0.1.21

La edición completa selecciona VLC una vez al abrir cada perfil tras la actualización. Para dar prioridad al canal y al proveedor, desactiva Priorizar lector global. Puedes volver a seleccionar Media3 o Android. Para el archivo de la guía se usa Media3.

Con lector fijo, la selección global explícita tiene prioridad sobre preferencias guardadas por canal y proveedor. Un error mantiene el lector manual elegido durante los reintentos. Solo Automático permite pasar de Fast a Classic. El número de reintentos es configurable entre 0 y 30. La espera inicial admite 5, 8, 12 o 20 segundos.

**Lite** se compila con `./gradlew -Plite assembleRelease`. Comparte paquete y certificado con la edición completa. Se excluyen las bibliotecas nativas de VLC y de libmpv. Se conservan Media3, Android, RTMP y NextLib. En Lite, los valores de lector VLC o MPV guardados se omiten al resolver el motor. Ambas ediciones son alternativas para una misma instalación. Exporta el perfil antes de cambiar de edición. Desde 0.1.42 el APK universal y Lite solo empaquetan `armeabi-v7a` y `arm64-v8a`.

## Prueba si el vídeo se queda fijo y sin audio

1. Comprueba que **Solo audio** está desactivado. Abre el canal y usa **Diagnóstico** dos veces. Compara los contadores de vídeo y audio.
2. Mantén pulsado el canal y selecciona **Lire avec VLC**. En el lector VLC, pulsa MENU para mostrar u ocultar los controles. Prueba la pista de audio. Con Atrás se vuelve al catálogo.
3. Si VLC funciona, selecciónalo como lector del canal. Si se entrecorta, prueba el modo Velocidad de VLC. La preferencia cambia el filtro de bucle de decodificación de FFmpeg cuando ese decodificador lo permite.
4. Si necesitas la mejora de voces, vuelve a Media3 y desactiva Audio compatible sin efectos. La mejora consiste en filtrado y compresión. No aísla voces de una mezcla.

Los archivos catch-up que se abren desde la guía usan Media3. El lector por canal se guarda localmente por identificador de fila y no se transfiere entre equipos. Al seleccionar repetidamente proveedores conviene comprobar las excepciones. Todos los motores operan dentro de la aplicación. La opción de reproductor externo es independiente.

## Referencias

Las imágenes de carpetas ARMv7, ARM64 y x86_64 etiquetadas como OTT 1.7.6.1 muestran libffmpegJNI.so, librtmp-jni.so, libchelper.so y libzstd-jni-1.5.7-4.so. Los nombres indican componentes nativos, pero no identifican el motor principal, sus parámetros ni sus códecs. No se copiaron binarios de OTT ni de TiviMate. Mundi obtiene sus dependencias de Maven Central y Google Maven. El soporte RTMP de Media3 usa el módulo AndroidX y su dependencia de Ant Media.

En las capturas identificadas por el usuario como TiviMate 5.0.3 para ARMv7 y ARM64 se ven libavutil.so, libffmpegJNI.so y librtmp-jni.so. La biblioteca de utilidades libavutil pertenece a FFmpeg. Estas coincidencias no demuestran que los dos productos tengan igual implementación ni que sea posible reutilizar sus ficheros.

Se inspeccionó la biblioteca libvlc.so del APK ARM64 publicado de Mundi 0.1.15. Contiene referencias a libavcodec y a avcodec_find_decoder, y la descripción de los decodificadores FFmpeg de VLC. Es una ruta de decodificación distinta de una extensión FFmpeg para Media3. La presencia de un decodificador no prueba que se haya utilizado para una señal concreta.
