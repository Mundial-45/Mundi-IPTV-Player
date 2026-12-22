# Validación en un TCL Android TV 8

Este protocolo describe ensayos pendientes en hardware. Los resultados del emulador no cubren la decodificación del televisor.

## Preparación

Instalar el APK universal desde la versión elegida y contrastar su SHA-256. Registrar la versión del APK y la plataforma sin incluir IP, MAC, identificador del equipo, listas, usuario, contraseña ni URL. Usar material generado o contenido propio con permisos suficientes. Efectuar las pruebas en un perfil temporal vacío.

```powershell
adb shell getprop ro.build.version.sdk
adb shell getprop ro.product.cpu.abilist
adb shell cat /proc/meminfo | Select-String 'MemTotal|MemAvailable'
adb shell am start -W -n com.mundi.iptvplayer/.Main
adb shell dumpsys meminfo com.mundi.iptvplayer
```

## Matriz de pruebas

| Área | Ensayo | Señal que verificar |
|---|---|---|
| Inicio | Medir cinco aperturas desde reposo y tras reiniciar | Registrar TotalTime, primer foco visible y memoria PSS |
| Importación | Servir una M3U propia con 100, 1.000 y 10.000 elementos y recargarla | Duración, RAM, duplicados, favoritos y estado tras cancelar la conexión |
| Mando | Probar OK prolongado, flechas, Atrás, CH+, CH−, anterior y Menú | Ningún foco perdido. Revisar los límites de página |
| Guía | Probar una XMLTV y la misma comprimida, con fechas UTC y offset local | Inicio y fin correctos, cambio de día y progreso |
| Emisión | Probar muestras HLS, DASH, RTSP y TS compatibles con el equipo | Anotar tiempo de primer fotograma, resolución y pistas disponibles |
| Recuperación | Interrumpir una fuente de prueba y restablecerla durante los reintentos | Registrar si vuelve la imagen y si se libera el reproductor al salir |
| Audio | Comparar fragmentos propios en estéreo y 5.1 con diálogo central | Evaluar inteligibilidad, clipping, carga, sincronía labial y efecto del passthrough |
| Continuidad | Cambiar de aplicación, volver y abrir otro VOD | Confirmar que no hay dos audios, comprobar posición y liberación |
| Perfiles | Crear dos perfiles. Exportar y restaurar sobre un tercero vacío | Aislamiento, contraseña incorrecta, integridad de favoritos y EPG |
| Sesión larga | Medir PSS al inicio, a los 15 minutos y tras dos horas de zapping | Registrar tendencia de memoria, bloqueos y cierre por el sistema |

Para probar un error de red, detén únicamente el servidor de pruebas que controles. Evita publicar volcados completos de logcat. Los errores de bibliotecas multimedia pueden incluir direcciones de emisión y credenciales.

## Casos añadidos para 0.1.6

1. Cambiar columnas, orden, tamaño de página y fuente con una lista grande. Probar foco y pulsación prolongada en primera y última fila.
2. Asignar un número a un canal, renombrar su categoría y vincularlo a una EPG. Actualizar con la misma URL de emisión y verificar persistencia.
3. Probar CH+/− en ambos sentidos, extremos sin bucle y con bucle. Comprobar qué teclas de color transmite el mando TCL.
4. Seleccionar una resolución preferida y probar pistas con más de un idioma. Validar Solo audio y la recuperación de la imagen al desactivarlo.
5. Con fuentes de prueba, configurar un PIN y bloquear canal y categoría. Comprobar que no aparecen por búsqueda, historial, favoritos ni acceso numérico. Salir y volver a entrar. Probar el bloqueo de un minuto tras cinco intentos fallidos.
6. Comprobar la restauración de una copia de 0.1.5 en otro dispositivo. Nunca desinstalar una versión con datos importantes sin comprobar la copia.

## Guía y reproducción en 0.1.7

