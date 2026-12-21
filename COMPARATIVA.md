# OTT Navigator 1.7.6.1 y Mundi 0.1.7

## Qué se pudo comprobar

El manifiesto binario aportado declara el paquete studio.scillarium.ottnavigator, versión 1.7.6.1 y código 26110708. Android AAPT2 leyó el manifiesto y la tabla compilada junto con las carpetas de recursos y activos. Se identificaron 1.713 identificadores de texto y 451 de diseño, incluidos los de bibliotecas externas. De los textos, 194 empiezan por cfg_ y 66 por settings_.

Los 260 identificadores incluyen rótulos, títulos de sección, explicaciones, alternativas para una misma opción y referencias comerciales. No permiten saber cuántos ajustes están habilitados, en qué dispositivos funcionan o qué hace cada controlador. La información disponible tampoco demuestra que una función ausente de las etiquetas no exista. No se ejecutó OTT Navigator. Ningún archivo de esa aplicación se distribuye con Mundi.

## Comparación funcional

Los recuentos agrupan los 260 nombres por palabras clave, asignando cada uno al primer grupo coincidente en el orden de esta tabla. Son orientativos. El estado se refiere al código de Mundi y las pruebas específicas se detallan en [PROGRESS.md](PROGRESS.md).

| Área | Textos | Disponible en Mundi | Diferencias y trabajo pendiente |
|---|---:|---|---|
| Comercio | 11 | Sin anuncios propios ni suscripción | Compras y licencias premium excluidas |
| Frecuencia y resolución | 5 | Tope preferente de resolución de Media3 | Cambio automático de frecuencia, modos fraccionarios y exclusiones de pantalla |
| Guía y archivo | 14 | XMLTV, corrección horaria, actual y siguiente, cuadrícula de 1 a 4 horas, navegación por días, enlace manual y plantillas de archivo | Carga de EPG bajo demanda, caducidad y avisos |
| Mando y gestos | 29 | Nueve teclas, 19 asignaciones incluida la automática, volumen, silencio, guía, PiP y regreso al punto predeterminado | Gestos de pellizco, brillo, voz y asignaciones por contexto |
| Control parental | 9 | PIN local, categorías y canales bloqueables, filtros básicos por nombre | Separar códigos de administración y acceso, políticas por perfil infantil |
| Red y biblioteca | 10 | HTTP, HTTPS, cabeceras User-Agent y Referer, archivos por selector Android | Descubrimiento DLNA, biblioteca en red, reglas de reconciliación de elementos |
| Proveedores y canales | 43 | Listas y API Xtream, renombrar, ocultar, cambiar categoría, ordenación, numeración y control de duplicados por URL dentro de la fuente | Prioridad de logotipos locales y remotos, normalización por país, zona horaria o calidad, orden por frecuencia y fusión configurable entre fuentes |
| Audio y subtítulos | 8 | Idioma, estilo, tamaño, margen, pasos de volumen, solo audio y DSP de voz | Servicio de audio en segundo plano, pruebas de subtítulos incrustados y multicanal en hardware |
| Reproducción y PiP | 70 | Ajustes independientes de búfer VOD y directo, espera de zapping, reloj, formato de imagen, vista previa silenciable, PiP del sistema y reproductor externo | Distintos diseños de controles, vista previa del punto de avance, decodificación con VLC, selección automática de aplicaciones, mosaico y PiP interno |
| Inicio y sistema | 7 | Pantalla inicial elegible y último canal | Inicio al arrancar Android, integración con lanzador, búsqueda del sistema y accesos directos |
| Apariencia | 29 | Cuadrícula del catálogo, tema, color, márgenes de TV, reloj, opacidad y animación | Fondos personalizados, estilos de tipografía y efectos de foco |
| Actualizaciones | 7 | Consulta manual de versiones y refresco periódico de fuentes mientras la actividad existe | Canal de versiones y actualización de aplicación con verificación del firmante, intervalos separados para cada tipo de catálogo |
| Otras etiquetas | 18 | Búsqueda, copias cifradas, restablecimiento por sección e idioma según sistema | Idioma independiente del sistema, metadatos externos y restablecimiento completo |

## Otras familias identificadas fuera de esos dos prefijos

| Indicio en los archivos | Alcance que sugiere | Estado de Mundi |
|---|---|---|
| Pantallas de catálogo y referencias a temporadas | VOD con episodios, orden de filas, listas de vistos y recomendaciones por género o intérprete | Catálogo básico, favoritos y continuación. Falta la jerarquía de series |
| Pantalla de estudio y acciones de sonido | Varias emisiones, ampliar o quitar una y seleccionar el audio | Un reproductor con PiP de Android. Falta controlar capacidad y límites del proveedor para un mosaico |
| Etiquetas de archivo | Programas recientes, próximos a caducar, seguimiento y ver más tarde | Reproducción diferida desde XMLTV según la fuente |
| Etiquetas de radio | Emisoras, carátulas, historial musical y búsqueda de canciones | Se pueden reproducir fuentes compatibles. Sin catálogo específico de radio |
| Etiquetas deportivas | Agrupación por disciplina y visualización simultánea | Sin sección deportiva especializada |
| Servicios y proveedores Android | Cast, audio de fondo e integración con búsqueda del sistema | No implementados |
| Diseños QR | Presentación de un código | No prueba que exista un lector. Mundi aún no importa por QR |
| Servicios de grabación | Grabación y programación | Excluidos expresamente del proyecto |

## Prioridades para televisión Android 8

1. Validar en un TCL la guía, el cambio de canal, los márgenes de pantalla y los ajustes de voz en sesiones largas.
2. Ampliar el catálogo con logotipos de carga diferida, normalización de nombres y fuentes alternativas sin aumentar la memoria de forma ilimitada.
3. Completar series y programas anteriores, con metadatos y filtros.
4. Incorporar multipantalla solo cuando haya capacidad de decodificación y conexiones autorizadas suficientes.
