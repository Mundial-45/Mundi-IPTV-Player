# Guía de ajustes de Mundi IPTV Player

Abre **Ajustes** desde la barra o el menú del vídeo. Pulsa OK para seleccionar un valor o cambiar un interruptor. Atrás sube un nivel. El árbol reúne 112 preferencias indexadas, contando por separado las nueve teclas del mando. Consulta [las pantallas comparadas](docs/ott-navigator-references/MOVIL.md) y [los tres lectores internos](docs/LECTORES.md). Los apartados siguientes describen las funciones por tema.

## Catálogo

| Opción | Uso |
|---|---|
| Columnas | De 1 a 5. En móvil o con texto grande empieza con una. |
| Orden | A–Z, Z–A, proveedor, categoría, favoritos primero, historial, número asignado u orden de inserción M3U. Historial y Continuar conservan el orden temporal. |
| Numeración | Muestra número asignado o posición dentro de la vista. |
| Categorías | Añade la categoría debajo del título. |
| Fuentes | Muestra el proveedor. |
| Filas por página | 25, 50, 100 o 200 elementos, también en cuadrícula. |
| Inicio | Directo, películas, favoritos, historial o continuar. El inicio automático en el último canal se controla desde la barra lateral. |
| Zapping circular | Permite volver al primer elemento desde el último de la página. |
| Invertir CH +/− | Cambia el sentido de los saltos. |

Mantén pulsada una fila para asignar un número del 1 al 99999, borrar la asignación con ↺, cambiar la categoría o vincular el identificador de XMLTV. Al recargar se conservan las personalizaciones de las entradas cuya dirección sigue siendo la misma. Si introduces dígitos en el mando, la aplicación espera 850 ms y busca el número asignado en todas las fuentes activas. En caso de colisión gana el primer identificador interno. Si no encuentra ese número intenta la posición de la página actual.

## Imagen

| Opción | Uso |
|---|---|
| Tema | Fondo azul oscuro, negro, claro o marino en el catálogo. Las ventanas nativas siguen el tema de Android. |
| Color | Cinco colores para el encabezado. |
| Ancho de menú | Del 45 al 100 % al volver desde el reproductor. Con 100 % el vídeo queda fuera de vista. |
| Opacidad | 70, 80, 90 o 100 % del fondo del panel. |
| Espaciado | S, M o L para el margen vertical de cada celda. |
| Animaciones | Transición breve de la lista al cargar. Desactivada inicialmente. |
| Formato | Ajustar, rellenar, recortar, fijar ancho o fijar alto. |
| Resolución máxima | Automática o tope preferente desde 360p hasta 2160p para la selección adaptativa. Depende de las pistas ofrecidas. |
| Duración de controles | De 2 a 20 segundos. Cero mantiene los controles visibles hasta ocultarlos. |

## Reproducción

| Opción | Uso |
|---|---|
| Búfer | Automático o entre 4 y 60 segundos. El límite de memoria puede acortar el tiempo efectivo. Se aplica al abrir otra emisión. |
| Reintentos | 0, 1, 2, 3, 5 u 8 al recibir errores del reproductor. |
| Audio | Preferencia de idioma para seleccionar pistas. El ecualizador y los perfiles se encuentran en Audio de la barra lateral. |
| CC | Idioma preferido, selección automática o subtítulos desactivados. |
| Velocidad VOD | De 0,5× a 2× para películas. |
| Continuar VOD | Reanuda desde la posición guardada. |
| Salto | Entre 5 y 120 segundos en los botones de avance y retroceso de Media3 al abrir otra emisión. |
| Pantalla activa | Solicita mantener la pantalla encendida durante la reproducción. |
| Temporizador | 15, 30, 45, 60, 90, 120 o 180 minutos. Al vencer se libera el reproductor y se cierra la actividad. No se apaga el televisor. El temporizador no se transfiere. |
| Solo audio | Deshabilita la pista de vídeo. |
| Decodificador alternativo | Permite a Media3 probar otro decodificador disponible si falla la inicialización, a partir de la próxima emisión. No añade LibVLC. |

## Guía

- **Corrección horaria** desplaza la guía desde −12 hasta +14 horas en pasos de 30 minutos.
- **Programa actual** y **Programa siguiente** se pueden mostrar por separado debajo de cada título.
- **Catch-up** permite consultar 1, 2, 3, 5, 7 o 14 días anteriores en fuentes con plantilla. La consulta tiene un máximo de 400 programas por canal. La disponibilidad real la determina el proveedor.
- **Reloj** muestra horas en formato de 12 o 24 horas.

## Mando

Cada una de las teclas CH+, CH−, Menú, retroceso, avance, rojo, verde, amarillo y azul admite una asignación independiente. Puedes volver al comportamiento automático, cambiar de canal, regresar al anterior, abrir Audio, Vídeo, Favoritos, Guía, Ajustes o Directo, alternar pausa y reproducción o saltar diez segundos. La asignación depende de que el dispositivo envíe esa tecla a la aplicación. La barra lateral permite restablecer las asignaciones si reasignas Menú.

## Privacidad y control parental

**Historial** permite desactivar el registro de accesos y **Confirmar salida** controla el diálogo al salir con Atrás. Puedes borrar el historial o las posiciones VOD por separado. Desactivar el historial no borra las posiciones VOD.

