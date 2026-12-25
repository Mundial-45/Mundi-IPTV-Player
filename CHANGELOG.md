# Mundi IPTV Player 0.1 · preliminar
- 0.1.37 · Enlace automático de la guía XMLTV por tvg-id, nombre e identificadores equivalentes, con aislamiento ES/FR y respeto del tvg-id manual.
- 0.1.36 · Marco claro de logotipos de 56×30 dp que conserva la proporción de cada imagen, sin aplastar logos anchos.
- 0.1.35 · Coincidencia de logotipos más tolerante con prefijos, calidad pegada y país, y marco rectangular de tono medio para logos oscuros y claros.
- 0.1.34 · Logotipos de la lista IPTV por defecto, búsqueda opcional de logos que faltan, direcciones de imagen más tolerantes y guía compartida entre canales con el mismo nombre.
- 0.1.33 · Caché de logotipos, progreso de sincronización de listas y optimización del cifrado local de direcciones.
- 0.1.32 · Iconos vectoriales con texto al enfocar, acceso opcional a Fuentes desde el inicio y logotipos HTTP y HTTPS.
- 0.1.31 · Selección de seis guías de España y Francia por proveedor, EPG automática opcional, copia de preferencias y protección de la lista en caché ante actualizaciones incompletas.
- 0.1.30 · Ficha de programa unificada, Catch-up desde la guía, búsqueda EPG, seguimiento, pendientes, historial de archivo, caducidad y avisos locales. Ajustes de vista previa y franjas sin EPG.
- 0.1.29 · Escáner QR opcional con cámara, categorías combinadas entre proveedores y filtros para SD con alternativa, canales con desfase y eventos sin programación.
- 0.1.28 · Alta M3U desde imagen QR local con confirmación, intervalos separados para canales, VOD Xtream y XMLTV, logotipos desde carpeta con prioridad opcional.
- 0.1.27 · Media3 incorpora detección opcional de bandas y resolución preferida durante el ajuste de frecuencia.
- 0.1.27 · Guía compacta, cambio desde Directo sin mantener la imagen anterior, logotipos HTTPS opcionales, orden por frecuencia y etiqueta del proveedor.
- 0.1.27 · Lector fijo, perfil Mundi Live+, frecuencia opcional, controles del sistema, escucha con pantalla apagada en Media3, vista previa al recorrer, corrección de imagen y consulta de reanudación.
- 0.1.26 · De 0 a 30 reintentos. Si falla el directo, el lector queda abierto con el error abajo. Sin botones de reproducción, pausa ni salto temporal en canales en directo. Siete franjas, gestos opcionales y 23 pulsaciones largas.
- 0.1.26 · Franja de tres segundos con canal y programación al sintonizar. Mantén OK para abrir los controles del lector.
- 0.1.26 · El directo en Android y VLC reintenta después de un corte, un error o la falta de avance de la posición. Se respetan los límites de reintento y el lector elegido. Las películas siguen terminando normalmente.
- 0.1.25 · Directo cubre el vídeo con la lista de canales y la guía del canal resaltado. Programa actual, descripción y cuatro siguientes. Se oculta el catálogo durante el zapping. La lista incluye el programa debajo de cada canal. El catálogo de Directo en TV también muestra la guía lateral y la flecha izquierda vuelve al grupo activo.
- 0.1.24 · Directo sobre vídeo, perfiles Fast, Classic y automático, extensión de audio FFmpeg, OkHttp y SmoothStreaming. Mundi se distribuye bajo GPLv3. Código fuente y dependencias en el repositorio.
- 0.1.21 · Mando compartido, VLC predeterminado en la edición completa, edición Lite con Media3 y Android. Cambio de lector al fallar el inicio del directo.
- 0.1.20 · Mando configurable para Media3 a pantalla completa con 23 teclas, seis pulsaciones largas, 50 opciones, control de números y restablecimiento por perfil.
- Firma estable desde 0.1.17. Antes de quitar una versión debug, exporta y verifica tus perfiles. Las siguientes versiones release con la misma firma se instalan encima.
- Editar y configurar proveedores, lector independiente, cinco fuentes de guía XMLTV, cabeceras de importación y orden por proveedor.
- Entrada RTMP en enlaces directos y listas, módulo Media3 RTMP.
- Tres lectores internos. Selección global o por canal de Media3, Android y LibVLC 3.6.5.
- Ajustes por niveles, nuevos controles de catálogo, red, decodificación, guía y aspecto.
- Paneles móviles centrados, flecha para volver, búsqueda de ajustes y vista compacta con información secundaria.
- Rueda de acciones con INFO y diagnóstico local copiable sin URL. Accesos de fuentes, perfiles y copias desde Ajustes.
- Navegación lateral en pantallas anchas y panel de ajustes con retorno al nivel anterior.
- Reproductor Android alternativo con pulsación prolongada, audio compatible sin DSP y vista previa sobre el catálogo en vertical.
- Directo y VOD separados por proveedor y categoría. Orden original M3U por defecto y barra superior con menú ☰.
- Recuperación de reproducción detenida y opción de priorizar decodificadores de vídeo por software si están disponibles.
- Redirecciones en listas, XMLTV y Xtream, incluido HTTP 302 hacia HTTPS. Las rutas relativas se resuelven desde la dirección final.
- Importación por URL con mostrar y ocultar, cabeceras opcionales en ajustes avanzados y mensajes de error sin credenciales.
- Listas GZIP, rutas relativas con espacios y manifiestos HLS. Tras añadir una fuente por URL se abre Directo o VOD.
- Guía visual de 1 a 4 horas con filtro de favoritos y acceso por día.
- Reloj en vídeo, personalización de subtítulos, márgenes y sonido de la vista previa.
- Intervalo de zapping, búfer VOD separado y nuevas acciones del mando.
- 60 opciones en Ajustes con cuadrícula, preferencias de reproducción, guía y nueve teclas configurables.
- PIN local y bloqueo de canales y categorías. Los bloqueos y el PIN deben configurarse de nuevo en otro dispositivo.
- Exporta los perfiles antes de cambiar de firma debug. El nuevo formato lee las copias anteriores.
- Plantillas de reproducción diferida, consulta de versiones y búfer reducido en dispositivos de 2 GB o menos.
- Catálogo local M3U y Xtream para directo y películas. Guía XMLTV, búsqueda y favoritos.
- Perfiles independientes y copias cifradas con contraseña. La restauración sustituye el perfil activo.
- Media3 con selección de pistas, ecualizador PCM y compresión. Sin grabaciones.
- Firma debug provisional. Consulta PROGRESS.md para conocer las pruebas y limitaciones.

### Navegación y selección de canal · fase 3

Barra automática, lateral o inferior con 3–8 columnas, acceso a otra aplicación, ayudas, zoom, foco y fondo HTTPS opcional. Al confirmar otro canal se retira la imagen anterior antes de consultar la fuente. Falta validar la transición en un TCL físico.