1. Cargar una fuente con dos canales y programas de diferentes duraciones, incluyendo un programa iniciado antes de la hora visible. Contrastar anchuras, huecos, favoritos y cruce de medianoche en ventanas de una y cuatro horas.
2. Cambiar el reloj entre las cuatro esquinas, alternar segundos y seleccionar formato de 12 horas. Revisar legibilidad en 720p y 1080p.
3. Probar subtítulos de texto, imagen y vídeo con texto incrustado. Verificar qué ajustes respeta cada tipo.
4. Activar la espera de zapping, pulsar CH varias veces y comprobar que solo se solicita la última emisión. Confirmar que Atrás respeta la selección, también sin soporte de PiP.
5. Silenciar la vista previa y comprobar que al volver a pantalla completa se respeta el volumen interno. Ajustar el búfer de películas y comprobar el comportamiento de la siguiente apertura.

## Importación por URL en 0.1.8

Usar un servidor de pruebas local y rutas ficticias. Verificar en francés y español que el campo URL se oculta inicialmente y el conmutador mantiene el texto intacto. Consultar una ruta sin extensión que devuelva una lista de prueba y comprobar los contadores. Repetir desde Continuar y comprobar que la vista cambia al catálogo correspondiente. Probar respuestas HTML, una lista vacía, errores HTTP y GZIP. Revisar que el formulario conserva los datos y que los mensajes no incluyen el enlace. Una recarga fallida debe conservar el catálogo anterior.

## Redirecciones en 0.1.9

Usar un servidor propio de prueba que devuelva 302 con Location relativo hacia otra carpeta y, en el destino, una lista con rutas relativas. Confirmar que se guarda la dirección del canal resuelta desde esa carpeta. Verificar que la recarga solicita de nuevo la dirección original. Probar también subida de HTTP a HTTPS con certificado válido, destino ausente, bucle, cambio de servidor y rechazo de HTTPS a HTTP. No registrar enlaces de proveedores.

## Versión 0.1.12

El código de aplicación corresponde a c44770b. Las revisiones desde 3020550 hasta f782e97 modifican solo el mecanismo de prueba y CI. La ejecución [de compilación](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51001083131) publicó los APK. Las tres descargas superaron sha256sum y apksigner verify. Tienen el mismo SHA-256 porque este paquete no incluye bibliotecas nativas diferenciadas. El manifiesto declara minSdk 26. La firma de depuración difiere de 0.1.9, 0.1.10 y 0.1.11.

- SHA-256 universal, ARMv7 y ARM64 `8744a7d6b4289c5f105e263920bd4d56fa0b534142c5c86b39266e49b4aa18c5`.
- Compilación local debug, release sin firmar y pruebas de instrumentación compiladas. 24 pruebas JVM sin fallos. Lint debug con 0 errores y 33 advertencias.
- [Primera ejecución del emulador](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51001083156). El XML registra cinco pruebas correctas. Falló la etapa adicional de capturas porque UiAutomation devolvió null.
- VideoTest utiliza exclusivamente el servidor local de prueba y segmentos AVC/AAC sintéticos del APK de instrumentación. Exige 30 fotogramas, 10 búferes de audio y 2500 ms de avance en Media3. En VideoView comprueba reproducción activa y avance de 1000 ms. No mide la salida de los altavoces ni acredita continuidad prolongada.
- La prueba ampliada usa eventos D-pad, OK, INFO y Atrás combinados con llamadas directas a pantallas. Los nombres de archivo indican el paso solicitado. La imagen y el estado de foco deben revisarse antes de dar el paso por válido. El script ci/screens.sh borra datos del paquete entre escenarios y está reservado para emuladores desechables de CI.
- [Captura con superficie de emulador predeterminada](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51001263479). Las tres repeticiones terminaron correctamente pero los JPEG medían 640 × 320 o 320 × 640. Se excluyeron de la evidencia de alta resolución. Además el teclado consumía Atrás y dejaba formularios sobre el vídeo. La prueba se modificó para cerrar el formulario tras el teclado y verificar las dimensiones de cada imagen.
- [Matriz de Android 8 x86](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51002259138). En cada AVD pasaron cinco pruebas instrumentadas. También pasaron las tres repeticiones de VideoTest con capturas. Se comprobaron 32 archivos por escenario. UiAutomation introdujo márgenes negros en las capturas apaisadas. Se conserva esa ejecución en las ramas de evidencia para distinguirla de la captura directa posterior.
- [Ejecución final con screencap](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51002972758). Cinco pruebas correctas por emulador y tres recorridos adicionales correctos. [96 capturas](docs/screenshots/README.md) revisadas en hojas de contacto. Las tomas horizontales ocupan la pantalla y el vídeo se ve sin formularios superpuestos. En 720p y vertical la cuadrícula muestra canales. En 1080p solo se capturó la cabecera. La prueba de tabla local encontró el canal en ambos AVD pero el momento exacto de carga de la cuadrícula requiere una comprobación independiente. No se demostró continuidad al terminar el clip de ocho segundos.

