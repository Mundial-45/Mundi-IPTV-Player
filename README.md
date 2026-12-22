# Mundi IPTV Player

![Mundi](app/src/main/res/drawable/banner.png)

**[Descargar APK universal 0.1.16](https://github.com/Mundial-45/Mundi-IPTV-Player/releases/download/v0.1.16/app-universal-debug.apk)** · [ARM de 32 bits](https://github.com/Mundial-45/Mundi-IPTV-Player/releases/download/v0.1.16/app-armeabi-v7a-debug.apk) · [ARM64](https://github.com/Mundial-45/Mundi-IPTV-Player/releases/download/v0.1.16/app-arm64-v8a-debug.apk)

[Editar una fuente y elegir un lector por proveedor](docs/PROVEEDORES.md)

[Cómo elegir Media3, Android o VLC](docs/LECTORES.md)

[Comparación funcional con OTT Navigator 1.7.6.1](COMPARATIVA.md) · [Guía de ajustes y mando](AJUSTES.md)

[Comparación con las 35 capturas móviles](docs/ott-navigator-references/MOVIL.md)

[177 capturas de Mundi](docs/screenshots/v0.1.16/README.md) · [Revisión de los 80 puntos](docs/ott-navigator-references/RESULTADOS.md) · [Referencias visuales](docs/ott-navigator-references/FUENTES.md)

Si el vídeo queda fijo y sin audio, mantén pulsado el canal y selecciona **Reproducir con Android**. Consulta también [los controles y el diagnóstico](AJUSTES.md#reproducción-y-diagnóstico-en-0112).

Reproductor Android para contenido propio o autorizado. Requiere Android 8 o posterior. Versión preliminar, sin listas incluidas, publicidad propia, suscripciones, servidores propios ni grabación. Lee [el estado de las funciones](PROGRESS.md) antes de usarlo con un proveedor.

[Descargas y sumas SHA-256](https://github.com/Mundial-45/Mundi-IPTV-Player/releases) · [Compilaciones](https://github.com/Mundial-45/Mundi-IPTV-Player/actions) · [Dependencias](DEPENDENCIES.md) · [Pruebas TCL](QA.md)

## Añadir una lista M3U por URL

1. Abre **Fuentes → Añadir → M3U / M3U8 · URL**. En francés, el recorrido es **Sources → Ajouter → M3U / M3U8 · URL**.
2. Asigna un nombre y pega el enlace completo, incluido el protocolo que proporciona el servicio. No hace falta una extensión de archivo. El enlace puede contener credenciales. Usa HTTPS si lo admite el proveedor.
3. **Mostrar URL** o **Afficher l’URL** permite revisar el texto. Las marcas que lo ocultan no forman parte del enlace. Ocúltalo antes de enviar capturas.
4. Deja **Ajustes avanzados** cerrado salvo que necesites indicar User-Agent o Referer. Guarda con **Guardar** o **Enregistrer**.
5. Tras importar, comprueba los contadores de directo y VOD. **Continuar** o **Reprendre** solo muestra vídeos ya iniciados que tienen una posición guardada.

Desde 0.1.9 puedes conservar el enlace de distribución original si el servidor responde con HTTP 302. Mundi sigue hasta cinco redirecciones HTTP 301, 302, 303, 307 y 308, incluido el paso a HTTPS. Los canales con rutas relativas se resuelven desde la dirección final de la lista. Al actualizar, la aplicación vuelve a solicitar el enlace original. Evita guardar el enlace temporal de destino como proveedor.

Por seguridad, la aplicación rechaza una redirección de HTTPS a HTTP y no reenvía las cabeceras personalizadas a otro servidor. Si el destino devuelve una página de inicio de sesión o una lista vacía, el aviso corresponde a esa respuesta final. No publiques tu enlace ni los datos del proveedor.

Si falla, revisa el aviso dentro del formulario. Si aparece HTTP 401 o 403, comprueba si el proveedor permite el acceso. HTTP 404 indica que no encontró ese recurso. Con HTTP 429 espera antes de repetir. Una página web en lugar de la lista puede indicar que se pegó el enlace del panel del proveedor. Para informar de un error basta comunicar el aviso y el código HTTP. No compartas el enlace privado.

## Pasar a 0.1.16

La firma de depuración de 0.1.16 difiere de 0.1.15. Si tienes una versión anterior, exporta cada perfil y comprueba la copia en otro equipo antes de desinstalar. Para conservar datos con futuras actualizaciones se necesita una firma estable. Los ajustes nuevos adoptan sus valores iniciales cuando la copia no los incluye. El PIN y las reglas locales requieren configuración manual.

## Actualizar desde 0.1.5

Los certificados de las descargas debug de 0.1.5 y 0.1.6 son diferentes. Android rechazará instalar una encima de otra. Exporta cada perfil con su contraseña y guarda las copias fuera de los datos de la aplicación. Comprueba que se pueden leer en otro dispositivo antes de eliminar la instalación anterior. Una vez instalada la 0.1.6, crea los perfiles de destino y restaura cada copia por separado. La restauración sustituye los datos del perfil activo. Conserva las copias hasta comprobar listas, favoritos y ajustes.

## Instalación en TCL y Android

1. Empieza por el APK universal. Las tres variantes usan el mismo código Kotlin sin bibliotecas nativas propias. Para conocer las ABI del sistema ejecuta `adb shell getprop ro.product.cpu.abilist`.
2. En Windows, compara `Get-FileHash .\app-universal-debug.apk -Algorithm SHA256` con SHA256SUMS de la misma versión. La suma comprueba la descarga. No garantiza por sí sola el origen.
3. Puedes copiar el APK a una memoria USB y abrirlo en el televisor con un gestor de archivos. Autoriza temporalmente la instalación desde esa aplicación.
4. Si el TCL permite depuración por red, habilítala en Opciones de desarrollador solo en una red privada y acepta la huella de tu equipo. Con Android SDK Platform Tools en PATH ejecuta lo siguiente, sustituyendo IP_DEL_TV por la IP del televisor.

```powershell
adb connect IP_DEL_TV:5555
adb devices
adb install -r .\app-universal-debug.apk
adb shell am start -n com.mundi.iptvplayer/.Main
adb disconnect IP_DEL_TV:5555
```

Desactiva la depuración al terminar. Las firmas debug de distintos equipos o ejecuciones pueden cambiar. Si Android indica INSTALL_FAILED_UPDATE_INCOMPATIBLE, conserva la instalación y exporta cada perfil antes de valorar una desinstalación. Desinstalar elimina la base local y su clave. Las primeras versiones sin exportación requieren reconfigurar las fuentes.

## Primer uso

Consulta la [guía de los 112 ajustes, teclas y control parental](AJUSTES.md). Las copias anteriores se pueden importar. Vuelve a configurar el PIN y los bloqueos en cada instalación.

- En **Fuentes** añade una URL de lista M3U, un documento local o una URL directa de emisión. Para HLS con manifiesto maestro usa la opción de canal directo. Las rutas relativas de listas remotas se resuelven respecto a la URL de la lista.
- Para Xtream escribe la URL base con esquema y puerto, usuario y contraseña. Elige API de directo, API de películas o la lista get.php. Los catálogos se añaden por separado. Importa XMLTV o XMLTV.gz en el menú de cada fuente. El identificador tvg-id debe coincidir con channel en la guía.
- Selecciona con OK. Mantén pulsada una fila para favoritos, renombrado, ocultación, guía o asociación manual. CH+/CH− recorren la página visible. Atrás abre el catálogo con el vídeo al lado. Menú abre controles durante la reproducción. En móvil usa Atrás y el botón Vídeo.
- **Audio** aplica un perfil al canal actual. Sin canal activo cambia el perfil predeterminado. Personalizado permite variar diez bandas, balance y compresión. Empieza con Voces claras a volumen bajo. Normal deja intacto el PCM estéreo. La mezcla de seis u ocho canales presupone orden frontal izquierdo, derecho, centro, LFE y envolventes. La salida comprimida directa al receptor puede omitir los efectos.
- **Perfiles** crea bibliotecas independientes con un PIN opcional común al dispositivo. Actualización automática revisa los proveedores activos y sus guías mientras la actividad existe. Los intervalos son 6, 12, 24 o 48 horas.
- **Exportar** guarda los datos del perfil actual en un documento cifrado. Usa una contraseña exclusiva de 12 caracteres o más. **Restaurar** reemplaza los datos del perfil seleccionado. Prueba primero en un perfil nuevo. Límite de lectura de 12 MiB cifrados. No borres el original sin verificar que puedes restaurar. Los permisos de archivos locales no se transfieren entre dispositivos.
- Usa HTTPS. HTTP expone el tráfico a la red. Android Keystore protege URL y cabeceras en reposo. Títulos, historial, identificadores y favoritos se guardan en la base privada sin cifrado adicional. Abrir un reproductor externo comparte la URL completa, incluidas posibles credenciales, con el reproductor elegido. No publiques registros que contengan URLs.

## Android Studio en Windows

En **Get from Version Control** pega `https://github.com/Mundial-45/Mundi-IPTV-Player.git`. Elige como destino la carpeta Mundi-IPTV-Player dentro de Adkar APP en tu escritorio. Abre la raíz que contiene settings.gradle.kts. Usa Android Studio Ladybug 2024.2.1 o compatible, Gradle JDK 17, SDK 35, Build Tools 34.0.0 y 35.0.0, Platform Tools. El Wrapper descarga Gradle 8.9. El proyecto fija AGP 8.7.3 y Kotlin 2.0.21. Sincroniza Gradle y elige app en Run.

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
.\gradlew.bat -PdeviceTest connectedDebugAndroidTest
.\gradlew.bat assembleRelease
```

La segunda orden necesita un dispositivo o un AVD API 26 encendido. Usa un emulador limpio para las pruebas. Encuentra los APK en app/build/outputs/apk. Para enviar modificaciones crea una rama desde main, usa Commit y luego Push desde Android Studio con tu cuenta GitHub. No añadas local.properties, archivos de firma ni datos de proveedores.

La opción Consultar versiones solicita a GitHub las últimas cinco publicaciones, muestra las notas y marca con ✓ la versión instalada si aparece. El botón GitHub abre la página de la versión elegida en un navegador externo.

## Firma y distribución

El flujo Android ejecuta pruebas JVM y compila debug en cada cambio de código en main. Publica versiones preliminares con gh release y sumas SHA-256. El flujo Android 8 se ejecuta por separado y no bloquea la publicación.

Genera una clave permanente en Android Studio mediante Generate Signed Bundle or APK. Conserva una copia privada fuera del repositorio. Configura en Settings → Secrets and variables → Actions los secretos KEYSTORE_BASE64 (archivo JKS en Base64), STORE_PASS, KEY_ALIAS y KEY_PASS. Para compilar localmente define KEYSTORE con la ruta del archivo y las otras tres variables en el entorno. Sin la clave la tarea release local produce un APK sin firmar. Usa siempre la misma clave para actualizaciones. La transición de debug a producción requiere migrar los datos.

## Límites de la reproducción diferida

Si la lista define catchup-source como URL HTTP o HTTPS absoluta, la guía permite pedir programas terminados de las últimas 24 horas o hasta 14 días según Ajustes. Se admiten las variables {utc}, {start}, {utcend}, {end}, {duration} y {lutc} en segundos. El proveedor decide si permite el acceso. La aplicación no captura emisiones. Tras restaurar una copia, actualiza la lista para recuperar las plantillas. El desplazamiento en directo depende de la ventana publicada por la fuente.
