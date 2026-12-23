# Mundi IPTV Player · matriz de diferencias

Base [7bc2a5e](https://github.com/Mundial-45/Mundi-IPTV-Player/tree/7bc2a5e). Último APK publicado al revisar [0.1.25](https://github.com/Mundial-45/Mundi-IPTV-Player/releases/tag/v0.1.25). El código de la franja, el progreso por canal y la repetición de ↓ en historial es posterior. No se presupone que esté instalado.

**Existe** indica una ruta implementada. **Parcial** delimita lo que queda. **Falta** indica que no se identificó implementación. Los archivos Kotlin se indican sin extensión y pertenecen a [app/src/main/java](../app/src/main/java). Para funciones ausentes se indica dónde se buscó o dónde se integrarían. Dificultad del trabajo pendiente, incluida su validación. El guion indica conservar. La fase agrupa trabajo, no certifica una entrega.

## Prioridad para TCL

Antes de ampliar funciones, reproducir cualquier fallo con un canal de prueba autorizado. Registrar lector, arranque, primer fotograma, avance de audio y vídeo, recuperación y RAM, sin direcciones ni credenciales. Evitar reiniciar un lector sano al abrir la guía. Mantener API 26, las dos ediciones, la firma y los datos. No hay autorización para grabación.

|Función y alcance observado|Estado|Archivos|Dificultad|Fase|
|---|---|---|---|---|
|Kotlin, vistas, API 26–35, paquete y GPLv3|Existe|app/build.gradle.kts, AndroidManifest.xml, LICENSE|—|1|
|Media3 1.5.1, extensión FFmpeg, Android y VLC 3.6.5. Lite excluye las bibliotecas nativas de VLC|Existe|app/build.gradle.kts, Main, VlcPlayback, AndroidPlayback|—|1|
|Cambio de lector al fallar el inicio. La vigilancia de bloqueos durante la emisión difiere por lector|Parcial|Main, Playback, VlcPlayback, AndroidPlayback|Alta|1|
|Reproducción sin imagen fija ni silencio en TCL. Faltan pruebas ARM prolongadas y de audio audible|Parcial|Main, Audio, Quick, VideoTest en androidTest|Alta|1|
|Franja de tres segundos con reloj, canal, progreso, programa y siguiente|Existe|ChannelBanner, Main, VlcPlayback, AndroidPlayback|—|2|
|HUD alternativo. Posición de información y tiempos de controles existentes. Faltan diseños compacto, grande, línea, placa, unificado y duración propia de la franja|Parcial|DisplayOptions, Overlay, ChannelBanner, Options|Media|2|
|Panel rápido, lista opaca sobre vídeo y guía del canal resaltado|Existe|Quick, LivePanel, LiveGuide|—|2|
|Zap por número, canal anterior, demora y exclusión temporal de fallos|Existe|Main, DisplayOptions, Handset|—|2|
|Escala, ajuste, relleno, ancho, alto y zoom. Faltan 16∶9 forzado y detección de bandas|Parcial|Settings, DisplayOptions, VlcPlayback|Media|2|
|Recorte por líneas, grano y corrección de resolución de salida|Falta|DisplayOptions, Settings|Alta|2|
|Motor global, proveedor y canal, recordar lector, prioridades de software, calidad VLC, compatibilidad y lector externo|Existe|SourceProperties, VlcPlayback, Main, Settings|—|2|
|Cambio de frecuencia y resolución con 59,94/60 y restauración del modo|Falta|Main, DisplayOptions|Alta|2|
|Búfer de directo y VOD, reintentos, temporizador, estadísticas y avisos. Faltan controles homogéneos entre lectores|Parcial|Main, Overlay, Quick, VlcPlayback, AndroidPlayback|Alta|2|
|Audio, volumen por pasos, subtítulos con estilo y tamaño. Android y VLC tienen controles diferentes. DSP propio en Media3|Parcial|Settings, Audio, Voice, Handset, VlcPlayback|Alta|2|
|Audio con pantalla apagada. El modo de solo audio no mantiene un servicio al detener la actividad|Falta|Main, AndroidManifest.xml|Alta|2|
|Vista previa y sonido. Falta sintonizar al desplazar el foco con lector independiente|Parcial|Main, Settings, LivePanel|Alta|2|
|Posición VOD y reanudación automática. Falta preguntar al usuario y unificar lectores|Parcial|Main, VlcPlayback, AndroidPlayback|Media|2|
|MediaSession y controles del sistema|Falta|AndroidManifest.xml, Main|Media|2|
|Mando configurable, colores, letras, guía, voz, silencio, archivo, último canal y otras acciones. Pulsación larga para seis teclas|Parcial|Options, Handset, PreferenceTree|Media|2|
|OK breve en Directo, largo para controles, ↓ larga y repetición breve en recientes según asignación|Existe|Handset, LivePanel, Options|—|2|
|Toques y pulsación larga. Faltan zonas, deslizamiento continuo de brillo y volumen y pellizco|Parcial|DisplayOptions, Handset, VlcPlayback|Media|2|
|Inicio con módulos, orientación y destino. Faltan botones por fila, posición libre, abrir apps y accesos configurables|Parcial|Main, DisplayOptions, PreferenceTree|Media|3|
|Tarjetas, cuadrícula, ancho, lado, categorías, lista plana y descripción|Existe|Catalog, Main, Options, Settings|—|3|
|Número, nombre destacado, horario y progreso en filas. Falta renovar filas al cambiar el programa sin recargar la lista|Parcial|Main, LivePanel, LiveGuide|Media|3|
|Tema, acento, texto, opacidad, márgenes y fondo local. Faltan fondo remoto, efectos avanzados de iluminación, foco y zoom global|Parcial|Personalization, Settings, Catalog|Media|3|
|Reloj, esquina, tamaño, segundos, formato horario e idioma independiente ES/EN/FR/AR con RTL|Existe|Overlay, Personalization, Strings, AndroidManifest.xml|—|3|
|Sugerencias activables de uso|Falta|Options, PreferenceTree|Baja|3|
|Último canal al iniciar, Atrás y confirmación de salida|Existe|Main, Options|—|3|
|Buscar ajustes, restablecer sección y mando. Falta restablecimiento global con alcance claro|Parcial|Settings, PreferenceTree|Media|3|
|M3U/M3U8, URL y archivo, Xtream directo y películas, múltiples proveedores, edición y cabeceras|Existe|Import, Playlist, Xtream, Library, ProviderForm, SourceProperties|—|4|
|Portal Stalker autorizado|Falta|ProviderForm, Library|Alta|4|
|Importación QR|Falta|ProviderForm, AndroidManifest.xml|Media|4|
|Favoritos, ocultar, cambiar categoría, renombrar y filtrar canales|Existe|Main, Catalog, Library|—|4|
|Orden por nombre, número, proveedor y recientes. Faltan contadores de frecuencia|Parcial|Options, Library, Main|Media|4|
|Agrupar categorías entre proveedores y prefijar o añadir proveedor al final del nombre|Falta|Catalog, Main|Media|4|
|Duplicados por título y ocultar SD. Falta priorizar calidad equivalente y filtrar desfases o eventos vacíos|Parcial|Main, Parental, Options|Alta|4|
|Prefijo de exclusión, limpieza de nombres y país. Faltan reglas completas de sufijos y sustitución|Parcial|Personalization, Parental, Main|Media|4|
|Logotipos de proveedor, XMLTV y carpeta con prioridad y caché diferida|Falta|Playlist, Xtream, Library, Catalog|Alta|4|
|Recarga manual y periódica conjunta. Faltan intervalos independientes de canales, biblioteca y guía|Parcial|Main, SourceProperties, Library|Media|4|
|XMLTV y GZIP, corrección horaria, lista, cuadrícula y descripción. Faltan vista previa integrada y transparencia específica de guía|Parcial|Library, Timetable, LiveGuide, Main|Media|5|
|Hora inicial y final, progreso, actual y cuatro siguientes. Faltan cantidad configurable en el panel, año, edad y duración explícita|Parcial|LiveGuide, Timetable, Library|Media|5|
|Guía virtual cuando faltan datos y avisos programados|Falta|Library, AndroidManifest.xml|Media|5|
|Catch-up por plantilla y acceso desde guía. Faltan reapertura al reanudar, recientes de archivo, caducidad, ver después y seguimiento|Parcial|Playlist, SourceProperties, Handset, Main|Alta|5|
|Películas, favoritos, historial y continuar. Faltan temporadas, episodios enlazados, fichas, vistos explícitos, pendientes y recomendaciones|Parcial|Xtream, Playlist, Main, Library|Alta|6|
|TMDB opcional con clave propia|Falta|Library, Settings|Media|6|
|Radio con carátulas e historial musical|Falta|Playlist, Library|Media|6|
|Deportes por disciplina y simultáneos con dependencia de fase 7|Falta|Catalog, Main|Alta|6|
|DLNA/UPnP manual y automático, SMB y WebDAV|Falta|ProviderForm, Library, AndroidManifest.xml|Alta|6|
|PiP de Android con entrada automática en Media3. Falta cobertura equivalente en lectores alternativos|Parcial|Main, Overlay, AndroidManifest.xml|Alta|7|
|PiP propio con posición, tamaño, lector e intercambio|Falta|Main, Overlay|Alta|7|
|Multipantalla, ampliar, quitar, audio activo y límites de decodificación y proveedor. La pantalla actual informa una conexión|Falta|SourceProperties, Main|Alta|7|
|Inicio al encender cuando Android y el fabricante lo permitan|Falta|AndroidManifest.xml|Media|8|
|Perfiles, PIN, bloqueo por canal y grupo, ocultación de adultos. Faltan modo infantil con salida protegida y códigos separados|Parcial|Parental, Main, Library|Alta|8|
|Copia cifrada del perfil con opciones de mando y propiedades de fuentes. No incluye el fondo local ni un paquete de todos los perfiles|Parcial|Archive, Transfer, Library|Alta|8|
|GitHub Releases, historial y enlace. Falta verificar firma e integridad en la app antes de ofrecer instalación|Parcial|Releases, Main, ci/check-signature.sh|Alta|8|
|Búsqueda global de Android TV y atajos del sistema|Falta|AndroidManifest.xml, Main|Media|8|
|Abrir reproductor externo con selector Android|Existe|Main|—|8|
|Cast|Falta|AndroidManifest.xml, app/build.gradle.kts|Alta|8|

## Evidencia y límites

- [Compilación](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51163587123), [Android 8](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51163587351) y [actualización en rama de prueba](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/51163705875) en verde. Son resultados previos a esta auditoría. Sin nueva compilación ni prueba física.
- Capturas del emulador a 1080p con medios sintéticos [franja](https://github.com/Mundial-45/Mundi-IPTV-Player/blob/evidence/51163587351-1-1080/evidence/1080x1920-1/channelbanner.jpg), [Directo](https://github.com/Mundial-45/Mundi-IPTV-Player/blob/evidence/51163587351-1-1080/evidence/1080x1920-1/liveoverlay.jpg) y [catálogo](https://github.com/Mundial-45/Mundi-IPTV-Player/blob/evidence/51163587351-1-1080/evidence/1080x1920-1/catalogguide.jpg).
- [Inventario móvil](ott-navigator-references/MOVIL.md) y [fuentes](ott-navigator-references/FUENTES.md). Las referencias mezclan versiones y enlaces externos. El inventario solicitado guía el análisis. No se certifica equivalencia exacta con 1.7.6.1 ni se marcan los [80 puntos](ott-navigator-references/CHECKLIST.md).
- Para validar con mando en TCL, repetir cambios de canal con flechas y CH± en los tres motores. Comprobar tres segundos de franja, OK breve y largo, mantener ↓, elegir un reciente, pulsar ↓ otra vez y salir con Atrás. Verificar que la siguiente ↓ vuelve a Directo y que el audio sigue al abrir la guía. Repetir con y sin EPG y con pérdida temporal de red.
- Conservar los flujos de publicación y el identificador. Toda ampliación de tablas requiere migración y prueba de restauración. Evitar nuevos bloques en Main. Sin grabaciones ni cambios de código en esta revisión.