El botón **Control parental** está en la barra lateral. Para activarlo, introduce dos veces un PIN de 4 a 12 dígitos. El PIN se guarda cifrado localmente y es común a los perfiles de esta instalación. Cinco errores consecutivos bloquean el acceso durante un minuto.

1. Abre Control parental y desbloquea con el PIN.
2. Mantén pulsada una fila para bloquear o liberar la URL del canal o el nombre de la categoría. El bloqueo afecta a las coincidencias dentro del perfil.
3. Vuelve a Control parental y selecciona el candado. El bloqueo también vuelve al salir de la actividad. Los selectores de archivo pueden requerir desbloquear otra vez.
4. Comprueba en el perfil las entradas que se ocultan. El filtro adicional busca las cadenas adult, xxx y 18+ en nombres de canales y grupos. Puede cometer errores. No es una clasificación por edades ni garantiza que se oculte todo el contenido para adultos.

Las reglas de bloqueo y el PIN son locales. No se trasladan con las copias. Al cambiar de equipo o reinstalar, revisa las reglas antes de dejar el dispositivo a menores. No hay recuperación del PIN mediante servidores.

## Opciones incorporadas en 0.1.7

Esta ampliación introdujo 13 entradas. Los valores del mando son alternativas dentro de las nueve teclas existentes.

| Sección | Ajustes y efecto |
|---|---|
| Catálogo | **Espera al cambiar canal** agrupa pulsaciones rápidas de CH antes de abrir la última emisión seleccionada. Entre 0 y 1200 ms. |
| Imagen | **Reloj en vídeo**, **Mostrar segundos** y **Tamaño del reloj** permiten ocultarlo o situarlo en cualquiera de las cuatro esquinas. Usa el formato de 12 o 24 horas de Guía. |
| Imagen | **Margen de pantalla** añade espacio en el catálogo y desplaza el reloj hacia el centro para televisores que recortan los bordes. |
| Imagen | **Estilo**, **tamaño** y **margen inferior de subtítulos** afectan a las pistas de texto de Media3. Los subtítulos de imagen y los que ya forman parte del vídeo tienen limitaciones. |
| Reproducción | **Búfer VOD** puede sustituir el valor general al abrir una película. Automático hereda el ajuste general. |
| Reproducción | **Audio en vista previa** permite silenciar el vídeo al volver al catálogo. **Paso de volumen** regula el volumen interno del reproductor en saltos de 1, 2, 5, 10 o 20 puntos sin modificar el televisor. |
| Reproducción | **Atrás en vídeo** permite consultar el catálogo, detener la emisión o intentar PiP del sistema donde esté disponible. |
| Guía | **Horas visibles** adapta la cuadrícula a una ventana de 1, 2, 3 o 4 horas. |

Abre **▦ Guía** en la barra lateral. Las flechas horizontales desplazan la ventana horaria. Los botones de 24 horas cambian de día. Ahora devuelve la guía al intervalo actual. La estrella alterna favoritos. Las flechas verticales recorren grupos de ocho canales. Selecciona un nombre para reproducirlo o mantén pulsado para consultar su programación. Selecciona un programa para consultar los detalles. En el diálogo, Directo abre el canal actual y Guía permite localizar la emisión anterior si la fuente la ofrece.

Las acciones añadidas al mando son silencio, subir y bajar volumen, volver al punto predeterminado de la emisión, PiP y cuadrícula horaria. En VOD el punto predeterminado suele ser el inicio.

## Reproducción y diagnóstico en 0.1.12

- **Audio compatible sin efectos** abre la siguiente emisión con el motor de audio estándar, sin el ecualizador de Mundi. Los reintentos también omiten el DSP. Para probarlo de nuevo en el mismo canal, cambia de canal y vuelve.
- **Preferir vídeo por software** prioriza los decodificadores disponibles en Android para el formato solicitado. Puede aumentar mucho el uso de CPU. Desactívalo si la imagen pierde fluidez.
- **INFO** durante la reproducción abre la rueda. Arriba y abajo cambian de canal, el centro pausa o reanuda. **MENU** abre las opciones de reproducción con la asignación predeterminada. Atrás cierra el panel.
- **Ajustes → Diagnóstico** permite copiar dimensiones, API, arquitectura y, durante la reproducción, formatos, contadores y búfer. Dos mediciones separadas por unos segundos permiten distinguir una imagen detenida de un flujo que sigue entregando fotogramas. Los contadores de audio no miden volumen audible.
- Mantén pulsado el canal y elige **Reproducir con Android** o **Lire avec Android**. Usa VideoView y los códecs del sistema. Este modo carece del procesador de voz de Mundi y de sus controles de pistas. Atrás cierra el visor.

## Menús y listas en 0.1.14

En **Ajustes → Buscar**, escribe parte del nombre de una preferencia en el idioma de la aplicación. La búsqueda admite varias palabras y también compara el nombre de la sección. Elige un resultado para situarte sobre el ajuste. Pulsa OK para cambiar su valor.

En **Ajustes de listas → Presentación de listas → Lista compacta** puedes desactivar la presentación de dos líneas y recuperar el espaciado anterior. La opción compacta se aplica en una columna. Para mostrar el título del programa, asocia la guía XMLTV y activa el programa actual en Guía.