## Revisión con LibVLC

Pruebas locales de e50b4c9 con JDK 17 y SDK 35. Compilaciones debug, APK de instrumentación y release sin firma de producción correctas. Lint debug con 0 errores y 38 advertencias. 30 pruebas JVM aprobadas. Entre ellas se comprueba que las 112 claves se alcancen desde la raíz de preferencias sin ciclos, los límites del lector M3U, el filtrado de prefijos, la omisión temporal de canales y la importación RTMP. Las pruebas JVM no reproducen una emisión RTMP.

La prueba de transferencia escribe en el archivo cifrado el último valor admitido de cada preferencia, excepto columnas que se fija en tres y el temporizador que se omite de la restauración. Se verifican los valores después de restaurar. Esto comprueba persistencia de claves, no el efecto visual de todas las combinaciones.

[Compilación 0.1.15](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51008135730). APK descargados desde Releases y verificados con SHA256SUMS, apksigner y aapt. Los tres declaran API mínima 26. El universal incluye ARMv7, ARM64, x86 y x86_64. Se verificaron los paquetes individuales de ARMv7 y ARM64. Los certificados de 0.1.12, 0.1.13 y 0.1.14 son diferentes del de esta versión. Exportar antes de desinstalar.

| Variante | SHA-256 |
|---|---|
| app-arm64-v8a-debug.apk | `5fe073a50fbe81991b697413ce65ec3039fdf573f89e540abdb7744cb192af99` |
| app-armeabi-v7a-debug.apk | `d88cd68f1dc59756fbac11ca0b59662a0594ddbfb041cef1a5b6ab51d05954f8` |
| app-universal-debug.apk | `3eed79b55aecf71a2e262c52b504998ae0831a7aed74db79f3af626d49407049` |

[Android 8 API 26, x86](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51008135869). Cada AVD completó cinco pruebas sin errores ni omisiones. Los tres recorridos adicionales de VideoTest también terminaron correctamente. Se archivaron [55 capturas por configuración](docs/screenshots/v0.1.15/README.md). La cuadrícula esperó la presencia de Zeta antes de tomar la imagen, con un límite de cinco segundos. A 1080p ya se ven filas. El selector muestra los tres lectores y VLC reproduce el patrón en movimiento.

Se verificaron los umbrales de Media3 y VideoView descritos anteriormente y, en LibVLC, reproducción activa, tiempo igual o superior a 1000 ms y recuentos positivos de pistas de audio y vídeo. Los recuentos no certifican volumen audible. Los recorridos combinan entrada D-pad con apertura programática de páginas. No acreditan la operación manual de cada ajuste, el comportamiento de una lista privada ni ejecución física en ARM o TCL. Hubo avisos al guardar la caché remota de Gradle después de las pruebas, sin alterar los resultados.

## 0.1.16 · Propiedades del proveedor

La revisión 60828a3 compila en debug y en release sin firma de producción. Lint debug registró 0 errores y 38 advertencias. Pasaron 32 pruebas JVM. Se verificaron la prioridad del lector, la validación de nombres y valores de cabeceras, el rechazo de duplicados y el descarte de las cabeceras al redirigir a otro servidor. [Compilación CI](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51048417894).

[Android 8 en dos AVD x86](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51048417872). Cada emulador superó las cinco pruebas instrumentadas sin errores ni omisiones. Se verificó la restauración de lector, lista plana, cabecera y quinta URL XMLTV, así como la carga de dos guías y el desplazamiento de 30 minutos. Las tres repeticiones adicionales de VideoTest terminaron correctamente. Se verificaron las dimensiones de 177 capturas y se inspeccionaron los menús de fuente en las tres configuraciones. Queda por probar el cambio de lector de una lista privada en un dispositivo ARM real.

Se verificaron los tres APK publicados con apksigner, aapt y SHA256SUMS. Tienen versión 0.1.16 y minSdk 26. La clave de depuración cambió respecto a 0.1.15.

