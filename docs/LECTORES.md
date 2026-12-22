# Lectores internos

[Configurar el lector por proveedor](PROVEEDORES.md)

**Ajustes → Reproductor → Lector interno** cambia el motor al abrir la próxima emisión. En francés, **Réglages → Lecteur → Lecteur interne**. En un canal, mantén pulsado y elige **Lector interno**. **Auto** quita la excepción del canal y vuelve al valor del proveedor o, si es automático, al valor del perfil. **Reproductor → Preferencias de códecs → Recordar lector por canal** permite guardar la elección hecha en ese selector. Las acciones directas **Reproducir con Android** y **Reproducir con VLC** son temporales.

| Motor | Uso | Límites de esta revisión |
|---|---|---|
| Media3 · ExoPlayer | Predeterminado en Lite. HLS, DASH, RTSP, TS y archivos compatibles. Controles de Mundi, filtros PCM, guía, reintentos, vista previa y PiP. | Códecs según el dispositivo. Para comprobar un bloqueo, probar sin efectos y consultar Diagnóstico. |
| Android · MediaPlayer | VideoView con controles nativos. Usa los códecs del sistema. | Puede fallar con los mismos formatos que el hardware de Media3. Sin filtros de voz de Mundi. |
| VLC · LibVLC | Predeterminado en la edición completa desde 0.1.21. Motor de VideoLAN integrado. No requiere instalar otra aplicación. Selección de audio y subtítulos, formato, pausa, saltos en medios que admitan búsqueda y ajuste del desfase de audio. | Sin ecualizador de Mundi, vista previa ni PiP propios. Puede necesitar más memoria y CPU. |

## Perfiles de Media3 desde 0.1.24

En **Ajustes → Reproductor → Lector interno** hay tres perfiles adicionales. Comparten Media3 1.5.1. Son configuraciones propias de Mundi. La edición completa conserva VLC como valor inicial.

| Perfil | Red y reproducción |
|---|---|
| Mundi Fast | OkHttp con conexiones reutilizables, inicio del directo a partir de 450 ms de datos y recuperación a partir de 1200 ms. Son umbrales de búfer, no tiempos de arranque garantizados. |
| Mundi Classic | HTTP de Media3, búfer inicial de 900 ms y preferencia por el decodificador de audio FFmpeg en formatos compatibles. |
| Automático · Mundi | Comienza con la configuración Fast. Si está activado el cambio al fallar el inicio, prueba Classic y después VLC en la edición completa. Lite termina en Classic. |

Media3 también admite SmoothStreaming y el decodificador FFmpeg de audio como alternativa en los otros perfiles. El nombre del decodificador activo se consulta en Diagnóstico. Los formatos de vídeo siguen dependiendo de los decodificadores disponibles. El modo automático de Mundi es diferente de heredar el lector del proveedor. Los accesos de Directo permiten navegar sobre el vídeo sin volver al catálogo.

## Inicio del directo en 0.1.21

La edición completa selecciona VLC una vez al abrir cada perfil tras la actualización. Las excepciones de canal y proveedor siguen teniendo prioridad. Puedes volver a seleccionar Media3 o Android. Para el archivo de la guía se usa Media3.

En **Ajustes → Reproductor**, **Cambiar lector si falla el inicio** y **Espera inicial** controlan el cambio automático. Si un directo no alcanza el estado preparado en Media3 o Android, la edición completa prueba VLC una vez. La edición Lite permite pasar de Android a Media3. El límite inicial es de 8 segundos y se puede elegir 5, 8, 12 o 20. Media3 comprueba el estado cada dos segundos. El límite mide la preparación del lector. No garantiza una imagen en ese plazo. Ante un contenedor desconocido en una URL HTTP sin indicación HLS, Media3 vuelve a intentarlo como HLS. Los fallos posteriores a la preparación tienen un tratamiento distinto. Se mantienen los reintentos y el control de bloqueo de Media3.

**Lite** se compila con `./gradlew -Plite assembleRelease`. Comparte paquete y certificado con la edición completa. Se excluyen las bibliotecas nativas de VLC y se conservan Media3, Android y RTMP. En Lite, los valores de lector VLC guardados se omiten al resolver el motor. Ambas ediciones son alternativas para una misma instalación. Exporta el perfil antes de cambiar de edición.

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
