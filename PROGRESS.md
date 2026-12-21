# Plan de implementación
1. Preparar compilación API 26 y publicación reproducible.
2. Proveedores, almacenamiento protegido, guía y catálogo.
3. Reproducción, controles de mando y recuperación.
4. DSP de voz, perfiles y validación con señales sintéticas.
5. Validar APK, rendimiento y compatibilidad en TCL.

## Estado preliminar de la rama main

Los porcentajes estiman cobertura del alcance solicitado por área. No representan cobertura de líneas, certificación del fabricante ni garantías de uso. La columna API 26 distingue compilación, ejecución en emulador y pruebas físicas. No hay un TCL conectado a ADB.

| Función | Estado y estimación | Evidencia | Pendiente y Android 8 |
|---|---|---|---|
| Identidad y proyecto | 90 % | Icono y banner propios, Kotlin, Wrapper, paquete y lanzadores comprobados con aapt | Ver banner y densidades en TCL |
| Plataformas | 30 % | APK minSdk 26, universal, ARMv7, ARM64 | Probar TV, Google TV, Fire TV, móviles y tablets. Sin adaptación Tizen/webOS |
| M3U y M3U8 | 65 % | 10.000 filas sintéticas en parser JVM, atributos y rutas relativas. Archivos SAF y HTTP implementados | Medir importación masiva con Keystore y listas reales en API 26. Faltan QR y más dialectos |
| Xtream Codes | 40 % | Prueba de API con JSON generado, escape de credenciales, categorías y directo. Código VOD y get.php | Probar servidores autorizados, series y límites de sesión |
| Stalker, MAG y web local | 0 % | Sin implementación | Requiere validar portales autorizados y autenticación local |
| Proveedores | 50 % | Varias fuentes, activar, desactivar, borrar, recargar, User-Agent y Referer, sincronización durante actividad. Descarta URL repetida por fuente | Cabeceras arbitrarias, fusión entre fuentes, reglas de concurrencia, refresco con aplicación cerrada |
| Directo | 50 % | Catálogo paginado, categorías, búsqueda, historial, favoritos, ocultar, renombrar, último canal, CH y anterior, vista lateral | Validar mando físico y zapping fuera de página, numeración y orden manual, categorías propias, logotipos y fuentes alternativas |
| Guía | 40 % | XMLTV local y remoto, GZIP, fecha con desplazamiento comprobada en JVM, coincidencia tvg-id, asociación manual, descripción, porcentaje, búsqueda y lista de programas | Persistir asignación manual tras recargar, cuadrícula horaria, corrección configurable, avisos y caducidad de caché |
| VOD | 25 % | Prueba de clasificación de rutas. Filtro por películas, posición, continuar, favoritos y búsqueda en catálogo | Carátulas, géneros avanzados, temporadas, episodios, metadatos, lista pendiente, reproducción automática y orden por valoración |
| Catch-up y timeshift | 25 % | Prueba de plantillas HTTP por segundos UTC y duración. Controles de pausa y desplazamiento de Media3 según ventana de la fuente | Últimas 24 h para catchup-source absoluto. Faltan más dialectos y búfer temporal propio. No se almacenan emisiones |
| PiP y multipantalla | 10 % | Solicitud de PiP del sistema con captura de incompatibilidad | Sin mosaico, medición de decodificadores ni distribución de audio entre pantallas |
| Motor | 45 % | Media3 para HLS, DASH, RTSP y extracción progresiva. Selector de pistas, velocidad, formato, estadísticas parciales, reproductor externo, tres reintentos | Validar vídeo y reconexión en hardware. Códecs según dispositivo. No se garantiza UDP/multicast. Sin LibVLC, ajuste de refresco, subtítulos externos, desfase A/V ni desentrelazado manual |
| Audio PCM | 60 % | Pruebas JVM de señal, limitador y respuesta relativa. Diez filtros, compresión, balance, ocho perfiles, selección por canal, mezcla central 5.1/7.1 | Validar latencia, canal central y calidad en TCL. Sin normalización LUFS, separación de voz/música ni control de objetos de diálogo. Passthrough puede omitir DSP |
| Interfaz | 40 % | Vistas Android, menú lateral, foco de sistema, pulsación larga, tamaño de texto, etiquetas en español, inglés, francés y árabe, RTL declarado | Verificar traducciones y accesibilidad. Faltan temas, cuadrícula, colores, transparencia, reasignación y ayuda extensa |
| Perfiles | 45 % | Bases y preferencias separadas por perfil. URL y cabeceras cifradas con Keystore | Sin PIN, bloqueo de contenido ni clasificación para adultos. No apto como control parental |
| Transferencia | 50 % | Exportación por perfil con contraseña y autenticación AES-GCM. Prueba JVM de ida y vuelta y alteración del contenedor. Migración SQLite hasta esquema 3 | Probar restauración completa en dos equipos, límite de lectura 12 MiB, sin copias automáticas ni permisos SAF portables |
| Rendimiento | 30 % | Páginas de 100 elementos, parseo incremental, trabajo en IO, búfer objetivo de 10 MiB hasta 2 GB de RAM y de 16 MiB en equipos mayores, un reproductor | Medir memoria real, tiempos de arranque, CPU y ANR en 1 y 2 GB. No hay caché configurable |
| Arquitectura | 45 % | Un módulo Gradle app con archivos de proveedores, DSP, datos, transferencia e interfaz. Coroutines y SQLite | Separar más lógica de Main, añadir ViewModel, módulos Gradle independientes y diagnóstico exportable |
| Actualizaciones | 30 % | Consulta manual de 5 versiones mediante API de GitHub, notas y enlace a Releases, sumas publicadas | Falta detección automática, descarga interna y verificación de firmante instalado |
| Entrega | 80 % | Publicación automatizada de debug y sumas, firma v2 comprobada. Compilación local y en Actions | Falta clave de producción y probar release firmado |
| QA | 30 % | 9 pruebas JVM y 2 pruebas en emulador API 26 sin fallos, lintDebug con 0 errores y 16 advertencias. APK de instrumentación compilado | Ampliar reproducción, reconexión, recuperación, pruebas de carga sostenida y mando real |