## 0.1.17 · Actualización sin desinstalar

[Publicación verificada](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51059407911). Las tres descargas superaron la comprobación de SHA256SUMS y apksigner. La huella del certificado coincide con ci/signing.sha256 en las tres arquitecturas y en una compilación de prueba independiente con versionCode 18.

[Prueba en Android 8 x86](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51059903115). Se instaló y abrió la release universal 17, se configuró la operación de sistema VIBRATE en ignore y se instaló la compilación 18 con adb install -r. El sistema registró el cambio de versionCode 17 a 18 sin cambiar userId ni firstInstallTime. Se conservó VIBRATE y la actividad se abrió nuevamente. No se usaron listas privadas ni se probó una migración de datos del proveedor. La compilación de prueba 18 no es una versión publicada. La 0.1.16 de depuración tiene un certificado diferente.

## 0.1.20 · Mando configurable

La revisión f2fe0ac pasó 32 pruebas JVM. Lint debug registró 0 errores y 38 advertencias. [Compilación en GitHub](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51073414027). Los tres APK locales superaron la comprobación de paquete, versión, certificado y API mínima.

Prueba pendiente en TCL con un perfil temporal. Asignar pausa a OK y silencio a OK largo, cerrar y abrir Mundi y verificar los dos gestos. Mantener pulsado hasta oír el cambio y comprobar al soltar que el vídeo sigue avanzando. Navegar por el catálogo con las flechas y entrar en el menú con INFO. Alternar el paso de 0–9 al sistema y restaurar el mando. Verificar que se mantienen el lector, el canal favorito y el proveedor. Repetir con las teclas de color que entregue el televisor.

[Actualización firmada en Android 8 x86](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51073577067). Se instaló la versión 17 universal, se abrió y se cambió VIBRATE a ignore. La instalación con adb install -r de la 20 universal conservó userId, firstInstallTime y VIBRATE. La aplicación volvió a abrirse. El APK de destino se comprobó por SHA-256 antes de instalar. No se usaron proveedores privados.

En el primer recorrido de [Android 8](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51072134799), la fuente del sistema carecía de dos símbolos de color. La revisión f2fe0ac usa nombres traducidos en las cuatro teclas. La prueba de transferencia exporta e importa todos los valores de mando en un perfil temporal. Se ejercita el botón azul y se asignan temporalmente pausa y silencio a OK en VideoTest. Se inyectan marcas de tiempo de 10 y 2000 ms. No se mide la latencia de un mando físico.

[Verificación final de f2fe0ac en Android 8 x86](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51073413924). Pasaron 5 pruebas en cada AVD, sin errores ni omisiones. También pasaron los tres recorridos de VideoTest con capturas en 720p, 1080p y móvil vertical. Se inspeccionaron [nueve capturas del mando](docs/screenshots/v0.1.20/README.md) y se comprobó la legibilidad de los cuatro nombres de color.

[Publicación 0.1.20](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51074532747). Se descargaron las tres variantes de GitHub Releases. Sus SHA-256 coincidieron con el manifiesto local y apksigner verificó el certificado estable en las tres.

## 0.1.21 · Lectores y mando

Las primeras pruebas de zapping en Android Player fallaron en la espera del segundo canal. En 6fac0a2 se separó la apertura del controlador nativo del inicio de la reproducción. El escenario espera el foco de cada ventana antes de enviar las teclas.

[Actualización Android 8 x86](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51096273803). Se comprobó el SHA-256 de los dos APK y se instaló la versión universal 20, luego la universal 21, Lite 21 y de nuevo la universal 21 con adb install -r. Se comprobó la identidad de instalación al actualizar y al pasar a Lite, el arranque en las cuatro instalaciones y la conservación del ajuste VIBRATE. No se usaron listas privadas.

Las pruebas de reproducción se sirven desde un servidor HTTP local con una señal HLS generada. Para probar el mando se asignan OK, abajo, arriba y A a Directo. Con cada lector se envían derecha e izquierda y se verifica la reproducción del destino, además de volver a la lista con las cuatro teclas. La prueba de fallo de la edición completa sirve una primera respuesta inválida a Media3 y vuelve a servir HLS válido para VLC.

