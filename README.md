# Mundi IPTV Player

![Mundi](app/src/main/res/drawable/banner.png)

[Licencia GPLv3](LICENSE) · [Dependencias](DEPENDENCIES.md) · [Lectores](docs/LECTORES.md) · [Ajustes](AJUSTES.md) · [Historial](CHANGELOG.md)

Reproductor Android para contenido propio o autorizado. Versión **0.1.43** (`versionCode` 43), preliminar. Requiere Android 8 o posterior (`minSdk` 26). El usuario aporta sus propias listas. La aplicación carece de publicidad propia, suscripciones, servidores propios y grabación. Consulta [el estado de las funciones](PROGRESS.md) antes de usarlo con un proveedor.

La interfaz está en español, francés, inglés y árabe, con diseño RTL en árabe.

## Descargas

**[APK completo 0.1.43](https://github.com/Mundial-45/Mundi-IPTV-Player/releases/download/v0.1.43/app-universal-release.apk)** · LibVLC, NextLib, MPV, Media3 y Android.

**[APK Lite 0.1.43](https://github.com/Mundial-45/Mundi-IPTV-Player/releases/download/v0.1.43/app-lite-release.apk)** · Media3, NextLib y Android, sin LibVLC ni MPV.

Ambas ediciones empaquetan `armeabi-v7a` y `arm64-v8a`. Comparten el mismo paquete `com.mundi.iptvplayer` y el mismo certificado. Instala una sola edición.

[Todas las publicaciones y notas](https://github.com/Mundial-45/Mundi-IPTV-Player/releases) · [Compilaciones](https://github.com/Mundial-45/Mundi-IPTV-Player/actions) · [Pruebas TCL](QA.md)

### Sumas SHA-256 de 0.1.43

| Archivo | SHA-256 |
|---|---|
| `app-universal-release.apk` | `d2de18ac9a171fc1736f65f03a92ee870517695a47342f9f029e156db89115b2` |
| `app-lite-release.apk` | `ab64996ef23e77349a278c7c084784b9c59e1b2af27a941452d870c3d26f6a7d` |

Certificado permanente SHA-256: `9cf342e551f8fb269b32c253e97d8eee9842b65e7e0bc23a159d0e811bc400b3`. Detalle en [docs/FIRMA.md](docs/FIRMA.md).

## Ediciones y lectores

| Edición | Lectores | ABI |
|---|---|---|
| Completa | Media3 (incluye Fast, Classic, automático y Live+), Android, LibVLC, NextLib · FFmpeg y MPV · libmpv | `armeabi-v7a`, `arm64-v8a` |
| Lite | Media3 (incluye Fast, Classic, automático y Live+), Android y NextLib · FFmpeg | `armeabi-v7a`, `arm64-v8a` |

En la edición completa el lector inicial es VLC. En Lite es Media3. Lite oculta VLC y MPV; si un perfil los tenía guardados, vuelve a Media3. Cómo elegir y cambiar de lector: [docs/LECTORES.md](docs/LECTORES.md) y [docs/PROVEEDORES.md](docs/PROVEEDORES.md).

Si el vídeo queda fijo y sin audio, mantén pulsado el canal y prueba **Reproducir con Android** o cambia de lector. Controles y diagnóstico: [AJUSTES.md](AJUSTES.md#reproducción-y-diagnóstico-en-0112).

## Instalación

1. Descarga el APK de la edición elegida. Para conocer las ABI del sistema ejecuta `adb shell getprop ro.product.cpu.abilist`. Las ABI empaquetadas son `armeabi-v7a` y `arm64-v8a`.
2. Compara la suma SHA-256 del archivo con la tabla anterior. La suma comprueba la integridad de la descarga.
3. Puedes copiar el APK a una memoria USB y abrirlo en el televisor con un gestor de archivos. Autoriza temporalmente la instalación desde esa aplicación.
4. Si el TCL permite depuración por red, habilítala en Opciones de desarrollador solo en una red privada y acepta la huella de tu equipo. Con Android SDK Platform Tools en PATH:

```powershell
adb connect IP_DEL_TV:5555
adb devices
adb install -r .\app-universal-release.apk
adb shell am start -n com.mundi.iptvplayer/.Main
adb disconnect IP_DEL_TV:5555
```

Desactiva la depuración al terminar. Desde 0.1.17 las versiones release usan la misma firma y se instalan encima. Si Android indica `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, exporta cada perfil antes de valorar una desinstalación.

### Firma permanente desde 0.1.17

Si todavía tienes una versión debug anterior, exporta cada perfil, comprueba la copia y desinstala esa edición. Android exige esa desinstalación al cambiar de certificado. Instala el APK release, restaura las copias y vuelve a configurar el PIN y las reglas locales. Las versiones release posteriores se instalan encima y conservan los datos.

## Añadir una lista M3U por URL

1. Abre **Fuentes → Añadir → M3U / M3U8 · URL**. En francés: **Sources → Ajouter → M3U / M3U8 · URL**.
2. Asigna un nombre y pega el enlace completo, incluido el protocolo. La extensión de archivo es opcional. El enlace puede contener credenciales. Usa HTTPS si el proveedor lo admite.
3. **Mostrar URL** o **Afficher l’URL** permite revisar el texto. Ocúltalo antes de enviar capturas.
4. Deja **Ajustes avanzados** cerrado salvo que necesites User-Agent o Referer. Guarda con **Guardar** o **Enregistrer**.
5. Tras importar, comprueba los contadores de directo y VOD. **Continuar** o **Reprendre** solo muestra vídeos ya iniciados con posición guardada.

También puedes añadir una lista desde un documento local, una imagen QR o la cámara, y una URL directa de emisión. Para Xtream indica URL base, usuario y contraseña. La guía XMLTV se importa en el menú de cada fuente. Detalle de proveedores: [docs/PROVEEDORES.md](docs/PROVEEDORES.md).

Mundi sigue hasta cinco redirecciones HTTP 301, 302, 303, 307 y 308, incluido el paso a HTTPS. Conserva el enlace original y evita guardar el destino temporal. Rechaza un salto de HTTPS a HTTP y omite las cabeceras personalizadas al cambiar de servidor. Mantén en privado tu enlace y los datos del proveedor.

Si falla, revisa el aviso del formulario. HTTP 401 o 403 indica acceso denegado. HTTP 404 indica que no encontró el recurso. Con HTTP 429 espera antes de repetir. Una página web en lugar de la lista suele significar que se pegó el panel del proveedor. Para informar de un error basta el aviso y el código HTTP.

## Primer uso

Consulta la [guía de ajustes, teclas y control parental](AJUSTES.md). [Configurar el mando](AJUSTES.md#mando).

- Selecciona con OK. Mantén pulsada una fila para favoritos, renombrado, ocultación, guía o asociación manual. CH+/CH− recorren la página visible. Atrás abre el catálogo con el vídeo al lado. Menú abre controles durante la reproducción. En móvil usa Atrás y el botón Vídeo.
- **Audio** aplica un perfil al canal actual. Sin canal activo cambia el perfil predeterminado.
- **Perfiles** crea bibliotecas independientes con un PIN opcional común al dispositivo.
- **Exportar** guarda el perfil actual en un documento cifrado. Usa una contraseña exclusiva de 12 caracteres o más. **Restaurar** reemplaza los datos del perfil seleccionado. El PIN y los bloqueos no se transfieren.
- Usa HTTPS. Android Keystore protege URL y cabeceras en reposo. Abrir un reproductor externo comparte la URL completa, incluidas posibles credenciales.

## Compilar

Clona `https://github.com/Mundial-45/Mundi-IPTV-Player.git` y abre la raíz que contiene `settings.gradle.kts`. Usa JDK 17, Android SDK 35 y el Wrapper (Gradle 8.9, AGP 8.7.3, Kotlin 2.0.21). `compileSdk` y `targetSdk` son 35.

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleRelease
.\gradlew.bat -Plite assembleRelease
```

En Linux o macOS usa `./gradlew`. Los APK quedan en `app/build/outputs/apk`. La edición Lite se genera con `-Plite`. Deja fuera del repositorio `local.properties`, los archivos de firma y los datos de proveedores.

## Firma y distribución

Las versiones oficiales usan la [firma permanente](docs/FIRMA.md). El flujo Android valida el certificado antes de publicar y omite la publicación automática si faltan secretos. Conserva la misma clave para actualizar una instalación existente.

## Reproducción diferida

Si la lista define `catchup-source` como URL HTTP o HTTPS absoluta, la guía permite pedir programas terminados de las últimas 24 horas o hasta 14 días según Ajustes. Se admiten `{utc}`, `{start}`, `{utcend}`, `{end}`, `{duration}` y `{lutc}` en segundos. El proveedor decide si permite el acceso. La reproducción diferida depende de esa plantilla.