### Criterios de validación

- El parser procesa 10.000 entradas generadas. La prueba no mide SQLite, red, descifrado ni memoria del televisor.
- El DSP se prueba con señales sintéticas. La relación de energía de dos frecuencias no demuestra inteligibilidad en películas.
- Las firmas de depuración son provisionales. Las variantes resultan idénticas en ausencia de código nativo específico de ABI.
- La primera prueba de API 26 informó un fallo al cerrar el socket auxiliar. Se añadió salida XML y manejo explícito del cierre para conservar la excepción original.
- La ejecución posterior identificó una conversión de SQLiteOpenHelper a AutoCloseable incompatible con Android 8 en la prueba de importación. Library declara Closeable explícitamente desde 9b2aef5.
- [GitHub Actions 0.1.5](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/50893945003) publicó las tres descargas debug. Tras descargarlas, sha256sum y apksigner verificaron las tres. SHA-256 común `ff584079f809f8856c3f419965e23d203909f286ce502a1d8c7fe0c013a65688`.
- assembleRelease y lintVitalRelease terminaron correctamente en el entorno remoto. Los tres archivos release locales son unsigned y se excluyen de la distribución pública.
- [Android 8.0.0 x86 en GitHub Actions](https://github.com/Mundial-45/Mundi-IPTV-Player/actions/runs/50893944950) ejecutó dos pruebas de instrumentación de 9b2aef5. Dos aprobadas, cero fallos, cero errores y cero omitidas. importAndNavigate verifica importación desde HTTP local, cifrado y lectura de la dirección, inserción XMLTV y foco tras una tecla D-pad izquierda. playGeneratedPcm verifica que Media3 llega al final de un WAV mono sintético de un segundo con el DSP Voces claras. No compara la salida acústica ni reproduce vídeo real.
