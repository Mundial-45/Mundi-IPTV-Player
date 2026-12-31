# Mundi IPTV Player

> **Aplicación personal.** Mundi IPTV Player es un proyecto hecho para uso propio. Se publica tal cual, sin soporte ni garantías.

## Descripción

Mundi IPTV Player es un reproductor de listas IPTV para Android 8 o posterior, pensado para televisores Android TV y también usable en móvil. Reproduce contenido propio o autorizado a partir de las listas que aporta el usuario. La aplicación carece de canales incluidos, publicidad propia, suscripciones, servidores propios y grabación.

Hay dos ediciones con el mismo paquete y la misma firma. La edición completa incluye LibVLC, NextLib, MPV, Media3 y el reproductor Android. La edición Lite incluye Media3, NextLib y Android, sin LibVLC ni MPV. Ambas funcionan en `armeabi-v7a` y `arm64-v8a`.

La interfaz está en español, francés, inglés y árabe, con diseño de derecha a izquierda en árabe. El código se distribuye bajo licencia GPLv3.

## Manual de uso

### Instalar y actualizar

Descarga el APK de la edición completa o de Lite en https://github.com/Mundial-45/Mundi-IPTV-Player/releases e instálalo en el televisor o el móvil. Autoriza temporalmente la instalación desde el gestor de archivos si Android lo pide. Las versiones release posteriores se instalan encima y conservan los datos.

Con la aplicación ya instalada, abre **Ajustes → Sistema → Actualizar aplicación** para comprobar si hay una versión nueva, descargar el APK de tu edición e iniciar la instalación.

Si todavía usas una versión debug anterior a 0.1.17, exporta cada perfil, comprueba la copia y desinstala esa edición antes de instalar el APK release. Después restaura las copias y vuelve a configurar el PIN y los bloqueos.

### Añadir listas M3U y Xtream

1. Abre **Fuentes → Añadir**.
2. Para una lista M3U elige **M3U / M3U8 · URL**, un archivo local, una imagen QR o el escáner de cámara. Pega el enlace completo, con protocolo. El nombre es obligatorio.
3. Para Xtream indica la URL base con esquema y puerto, el usuario y la contraseña. Elige la API de directo, la API de películas o la lista `get.php`.
4. Si el proveedor lo pide, abre **Ajustes avanzados** e indica User-Agent o Referer.
5. Guarda. Tras importar, revisa los contadores de directo y películas.

También puedes añadir una URL directa de emisión. Usa HTTPS cuando el proveedor lo permita. Mantén en privado los enlaces y las credenciales.

### Configurar la guía EPG

En **Fuentes**, abre el menú de la lista e importa XMLTV o XMLTV.gz. También puedes usar **Ajustes → Guía → Fuentes EPG** o **Propiedades del proveedor → Fuentes EPG**.

Marca **EPG de la fuente** y las guías públicas que necesites. Ordena la prioridad con ▲ y ▼, y pulsa **Guardar**. Mundi asocia cada canal por `tvg-id`, identificador normalizado o nombre, y mantiene separadas las guías de España y Francia. Un `tvg-id` fijado a mano se conserva.

Si falta la programación, actualiza la guía y comprueba la corrección horaria en Ajustes.

### Elegir y cambiar de lector

En **Ajustes → Reproductor → Lector interno** elige el motor del perfil. En la edición completa el valor inicial es VLC. En Lite es Media3.

Puedes fijar un lector distinto por proveedor en **Propiedades del proveedor**, o por canal manteniendo pulsada la fila y eligiendo **Lector interno**. **Auto** quita esa excepción.

Si un canal se queda fijo o sin audio, prueba otro lector. **Reproducir con Android** usa los códecs del sistema. **NextLib · FFmpeg** sirve cuando el hardware no abre el formato. MPV solo está en la edición completa.

### Mando y navegación

- OK selecciona. Mantén pulsada una fila para favoritos, renombrar, ocultar, ver la guía o asociar la EPG.
- En directo, OK, arriba o abajo abren la lista de canales sobre el vídeo. Izquierda y derecha, o CH+ y CH−, cambian de canal.
- En el catálogo, el mando recorre la barra lateral, las categorías y los canales. El elemento con foco muestra un borde visible.
- Atrás vuelve al catálogo o cierra el panel. Menú abre los controles durante la reproducción. INFO abre la rueda de acciones.
- En móvil usa Atrás y el botón Vídeo.
- En **Ajustes → Sistema → Mando y gestos** puedes reasignar las teclas.

### Copias de seguridad

En **Ajustes → Copia y restauración → Exportar**, elige una ubicación privada para el archivo `.mun`. Espera la confirmación con el tamaño en bytes. Las nuevas copias se comprimen sin contraseña e incluyen las direcciones, contraseñas y cabeceras de los proveedores. No las compartas ni las subas al repositorio.

**Restaurar** reemplaza los perfiles y ajustes con los del archivo. Incluye las listas almacenadas, favoritos, historial, posiciones, guía, avisos, bloqueos, ajustes del mando, audio y fondos. Mantiene el PIN del dispositivo. Las copias cifradas antiguas requieren su contraseña y solo restauran el perfil activo.

Al cambiar de dispositivo, vuelve a autorizar las carpetas y los archivos locales para poder actualizarlos. En un dispositivo nuevo configura un PIN parental. No se incluyen los vídeos ni la caché de imágenes.

### Idioma

En **Ajustes → Apariencia → Idioma de la aplicación** elige español, inglés, francés, árabe o el idioma del sistema. El cambio se aplica al momento y se mantiene al volver a abrir Mundi. El árabe usa diseño de derecha a izquierda.