[Android 8 en 6fac0a2](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51095995298). Los tres trabajos pasaron las cinco pruebas cada uno. Se probaron Media3 y Android en Lite y los tres motores en los dos AVD de la edición completa. También pasaron los tres recorridos adicionales con capturas. Pasaron 32 pruebas JVM y lintDebug informó de 0 errores y 38 advertencias. El fallo sintético cubre una respuesta inválida, no todos los códecs, errores de red o demoras del proveedor.

[Publicación 0.1.21](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51097212756). Las cuatro descargas y SHA256SUMS coincidieron byte por byte con los archivos locales verificados.

## 0.1.24 · Directo sobre vídeo

Se ejecutaron 32 pruebas JVM. Lint debug informó de 0 errores y 38 advertencias. [Compilación en GitHub](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51140537374) tras reintentar una respuesta HTTP 429 de Maven Central.

[Instalación en Android 8 x86](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51140973036). Se comprobó el SHA-256 de ambas ediciones y se instaló la versión 20, se actualizó a la 24 universal, se pasó a Lite 24 y se volvió a la 24 universal con adb install -r. El ensayo comprueba la identidad de instalación, un ajuste de sistema y el arranque. No incluye credenciales reales.

[Pruebas instrumentadas](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51140537347) en Android 8 x86. Las cinco pruebas pasaron en cada uno de los tres trabajos, incluidos Lite y los dos emuladores de la edición completa. Se verificaron los lectores disponibles en cada edición y los perfiles Fast, Classic y automático con dos canales HLS sintéticos. Se enviaron derecha e izquierda, además de OK, abajo, arriba y A asignados a Directo. Con el panel abierto se verificaron dos filas, la identidad del reproductor y un avance de más de 100 ms. Atrás cerró el panel y se comprobó la reproducción. Classic informó de un decodificador FFmpeg y búferes de audio renderizados. Con una respuesta HLS inválida se verificó el paso del modo automático a Classic y de Media3 estándar a VLC en la edición completa.

Capturas reales del panel con Media3 en [720p](docs/screenshots/v0.1.24/720x1280-1.jpg), [1080p](docs/screenshots/v0.1.24/1080x1920-1.jpg) y [móvil](docs/screenshots/v0.1.24/720x1280-0.jpg). No se midió la velocidad relativa frente a otros reproductores ni se validaron todas las combinaciones de códecs, proveedores y hardware.

[Publicación 0.1.24](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51141818919). Los cuatro APK descargados y SHA256SUMS coincidieron byte por byte con los archivos locales verificados.

## 0.1.25 · Guía junto a Directo

[Compilación en GitHub](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51156970639). Pasaron 32 pruebas JVM y lintDebug indicó 0 errores y 38 advertencias. [Actualización firmada](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51157110606) en Android 8 x86 de la 0.1.24 a la 0.1.25, seguida de instalación Lite y vuelta a la completa sin desinstalar. Se comprobaron los hashes, arranque, identidad de instalación y un ajuste del sistema.

En la [primera ejecución](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51154026568) se cerró el proceso del emulador de 720p durante VideoTest sin traza que identificase el origen. El caso de 1080p y Lite pasaron. En c4b1813 se desconectan las vistas y se espera de forma asíncrona al cierre de VLC antes de inicializar el siguiente lector. El flujo de CI captura también el registro de fallos del emulador cuando falla la instrumentación. No se pudo atribuir de forma concluyente el cierre a VLC.

En otra ejecución se registró un fallo nativo de EGL en el hilo de vídeo de VLC en el emulador. En cec7e62 se cambió el orden para detener VLC antes de separar su superficie y esperar a su cierre antes de iniciar el nuevo lector. [Repetición tras el cambio](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51155874188). Queda pendiente comprobar el comportamiento del controlador gráfico del TCL real.

[Resultados finales de Android 8](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51156970418) y [capturas](docs/screenshots/v0.1.25). Pasaron los tres trabajos, incluidos los recorridos de pantalla en horizontal a 720p y 1080p y en vertical a 720p. Se usaron canales sintéticos, con y sin programación. Las pruebas verifican el avance de reproducción, la segunda línea, el detalle y los cuatro siguientes, y la vuelta al grupo activo. El catálogo principal reserva la columna de guía para paneles de 600 dp o más.
