# Auditoría de los 80 puntos · Mundi 0.1.12

[Revisión de proveedores 0.1.16](../PROVEEDORES.md) · [Capturas de la revisión](../screenshots/v0.1.16/README.md)

[Galería de la revisión 0.1.15](../screenshots/v0.1.15/README.md) · [Selector de lectores](../screenshots/v0.1.15/720x1280-0/engines.jpg) · [Guía 1080p](../screenshots/v0.1.15/1080x1920-1/grid.jpg)

[Checklist de aceptación](CHECKLIST.md) · [Fuentes y resoluciones](FUENTES.md) · [Pruebas](../../QA.md)

[35 referencias móviles adicionales y cambios de 0.1.14](MOVIL.md). Los enlaces sin versión de la columna Mundi corresponden a la línea base 0.1.12.

Cada fila sigue abierta. Los códigos R apuntan a referencias relacionadas, algunas solo muestran la entrada al menú. Los enlaces de Mundi permiten comprobar lo visible y no demuestran por sí solos que la opción funcione. Un guion indica que falta evidencia. No se conoce la versión exacta de OTT en las capturas externas. No se ejecutó OTT ni se comprobó cada acción con mando físico.

| Nº | Pantalla | Ref. | Mundi | Evidencia parcial o pendiente |
|---|---|---|---|---|
| 01 | Inicio | R2, [M01](MOVIL.md), [M33](MOVIL.md), [M34](MOVIL.md) | [catalog 720](../screenshots/720x1280-1/catalog.jpg) · [catalog 1080](../screenshots/1080x1920-1/catalog.jpg) · [catalog móvil](../screenshots/720x1280-0/catalog.jpg) | Inicio con catálogo cargado, falta primer arranque |
| 02 | Menú lateral | R2, [M01](MOVIL.md) | [catalog 720](../screenshots/720x1280-1/catalog.jpg) · [catalog 1080](../screenshots/1080x1920-1/catalog.jpg) · [catalog móvil](../screenshots/720x1280-0/catalog.jpg) | Comprobar todas las teclas e iconos en TCL |
| 03 | Categorías TV | [M08](MOVIL.md), [M35](MOVIL.md) | [catalog 720](../screenshots/720x1280-1/catalog.jpg) · [catalog 1080](../screenshots/1080x1920-1/catalog.jpg) · [catalog móvil](../screenshots/720x1280-0/catalog.jpg) · [group 720](../screenshots/720x1280-1/group.jpg) · [group 1080](../screenshots/1080x1920-1/group.jpg) · [group móvil](../screenshots/720x1280-0/group.jpg) | M3U de dos grupos, orden original tras recarga |
| 04 | Lista canales | [M13](MOVIL.md), [M22](MOVIL.md), [M35](MOVIL.md) | [catalog 720](../screenshots/720x1280-1/catalog.jpg) · [catalog 1080](../screenshots/1080x1920-1/catalog.jpg) · [catalog móvil](../screenshots/720x1280-0/catalog.jpg) · [group 720](../screenshots/720x1280-1/group.jpg) · [group 1080](../screenshots/1080x1920-1/group.jpg) · [group móvil](../screenshots/720x1280-0/group.jpg) | Orden tras recarga comprobado, falta zapping prolongado |
| 05 | Vista previa | — | [preview 720](../screenshots/720x1280-1/preview.jpg) · [preview 1080](../screenshots/1080x1920-1/preview.jpg) · [preview móvil](../screenshots/720x1280-0/preview.jpg) | Validar avance continuo con menú abierto |
| 06 | Reproductor completo | — | [video 720](../screenshots/720x1280-1/video.jpg) · [video 1080](../screenshots/1080x1920-1/video.jpg) · [video móvil](../screenshots/720x1280-0/video.jpg) | HLS AVC y AAC sintético, falta proveedor real |
| 07 | HUD | R14 | [hud 720](../screenshots/720x1280-1/hud.jpg) · [hud 1080](../screenshots/1080x1920-1/hud.jpg) · [hud móvil](../screenshots/720x1280-0/hud.jpg) | Comprobar temporización y foco |
| 08 | Menú rápido | R14, [M18](MOVIL.md) | [quick 720](../screenshots/720x1280-1/quick.jpg) · [quick 1080](../screenshots/1080x1920-1/quick.jpg) · [quick móvil](../screenshots/720x1280-0/quick.jpg) | Comprobar todas las acciones |
| 09 | Rueda acciones | R14 | [wheel 720](../screenshots/720x1280-1/wheel.jpg) · [wheel 1080](../screenshots/1080x1920-1/wheel.jpg) · [wheel móvil](../screenshots/720x1280-0/wheel.jpg) | Comprobar cada sector y mando físico |
| 10 | EPG cuadrícula | — | [grid 720](../screenshots/720x1280-1/grid.jpg) · [grid 1080](../screenshots/1080x1920-1/grid.jpg) · [grid móvil](../screenshots/720x1280-0/grid.jpg) | Filas verificadas en la revisión 0.1.15 a 720p, 1080p y vertical. Falta cambio de día |
| 11 | EPG canal | — | [guide 720](../screenshots/720x1280-1/guide.jpg) · [guide 1080](../screenshots/1080x1920-1/guide.jpg) · [guide móvil](../screenshots/720x1280-0/guide.jpg) | Programación local de prueba |
| 12 | EPG detalle | — | [program 720](../screenshots/720x1280-1/program.jpg) · [program 1080](../screenshots/1080x1920-1/program.jpg) · [program móvil](../screenshots/720x1280-0/program.jpg) | Detalle y porcentaje, falta contenido extenso |
| 13 | Catch-up | — | — | Plantillas en JVM, falta servicio autorizado |
| 14 | Timeshift temporal | — | — | Solo desplazamiento de la fuente si lo admite |
| 15 | Favoritos | — | [favorites 720](../screenshots/720x1280-1/favorites.jpg) · [favorites 1080](../screenshots/1080x1920-1/favorites.jpg) · [favorites móvil](../screenshots/720x1280-0/favorites.jpg) | Comprobar alta y baja entre sesiones |
| 16 | Recientes | — | [history 720](../screenshots/720x1280-1/history.jpg) · [history 1080](../screenshots/1080x1920-1/history.jpg) · [history móvil](../screenshots/720x1280-0/history.jpg) | Falta reiniciar con varios perfiles |
| 17 | Búsqueda | — | [search 720](../screenshots/720x1280-1/search.jpg) · [search 1080](../screenshots/1080x1920-1/search.jpg) · [search móvil](../screenshots/720x1280-0/search.jpg) | Validar resultados y teclado de TV |
| 18 | Radio | — | — | Falta sección de radio |
| 19 | Menú contextual canal | [M29](MOVIL.md) | [context 720](../screenshots/720x1280-1/context.jpg) · [context 1080](../screenshots/1080x1920-1/context.jpg) · [context móvil](../screenshots/720x1280-0/context.jpg) | Falta pulsación larga física |
| 20 | Renombrar canal | [M29](MOVIL.md) | [context 720](../screenshots/720x1280-1/context.jpg) · [context 1080](../screenshots/1080x1920-1/context.jpg) · [context móvil](../screenshots/720x1280-0/context.jpg) | Falta comprobar edición y recarga |
| 21 | Ordenar canales | [M12](MOVIL.md) | [section0 720](../screenshots/720x1280-1/section0.jpg) · [section0 1080](../screenshots/1080x1920-1/section0.jpg) · [section0 móvil](../screenshots/720x1280-0/section0.jpg) | Orden de origen probado, faltan otros criterios |
| 22 | Ocultar canales | [M29](MOVIL.md) | [context 720](../screenshots/720x1280-1/context.jpg) · [context 1080](../screenshots/1080x1920-1/context.jpg) · [context móvil](../screenshots/720x1280-0/context.jpg) | Falta ciclo ocultar y recuperar |
| 23 | Duplicados | — | — | Falta combinar fuentes alternativas |
| 24 | Multipantalla 2 | — | — | Sin mosaico de dos canales |
| 25 | Multipantalla 4 | — | — | Sin mosaico de cuatro canales |
| 26 | PiP | — | — | Depende de soporte PiP del sistema |
| 27 | Películas | — | — | Clasificación por rutas en JVM, falta catálogo completo |
| 28 | Series | — | — | Sin catálogo jerárquico de series |
| 29 | Ficha película | — | — | Faltan ficha completa y metadatos |
| 30 | Temporadas | — | — | Sin temporadas |
| 31 | Episodios | — | — | Sin secuencia de episodios |
| 32 | Continuar viendo | — | — | Validar reanudación después de reiniciar |
| 33 | Ajustes principales | R2, [M02](MOVIL.md) | [settings 720](../screenshots/720x1280-1/settings.jpg) · [settings 1080](../screenshots/1080x1920-1/settings.jpg) · [settings móvil](../screenshots/720x1280-0/settings.jpg) | Probar todos los niveles y persistencia |
| 34 | Añadir proveedor | R3, [M03](MOVIL.md), [M04](MOVIL.md) | [add 720](../screenshots/720x1280-1/add.jpg) · [add 1080](../screenshots/1080x1920-1/add.jpg) · [add móvil](../screenshots/720x1280-0/add.jpg) | Faltan proveedores reales |
| 35 | M3U | R3, [M04](MOVIL.md) | [url 720](../screenshots/720x1280-1/url.jpg) · [url 1080](../screenshots/1080x1920-1/url.jpg) · [url móvil](../screenshots/720x1280-0/url.jpg) | Importación HTTP y redirección local probadas |
| 36 | Xtream | R3, [M04](MOVIL.md) | [xtream 720](../screenshots/720x1280-1/xtream.jpg) · [xtream 1080](../screenshots/1080x1920-1/xtream.jpg) · [xtream móvil](../screenshots/720x1280-0/xtream.jpg) | JSON sintético en JVM, falta servidor autorizado |
| 37 | Stalker autorizado | R3, [M04](MOVIL.md) | — | Sin adaptador Stalker |
| 38 | Editar proveedor | R8-50, [M30](MOVIL.md) | [Menú 0.1.16](../screenshots/v0.1.16/720x1280-0/sourceactions.jpg) | Editor de URL y nombre. Pendiente cambio de archivo local |
| 39 | Cabeceras HTTP | R8-50 | [url 720](../screenshots/720x1280-1/url.jpg) · [url 1080](../screenshots/1080x1920-1/url.jpg) · [url móvil](../screenshots/720x1280-0/url.jpg) | Cabeceras adicionales en importación. Pendiente en los tres motores de reproducción |
| 40 | Actualización proveedor | R8-50, [M30](MOVIL.md) | [interval 720](../screenshots/720x1280-1/interval.jpg) · [interval 1080](../screenshots/1080x1920-1/interval.jpg) · [interval móvil](../screenshots/720x1280-0/interval.jpg) | Falta comprobar intervalo transcurrido |
| 41 | Fuentes EPG | R5, [M26](MOVIL.md) | [Guías 0.1.16](../screenshots/v0.1.16/1080x1920-1/sourceguide.jpg) | Dos XMLTV sintéticos, falta ciclo de actualización |
| 42 | Asociación EPG | R5, [M26](MOVIL.md) | [context 720](../screenshots/720x1280-1/context.jpg) · [context 1080](../screenshots/1080x1920-1/context.jpg) · [context móvil](../screenshots/720x1280-0/context.jpg) | Falta verificar reasignación tras recarga |
| 43 | Zona horaria | R8-85, [M26](MOVIL.md) | [section3 720](../screenshots/720x1280-1/section3.jpg) · [section3 1080](../screenshots/1080x1920-1/section3.jpg) · [section3 móvil](../screenshots/720x1280-0/section3.jpg) | Desplazamiento de 30 minutos en API 26, falta contraste visual |
| 44 | Estilo visual | R2, [M05](MOVIL.md), [M20](MOVIL.md) | [picture 720](../screenshots/720x1280-1/picture.jpg) · [picture 1080](../screenshots/1080x1920-1/picture.jpg) · [picture móvil](../screenshots/720x1280-0/picture.jpg) | Falta validar todos los estilos |
| 45 | Temas | [M05](MOVIL.md) | [picture 720](../screenshots/720x1280-1/picture.jpg) · [picture 1080](../screenshots/1080x1920-1/picture.jpg) · [picture móvil](../screenshots/720x1280-0/picture.jpg) · [choice 720](../screenshots/720x1280-1/choice.jpg) · [choice 1080](../screenshots/1080x1920-1/choice.jpg) · [choice móvil](../screenshots/720x1280-0/choice.jpg) | Falta verificar todos los temas |
| 46 | Colores | [M05](MOVIL.md) | [picture 720](../screenshots/720x1280-1/picture.jpg) · [picture 1080](../screenshots/1080x1920-1/picture.jpg) · [picture móvil](../screenshots/720x1280-0/picture.jpg) | Falta contraste por paleta |
| 47 | Transparencia | [M05](MOVIL.md) | [picture 720](../screenshots/720x1280-1/picture.jpg) · [picture 1080](../screenshots/1080x1920-1/picture.jpg) · [picture móvil](../screenshots/720x1280-0/picture.jpg) | Falta medir legibilidad sobre vídeo |
| 48 | Tamaño texto | [M05](MOVIL.md), [M14](MOVIL.md) | [size 720](../screenshots/720x1280-1/size.jpg) · [size 1080](../screenshots/1080x1920-1/size.jpg) · [size móvil](../screenshots/720x1280-0/size.jpg) | Comprobar desbordamiento en árabe |
| 49 | Márgenes | — | — | Falta comprobar overscan TCL |
| 50 | Configuración listas | R2, [M06](MOVIL.md), [M07](MOVIL.md), [M09](MOVIL.md), [M10](MOVIL.md), [M11](MOVIL.md) | [section0 720](../screenshots/720x1280-1/section0.jpg) · [section0 1080](../screenshots/1080x1920-1/section0.jpg) · [section0 móvil](../screenshots/720x1280-0/section0.jpg) | Falta recorrer todas las combinaciones |
| 51 | Logotipos | [M35](MOVIL.md) | — | Sin carga de logotipos |
| 52 | Numeración | [M13](MOVIL.md) | [context 720](../screenshots/720x1280-1/context.jpg) · [context 1080](../screenshots/1080x1920-1/context.jpg) · [context móvil](../screenshots/720x1280-0/context.jpg) · [section0 720](../screenshots/720x1280-1/section0.jpg) · [section0 1080](../screenshots/1080x1920-1/section0.jpg) · [section0 móvil](../screenshots/720x1280-0/section0.jpg) | Falta comprobar reasignaciones y colisiones |
| 53 | Interfaz reproductor | R8-69, [M15](MOVIL.md), [M16](MOVIL.md), [M17](MOVIL.md), [M18](MOVIL.md) | [hud 720](../screenshots/720x1280-1/hud.jpg) · [hud 1080](../screenshots/1080x1920-1/hud.jpg) · [hud móvil](../screenshots/720x1280-0/hud.jpg) | Falta verificar todas las preferencias |
| 54 | Duración HUD | R8-69, [M18](MOVIL.md) | — | Falta cronometrar el cierre |
| 55 | Decodificador | R8-69, [M21](MOVIL.md), [M24](MOVIL.md) | — | Falta alternar decodificadores ARM |
| 56 | Búfer | R8-69, [M21](MOVIL.md), [M23](MOVIL.md) | [section2 720](../screenshots/720x1280-1/section2.jpg) · [section2 1080](../screenshots/1080x1920-1/section2.jpg) · [section2 móvil](../screenshots/720x1280-0/section2.jpg) | Falta medir RAM en TCL |
| 57 | Reconexión | R8-69, [M23](MOVIL.md) | [section2 720](../screenshots/720x1280-1/section2.jpg) · [section2 1080](../screenshots/1080x1920-1/section2.jpg) · [section2 móvil](../screenshots/720x1280-0/section2.jpg) | Falta provocar caída y recuperar en directo |
| 58 | Relación aspecto | [M21](MOVIL.md), [M25](MOVIL.md) | [quick 720](../screenshots/720x1280-1/quick.jpg) · [quick 1080](../screenshots/1080x1920-1/quick.jpg) · [quick móvil](../screenshots/720x1280-0/quick.jpg) | Falta comparar Fit, Fill y Zoom |
| 59 | Pistas audio | — | [quick 720](../screenshots/720x1280-1/quick.jpg) · [quick 1080](../screenshots/1080x1920-1/quick.jpg) · [quick móvil](../screenshots/720x1280-0/quick.jpg) | AAC generado, falta cambio entre pistas |
| 60 | Subtítulos | [M21](MOVIL.md) | [section2 720](../screenshots/720x1280-1/section2.jpg) · [section2 1080](../screenshots/1080x1920-1/section2.jpg) · [section2 móvil](../screenshots/720x1280-0/section2.jpg) | Falta probar subtítulos externos y estilos |
| 61 | Estadísticas | [M19](MOVIL.md) | [diagnostics 720](../screenshots/720x1280-1/diagnostics.jpg) · [diagnostics 1080](../screenshots/1080x1920-1/diagnostics.jpg) · [diagnostics móvil](../screenshots/720x1280-0/diagnostics.jpg) | Faltan mediciones con señal variable |
| 62 | Ecualizador | — | — | DSP en JVM, falta comprobar diez bandas en TV |
| 63 | Voces claras | — | [audio 720](../screenshots/720x1280-1/audio.jpg) · [audio 1080](../screenshots/1080x1920-1/audio.jpg) · [audio móvil](../screenshots/720x1280-0/audio.jpg) | Filtros y compresión, sin separación de voces |
| 64 | Modo nocturno | — | [audio 720](../screenshots/720x1280-1/audio.jpg) · [audio 1080](../screenshots/1080x1920-1/audio.jpg) · [audio móvil](../screenshots/720x1280-0/audio.jpg) | Falta escucha comparativa |
| 65 | Perfiles audio | — | [audio 720](../screenshots/720x1280-1/audio.jpg) · [audio 1080](../screenshots/1080x1920-1/audio.jpg) · [audio móvil](../screenshots/720x1280-0/audio.jpg) | Falta verificar cambios por canal |
| 66 | Configuración mando | R2, [M21](MOVIL.md) y capturas del usuario | [Teclas y acciones en las tres resoluciones](../screenshots/v0.1.20/README.md) | Se inyectaron pulsaciones cortas y largas en API 26. Pendiente el mando físico, la revisión de todas las acciones y la paridad entre lectores |
| 67 | Pulsación larga | — | — | Falta pulsación larga sostenida en mando |
| 68 | Control parental | R2, [M27](MOVIL.md), [M28](MOVIL.md) | — | Filtros de categoría probados, falta flujo PIN |
| 69 | Perfiles usuario | — | [profiles 720](../screenshots/720x1280-1/profiles.jpg) · [profiles 1080](../screenshots/1080x1920-1/profiles.jpg) · [profiles móvil](../screenshots/720x1280-0/profiles.jpg) | Falta probar aislamiento completo |
| 70 | Copia seguridad | R8-91, [M27](MOVIL.md), [M28](MOVIL.md), [M31](MOVIL.md) | — | Exportación cifrada probada, falta SAF en TV |
| 71 | Restauración | R8-91, [M27](MOVIL.md), [M28](MOVIL.md), [M31](MOVIL.md) | — | Restauración probada en emulador, falta otro equipo |
| 72 | Diagnóstico | — | [diagnostics 720](../screenshots/720x1280-1/diagnostics.jpg) · [diagnostics 1080](../screenshots/1080x1920-1/diagnostics.jpg) · [diagnostics móvil](../screenshots/720x1280-0/diagnostics.jpg) | Falta comprobar copia del informe |
| 73 | Caché | [M32](MOVIL.md) | — | Sin administrador de caché configurable |
| 74 | Idioma | [M05](MOVIL.md) | — | Selector en Estilo visual, pendiente verificar reinicio con cuatro idiomas |
| 75 | Actualizaciones | — | — | Falta actualización con clave estable |
| 76 | Modo ligero | — | — | Sin modo ligero integral |
| 77 | Asistente inicial | — | — | Falta asistente guiado completo |
| 78 | Error de conexión | — | — | Faltan pruebas visuales de fallos de red |
| 79 | Recuperación de foco | — | [back 720](../screenshots/720x1280-1/back.jpg) · [back 1080](../screenshots/1080x1920-1/back.jpg) · [back móvil](../screenshots/720x1280-0/back.jpg) | Falta restauración tras reiniciar |
| 80 | Navegación móvil | [M35](MOVIL.md) | [preview 720](../screenshots/720x1280-1/preview.jpg) · [preview 1080](../screenshots/1080x1920-1/preview.jpg) · [preview móvil](../screenshots/720x1280-0/preview.jpg) | Falta probar teléfono físico con la lista del usuario |
