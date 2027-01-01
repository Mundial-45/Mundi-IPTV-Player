# Guía de ajustes de Mundi IPTV Player

## Idioma en 0.1.129

**Ajustes → Sistema → Idioma** aplica español, inglés, francés, árabe (derecha a izquierda) o el idioma del sistema al momento. La elección se conserva al reiniciar y al actualizar. Si el sistema no está en ES, EN, FR o AR y no hay idioma guardado, la aplicación usa español.

## VPN en 0.1.129

IKEv2 pide al servidor FastVPN la identidad `vpn.wlvpn.com`. El certificado se sigue comprobando con las raíces del sistema y las raíces públicas de GoDaddy y Starfield. Si el registro muestra que no se pudo leer la lista de revocación de GoDaddy, la conexión no se corta por ese aviso.

## VPN en 0.1.128

Si IKEv2 no conecta, **Estado** indica si el certificado del servidor no es de confianza, si el usuario o la contraseña no coinciden, o si el servidor no responde. **Diagnóstico VPN** muestra la misma causa. El último cierre del proceso VPN lleva fecha y solo aparece si ocurrió después del último arranque correcto.

## VPN en 0.1.127

Si charon no puede cargar sus plugins o no arranca, **Estado** y **Diagnóstico VPN** muestran el error y la VPN no reintenta en bucle. El informe incluye la excepción Java del proceso VPN si ese proceso se cierra.

## VPN en 0.1.126

En **Ajustes → Red y conexión → VPN → Diagnóstico VPN** se ve si el túnel está realmente conectado, el servidor, la IP fijada, la IP de salida, el último estado de charon, el final del registro y el último cierre del proceso VPN. **Copiar** deja el informe en el portapapeles, sin la contraseña. Un error de usuario, de red o de certificado no cambia el modo. Si el proceso VPN se cierra, el modo vuelve a Sin VPN y el aviso abre ese diagnóstico.

## VPN en 0.1.125

Si IKEv2 no llega a arrancar o la aplicación se cierra, al abrir de nuevo el modo pasa a **Sin VPN**. La cuenta y la lista de servidores se conservan. Un aviso indica que la VPN se apagó porque falló.

## VPN en 0.1.124

En **Ajustes → Red y conexión → VPN** elige **Sin VPN**, **IKEv2 integrada** u **OpenVPN for Android**. IKEv2 pide el usuario y la contraseña de red de FastVPN una sola vez y los guarda cifrados. Añade servidores en orden: país, ciudad y nombre, o escribe el nombre. El primero es el que se usa. Si cae, se reintenta ese mismo servidor y la misma IP. Solo después de varios fallos pasa al siguiente y lo avisa. Puedes volver al servidor 1 al abrir la aplicación o quedarte en el que funcionó. El estado muestra el servidor, la IP fijada y, si se puede consultar, la IP de salida. Con la VPN activa no se reproduce nada mientras reconecta. Mi Freebox sigue apartando esta VPN y la recupera al salir.



## Mando en la versión 0.1.68

Mantén OK para abrir la barra horizontal. Izquierda y derecha mueven el foco entre sus botones y se detienen en los extremos. OK activa la selección. Atrás cierra la barra y recupera las asignaciones del mando. Android Player conserva su menú vertical con arriba y abajo.

## Barra y sonido en 0.1.67

La barra termina en Ajustes. Historial se puede mostrar u ocultar en **Ajustes → Apariencia → Pantalla de inicio → Módulos habilitados**. Se conserva la preferencia anterior de Recientes.

Durante la reproducción, mantén pulsado OK con la asignación predeterminada. **Audio** selecciona la pista del vídeo. **Ecualizador** modifica el sonido. En VLC, MPV y Android Player los perfiles aplican las bandas de frecuencia para la reproducción actual. Normal desactiva el ajuste. Personalizado usa las bandas configuradas en Ajustes → Reproductor → Audio. Android Player requiere un ecualizador disponible en el dispositivo. El balance y la compresión dependen del procesamiento PCM de Media3.

En **Ajustes → Fuentes**, elige una lista y pulsa **Actualizar** debajo de **Eliminar**. Se muestra el progreso y el resultado de esa lista. Los enlaces directos a un único vídeo o canal no tienen una lista que actualizar.

## Menú de la versión 0.1.65

| Sección | Opciones destacadas |
|---|---|
| Fuentes | Listas y proveedores |
| Apariencia | Pantalla de inicio, tema y colores |
| Canales y categorías | Logotipos, tarjetas, orden y filtros |
| Reproductor | Lector, audio, subtítulos y escala |
| Interfaz del reproductor | Reloj, franja y controles |
| Red y conexión | Búfer, reintentos y esperas |
| Guía EPG | XMLTV y programación |
| Películas y series | Reanudación y velocidad |
| Perfiles y privacidad | Control parental e historial |
| Sistema | Copia de seguridad, mando y gestos, idioma, actualizaciones y diagnóstico |

En **Ajustes**, la primera opción es **Fuentes**. Para exportar o restaurar, abre **Ajustes → Sistema → Copia de seguridad**. Restaurar reemplaza los datos actuales.

## Navegación y ajustes en 0.1.62

Con el comportamiento predeterminado, Atrás cierra primero los controles si están abiertos. Desde el vídeo vuelve a la lista y desde los canales agrupados vuelve a categorías.

- **Canales y categorías** contiene los tamaños de canal y categoría y la anchura de tarjetas. En **Descripción del elemento** se elige si mostrar el programa actual y el siguiente.
- **Reproductor** permite elegir el lector. En **Red y conexión** están los búferes de directo y VOD.
- **Interfaz del reproductor → Reloj durante el vídeo** agrupa el formato, la posición y el tamaño del reloj.
- **Apariencia → Pantalla de inicio → Módulos habilitados** permite ocultar accesos del inicio.

## Logotipos en 0.1.58

En **Ajustes → Canales y categorías → Logotipos → Logos de GitHub · Mundi** selecciona **Prioritario** para ver primero los retratos y las imágenes de Mundi. **Solo si falta el logo** mantiene las fuentes anteriores en primer lugar. **Desactivado** excluye GitHub. Las opciones de logotipos desactivados y solo carpeta se respetan.

Los nombres árabes y latinos de recitadores identificados comparten retrato. La aplicación elimina los márgenes totalmente transparentes al mostrar la imagen y conserva la proporción. Los fondos que forman parte de un archivo opaco se mantienen.

Los índices locales se actualizan con cada compilación. Los retratos proceden del directorio [SurahQuran](https://surahquran.com/mp3/). Para las cadenas se consultaron [IPTV-org](https://iptv-org.github.io/api/) y [RMC](https://www.rmcplus.fr/). El archivo Logos/artwork.tsv registra las fuentes individuales.

## Directo en 0.1.53

En **Ajustes → Canales y categorías**, elige el tamaño del nombre de canal y el tamaño del nombre de categoría por separado. Ambos admiten de 14 a 28 sp en pasos de 2. Los valores iniciales son 20 y 18 sp. El zoom del catálogo escala ambos.

La fila mantiene su altura con cualquier duración o título de programa. Si falta espacio, la guía se acorta con puntos suspensivos. Consulta el panel de detalles para leer el programa. Al pulsar Atrás desde los canales vuelves al grupo elegido. En la lista sobre el vídeo, pulsa Atrás de nuevo para cerrar las categorías.

En **Ajustes → Apariencia → Tema** puedes elegir Noche, Negro, Día, Océano, Grafito, Ciruela o Ámbar. Los primeros cuatro conservan las posiciones de los temas anteriores.


## Catálogo, guía y menú Media3 en 0.1.52

Al abrir **Directo**, Mundi muestra solo las categorías. Entra en un grupo con OK o →. Entonces aparecen los canales y la guía a la derecha; al subir o bajar, la guía sigue al canal resaltado. Atrás o ← vuelve a las categorías y deja el foco en el grupo de origen.

En categorías y en canales, ↓ en el último elemento pasa al primero y ↑ en el primero pasa al último.

**Ajustes → Canales y categorías → Anchura de tarjetas** fija el ancho de las tarjetas de categoría y de canal. El valor inicial es **40 %**. En un teléfono en vertical el ancho no baja de un mínimo legible.

Con el foco en un canal, → abre la lista de programas de ese canal. ← o Atrás vuelve al canal. Un programa futuro ofrece **Empezar a reproducir cuando empiece el programa**. Si ya está programado, la fila muestra ⏱ y la misma acción lo cancela. El recordatorio y el catch-up siguen disponibles.

La barra de progreso del programa actual queda debajo de la línea EPG.

Durante la reproducción Media3, Menú o mantener OK abre una barra inferior con **Audio**, **Pistas**, **Formato**, **★ Favoritos**, **Reproducir con Android**, **Reproducir con VLC** (edición completa), **Lector interno** y **×**. Velocidad, PiP, CH, Ajustes, volumen, Guía, acciones rápidas y Diagnóstico siguen en el mando, la barra lateral y Ajustes. Si no hay fps o bitrate, la cabecera no muestra `-1`.

Los logotipos se guardan en el almacenamiento interno de la aplicación, ya reducidos, para reaparecer al momento al volver a abrir Mundi.

## LibVLC y MPV en 0.1.51

La edición completa vuelve a incluir LibVLC 3.6.5 tal como lo publica VideoLAN, con su propio `libc++_shared.so`. MPV carga `libmpv_shared.so`, un runtime C++ aparte, para seguir abriendo en `armeabi-v7a`. Lite no incluye VLC, MPV ni esos runtime C++. Media3, NextLib, TiVi, OttN y Android no cambian. Si VLC no puede enlazar las bibliotecas nativas, el aviso y Diagnóstico muestran un fragmento del motivo.

## TiVi, OttN y reproductor externo en 0.1.50

En **Ajustes → Reproductor → Lector interno** y en el selector por canal aparecen **TiVi**, **OttN** y **Reproductor externo**. Los lectores anteriores no cambian de sitio.

**TiVi** usa Media3 con `SurfaceView`, vídeo por MediaCodec y FFmpeg de NextLib solo para audio. En televisores, si el ecualizador está en Normal, intenta reproducción en túnel y, si el decodificador o el audio no arrancan, reabre el mismo canal sin túnel. El directo `.ts` pide al menos 5 s de búfer, arranca hacia 0,8 s y no persigue el borde en vivo. Si la imagen se congela unos 7 s, reabre el canal.

**OttN** empieza con MediaCodec primero. Desde 0.1.76 ya no pasa a otro lector: si falla el decodificador, reintenta por software dentro de OttN.

**Reproductor externo** abre el canal en otra aplicación de vídeo instalada, con el título y las cabeceras User-Agent y Referer cuando el reproductor las admite. Si no hay ninguna, Mundi lo indica y no cierra el catálogo.

MPV, solo en la edición completa, empaqueta `libmpv_shared.so` para que `libmpv.so` cargue también en `armeabi-v7a` sin sustituir el libc++ de LibVLC. Si aún fallara el enlace nativo, el aviso incluye un fragmento del motivo.

## Directo HD, congelación y MPV en 0.1.49

El directo `.ts` usa `SurfaceView` y un búfer más holgado para HD/FHD. Media3, Fast, Classic, Live+ y NextLib dejan MediaCodec primero; FFmpeg de NextLib entra si el hardware no abre el formato o si activas **Preferir vídeo por software**. Si la imagen se queda fija unos 7 segundos con el canal en marcha, Mundi reabre el mismo directo sin cambiar de emisora. MPV, solo en la edición completa, espera a su superficie y usa `mediacodec-copy`. En Lite, MPV sigue sin estar disponible.

## Foco del mando y guía de Directo en 0.1.48

En el catálogo, ↑ ↓ ← → recorren la barra lateral, las categorías y los canales. El elemento con foco muestra un borde menta. Si el foco se pierde al cambiar de categoría o al actualizar la lista, vuelve al panel en el que estabas.

En Directo, ← abre las categorías, → vuelve a los canales y ↑ desde la primera fila pasa a **×** o **Categorías**. En 0.1.52, → sobre un canal entra en la lista EPG de la derecha.

**A continuación** permanece en un bloque compacto anclado abajo del panel derecho, con el programa actual arriba. El ajuste **Siguientes en Directo** sigue entre 1 y 8 programas.

## Actualizar la aplicación en 0.1.47

En **Ajustes → Sistema → Actualizar aplicación** aparece la versión instalada y la edición, por ejemplo `v0.1.52 · Full` o `v0.1.52 · Lite`. La misma entrada está en **Ajustes avanzados**, junto a **Consultar versiones**.

Pulsa OK para comprobar GitHub. Mundi indica si ya estás al día, si hay una versión nueva o si falló la red. Si hay actualización, muestra el número, el tamaño y un resumen. **Descargar e instalar** baja solo el APK de tu edición. Puedes cancelar. Nada se descarga ni se instala sin esa acción.

En Android 8 o posterior, si el sistema pide permiso para instalar aplicaciones desconocidas, actívalo para Mundi IPTV Player y vuelve a pulsar **Instalar**. El archivo ya descargado se reutiliza.

Abre **Ajustes** desde la barra o el menú del vídeo. Pulsa OK para seleccionar un valor o cambiar un interruptor. Atrás sube un nivel. El árbol reúne las preferencias de cada perfil, incluidas las asignaciones del mando. Consulta [los lectores internos](docs/LECTORES.md). Los apartados siguientes describen las funciones por tema.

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
| Reintentos | De 0 a 30 al recibir errores del reproductor. |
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

### Directo y programación desde 0.1.25

En el catálogo principal de Directo, con un panel de 600 dp o más, la guía aparece a la derecha de los canales. En la primera columna, ← vuelve al grupo activo aunque hayas bajado por la lista. Suelta y vuelve a pulsar ← para pasar a la barra lateral. Desde los grupos, → regresa a los canales.

Con el vídeo a pantalla completa, pulsa **OK**, **↑** o **↓** para abrir Directo. Si has personalizado esos botones, asigna Directo en la sección de mando. El panel cubre la pantalla y la reproducción continúa debajo. Atrás cierra el panel.

- La columna izquierda muestra el programa en curso debajo de cada canal al abrir el grupo. Si falta, indica «Sin programación». Recorre los canales con ↑ y ↓. Izquierda abre las categorías. El foco permanece en la lista, en Categorías o en ×.
- La derecha sigue al canal resaltado. Muestra el horario, título, progreso y descripción del programa actual. **A continuación** queda abajo, en filas compactas, con los programas siguientes configurados (4 de inicio, hasta 8). Pulsa sobre la descripción para expandirla. En pantalla táctil, mantén pulsado el canal para consultar su guía sin sintonizarlo.
- Pulsa OK o toca una fila para sintonizar el canal. Si ya está sonando, el panel simplemente se cierra.
- Se necesita una guía XMLTV asociada al canal. Se respeta la corrección horaria. Si falta la emisión actual, aparecen los próximos espacios disponibles.
- Con el panel cerrado, ←, →, CH+ y CH− cambian de canal con sus asignaciones de fábrica. El catálogo permanece oculto mientras se prepara la nueva emisión. Puede haber un intervalo negro de carga.

En **Ajustes → Sistema → Mando y gestos** (francés **Réglages → Système → Télécommande et gestes**), selecciona la tecla y después la acción. La segunda línea muestra la asignación. La marca verde indica la opción actual. Hay 23 entradas para pulsaciones cortas y 23 para largas. Los cambios se guardan por perfil y se incluyen en la exportación cifrada.

| Tecla | Pulsación corta de fábrica | Pulsación larga de fábrica |
|---|---|---|
| OK o Intro | Directo | Menú del lector |
| Izquierda | Canal anterior de la lista | Retroceder 20 segundos en vídeo bajo demanda o archivo |
| Derecha | Canal siguiente | Diagnóstico de emisión |
| Arriba | Directo | Buscar canales o programas |
| Abajo | Directo | Historial |
| Menú | Menú | Menú |
| Rojo, verde, amarillo, azul | Controles y programa, cuadrícula, buscar, pausa fuera del directo | — |
| Volumen − y +, silencio | Volumen interno, silencio | — |
| Buscar, borrar | Voz, último canal | — |
| CH+, CH−, página arriba y abajo | Siguiente, anterior, anterior, siguiente | — |
| Play/Pausa | Pausar o continuar fuera del directo | — |
| Atrás, rebobinar y avanzar | Comportamiento habitual | — |

Activa **0–9 · Dejar al sistema** para desactivar la sintonización numérica. **Restablecer mando** solicita confirmación y borra únicamente las asignaciones y esta opción del perfil activo. INFO sigue abriendo la rueda de acciones.

La configuración se lee en los tres lectores a pantalla completa. Para asignar varias teclas a Directo, elige la entrada corta de OK, ↑ y ↓ por separado y selecciona Directo en cada una. Se conservan las seis asignaciones largas originales y las otras 17 quedan libres por defecto. **Teclado A–Z** permite configurar cada letra sin modificadores y se restablece junto con el mando.

Los menús y el catálogo conservan sus propios controles. En la barra de VLC, las flechas y OK navegan por los botones. Atrás permite cerrarla. Android usa su controlador nativo cuando está visible. Los saltos dependen del soporte de la emisión. Directo abre la lista y la programación sobre el vídeo sin cambiar de lector. Atrás cierra el panel. Seleccionar el canal que ya está reproduciéndose también cierra la lista. Izquierda abre las categorías. Favoritos e Historial vuelven al catálogo, cuya vista previa solo está disponible con Media3. Los efectos de audio y PiP son de Media3. VLC tiene selección de audio y subtítulos y ajuste de aspecto. Android no incluye esos selectores. El televisor puede reservar teclas. La búsqueda por voz abre el reconocedor instalado, que puede procesar la voz en línea. El brillo afecta a la ventana si la pantalla lo permite. En Media3 el volumen se modifica en el reproductor. VLC y Android modifican el volumen multimedia del sistema. PiP requiere soporte del sistema.

El desplazamiento requiere una fuente que permita buscar. Volver al principio usa el inicio del VOD o del archivo, o la hora XMLTV si está dentro de la ventana del directo. El archivo reciente muestra hasta 100 programas terminados del canal con plantilla de reproducción. Recién empezados consulta los últimos diez minutos. Otra fuente busca títulos iguales en los proveedores activos. Ambos selectores muestran hasta 200 resultados y aplican los filtros parentales.

## Privacidad y control parental

**Historial** permite desactivar el registro de accesos y **Confirmar salida** controla el diálogo al salir con Atrás. Puedes borrar el historial o las posiciones VOD por separado. Desactivar el historial no borra las posiciones VOD.

El botón **Control parental** está en la barra lateral. Para activarlo, introduce dos veces un PIN de 4 a 12 dígitos. El PIN se guarda cifrado localmente y es común a los perfiles de esta instalación. Cinco errores consecutivos bloquean el acceso durante un minuto.

1. Abre Control parental y desbloquea con el PIN.
2. Mantén pulsada una fila para bloquear o liberar la URL del canal o el nombre de la categoría. El bloqueo afecta a las coincidencias dentro del perfil.
3. Vuelve a Control parental y selecciona el candado. El bloqueo también vuelve al salir de la actividad. Los selectores de archivo pueden requerir desbloquear otra vez.
4. Comprueba en el perfil las entradas que se ocultan. El filtro adicional busca las cadenas adult, xxx y 18+ en nombres de canales y grupos. Puede cometer errores. No es una clasificación por edades ni garantiza que se oculte todo el contenido para adultos.

Las reglas de bloqueo se incluyen en las copias nuevas. El PIN se conserva localmente y debes configurarlo en el dispositivo de destino.

## Opciones incorporadas en 0.1.7

En esta versión se introdujeron 13 entradas. Desde la 0.1.20, consulta la sección [Mando](#mando) para ver las asignaciones actuales.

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
- **INFO** durante la reproducción abre la rueda. Arriba y abajo cambian de canal, el centro abre Directo durante una emisión y pausa o reanuda fuera del directo. **MENU** abre las opciones de reproducción con la asignación predeterminada. Atrás cierra el panel.
- **Ajustes → Sistema → Diagnóstico** permite copiar dimensiones, API, arquitectura y, durante la reproducción, formatos, contadores y búfer. Dos mediciones separadas por unos segundos permiten distinguir una imagen detenida de un flujo que sigue entregando fotogramas. Los contadores de audio no miden volumen audible.
- Mantén pulsado el canal y elige **Reproducir con Android** o **Lire avec Android**. Usa VideoView y los códecs del sistema. Este modo carece del procesador de voz de Mundi y de sus controles de pistas. Atrás cierra el visor.

## Menús y listas en 0.1.14

En **Ajustes → Buscar**, escribe parte del nombre de una preferencia en el idioma de la aplicación. La búsqueda admite varias palabras y también compara el nombre de la sección. Elige un resultado para situarte sobre el ajuste. Pulsa OK para cambiar su valor.

En **Canales y categorías → Presentación de listas → Lista compacta** puedes desactivar la presentación de dos líneas y recuperar el espaciado anterior. La opción compacta se aplica en una columna. Para mostrar el título del programa, asocia la guía XMLTV y activa el programa actual en Guía.

### Franja al sintonizar desde 0.1.26

En directo, al comenzar la reproducción aparece durante tres segundos por defecto el nombre del canal, el reloj y, si hay guía asociada, los horarios, el título actual, su progreso y el siguiente programa. La franja no recibe el foco. Cambiar de canal reinicia el tiempo. Al volver a elegir el canal en curso se muestra de nuevo.

OK breve abre Directo. Mantén OK para abrir los controles de VLC, Android o el menú de Media3. En VLC y Android también puedes mantener el dedo sobre el vídeo. Si habías personalizado el mando, elige **Abrir menú** para **Pulsación larga · OK**. En VLC y Android la tecla Menú abre acciones rápidas e INFO consulta la información.

### Fase 1 · Recuperación de canales en directo

En **Ajustes → Red y conexión**, la **Espera inicial** limita el tiempo hasta que Android indica que el canal está preparado o VLC anuncia reproducción. Si falla el arranque en Android con el cambio automático activado, el siguiente lector es VLC en la edición completa o Media3 en Lite. VLC es el último lector de la cadena.

En **Red y conexión** puedes elegir los siguientes valores.

- **Reintentos** permite de 0 a 30 reaperturas por sintonización. El valor 0 desactiva los reintentos, independientemente de la alternativa automática de inicio.
- **Espera para reintentar** admite un intervalo fijo o automático. En NextLib en directo, Automático reintenta sin espera adicional. En los demás casos Automático espera 1, 2, 4, 8 y hasta 16 segundos. Cambiar de canal o cerrar la reproducción evita que vuelva el canal anterior.
- **Límite de carga** determina cuánto tiempo puede permanecer detenida la posición del directo en VLC y Android. Se comprueba cada segundo. La pausa se excluye cuando el lector la comunica. Media3 conserva su vigilancia de fotogramas y carga.
- **Omitir canales fallidos** permite saltar temporalmente un canal al agotar los intentos. Se puede volver a elegir manualmente.

En VLC y Android, un fin de emisión de un canal clasificado como directo también activa la recuperación. Si un vídeo tiene imagen fija pero su contador sigue avanzando, esta comprobación de posición puede no detectarlo. Las películas no usan esta recuperación de directo.

### Fase 2 · Directo, avisos y controles

**Ajustes → Red y conexión → Reintentos** permite elegir cada número del 0 al 30. El valor inicial es 3. Con 0 no se repite automáticamente el intento con ese lector. El cambio automático de lector durante la apertura se configura aparte. Para cada canal, 3 permite una primera apertura y tres reaperturas.

En un corte de directo, el aviso inferior indica el tipo de error disponible y el intento. Cuando se agotan los intentos, el reproductor sigue abierto. Pulsa OK y vuelve a elegir el canal para reintentarlo. También puedes cambiar con ←, → o CH±. Si el lector no indica una causa concreta se muestra un error genérico.

En directo no se muestran controles de reproducción, pausa ni desplazamiento temporal. Las flechas siguen cambiando de canal. Mantén ↓ para consultar los últimos canales. Tras elegir uno, ↓ breve vuelve a recientes. Atrás u otra acción devuelve ↓ a su comportamiento normal.

En **Interfaz del reproductor → Menú y controles en pantalla** puedes elegir la duración y el formato de la franja. Barra muestra los dos programas, compacto prioriza el actual, grande añade descripción, línea reúne nombre y emisión, placa ocupa parte del ancho, unificado llega a los bordes y arriba y abajo separa cabecera de programación.

En **Reproductor** puedes activar por separado gestos opcionales. Desliza verticalmente a la izquierda para modificar el brillo de la ventana y a la derecha para ajustar el volumen multimedia del sistema. Pellizca con dos dedos para ampliar o reducir la imagen. Un doble toque lateral en directo cambia de canal. El doble toque para pausar solo está disponible fuera del directo.

## 0.1.27 · Lector fijo y Mundi Live+

Elige un lector en **Ajustes → Reproductor → Lector interno**. Con **Priorizar lector global** activo, la elección explícita prevalece sobre canal y proveedor. Si lo desactivas se recupera su prioridad habitual. Los reintentos conservan el lector. Únicamente **Automático** permite pasar de Fast a Classic al fallar el inicio. La selección manual puntual sigue disponible. El archivo usa Media3.

**Mundi Live+** usa Media3 y vuelve al borde del directo hasta tres veces por instancia si se queda fuera de su ventana. Tras 60 segundos desde la preparación del canal vuelve a disponer de los intentos configurados. **Ajustar frecuencia** es opcional para Media3. Por defecto solicita un modo de la misma resolución y restaura la preferencia del sistema al salir.

**Reproductor → Escala** incluye corrección 16∶9, ampliación vertical para retirar líneas de los bordes y textura de grano estática en Media3. **Audio con pantalla apagada** activa una notificación en Media3. Apaga la pantalla mientras reproduce, sin salir de la aplicación. Esta opción no mantiene abierta una sesión parental desbloqueada. La sesión multimedia permite cambiar de canal y detener, o reproducir y pausar contenido bajo demanda.

**Listas** permite elegir la vista previa automática tras 850 ms de foco y su perfil Media3. Requiere tener la vista previa activa y sustituye la emisión anterior. **Mediateca** permite preguntar si se desea reanudar, con la reanudación activada.

### Navegación y selección de canal · fase 3

Barra automática, lateral o inferior con 3–8 columnas, ayudas, zoom, foco y fondo HTTPS opcional. Al confirmar otro canal se retira la imagen anterior antes de consultar la fuente. Falta validar la transición en un TCL físico.

### Canales y guía de Directo

En Ajustes → Canales y categorías → Canales, activa los logotipos HTTP o HTTPS y elige qué origen se consulta primero. Actualiza la lista y XMLTV para importar los enlaces. Las imágenes se descargan al mostrar cada fila, sin reenviar las cabeceras del proveedor. El servidor de imágenes verá tu IP. Puedes añadir el proveedor al principio o al final del nombre. Ordenación admite frecuencia de uso con el historial habilitado. Al borrar recientes se borran los contadores.

Con OK abre Directo. El foco cambia la guía sin sintonizar. Arriba se muestran el programa actual, horas, progreso y descripción ampliable. Abajo, en un bloque compacto, se muestran las emisiones siguientes. OK en otro canal inicia el cambio. Atrás cancela.

En Media3, Escala de vídeo → Detectar bandas negras analiza en memoria hasta seis muestras de 96 × 54 al abrir la imagen. Solo actúa con bordes horizontales simétricos estables. El zoom puede cortar los laterales y se limita a 1,35× antes de aplicar la escala manual. No almacena capturas. Con Ajustar frecuencia de pantalla puedes solicitar 720p, 1080p o 2160p cuando haya una frecuencia compatible. Mantener conserva la resolución actual. El sistema decide si aplica el modo. Volver al catálogo retira la preferencia.

## 0.1.28 · Fuentes, actualización y logotipos

### Importar desde una imagen QR

En Fuentes → Añadir → M3U · Imagen QR selecciona una imagen del dispositivo. El código debe contener una URL HTTP o HTTPS de una lista autorizada. Revisa el enlace con Mostrar URL, escribe el nombre y confirma con Guardar. Si cancelas, Mundi no solicita la lista. La lectura se hace en el dispositivo y no usa la cámara. Límite de imagen de 6 MiB y 8192 píxeles por lado, con reducción a 1280 píxeles para decodificar.

### Actualizaciones independientes

Los intervalos de canales y M3U, VOD Xtream y XMLTV están respectivamente en Canales y categorías → Ajustes de proveedor, Películas y series y Guía EPG. Cada uno admite el intervalo general anterior, desactivación independiente y períodos de 1, 3, 6, 12, 18, 24, 48, 72 o 168 horas. La guía también se configura en Guía y el catálogo en Mediateca. Una M3U mixta se descarga una sola vez conforme al intervalo de canales.

La primera actualización automática se ejecuta al activar un intervalo sin marca previa. Mundi comprueba los plazos mientras la actividad existe y al volver a abrir la app. Cada plazo se cuenta desde el final del intento automático, incluso ante un fallo. La actualización manual sigue disponible. El sistema puede detener la app. No hay un servicio permanente de descargas.

### Logotipos locales

En Ajustes → Canales y categorías → Canales → Elegir carpeta de logotipos selecciona una carpeta dedicada. La selección activa Solo carpeta. Para completar imágenes ausentes con fuentes HTTPS elige Carpeta → IPTV → XMLTV. Para desactivar la carga elige el guion.

Se utiliza primero el identificador de guía del canal y después el nombre, sin distinguir mayúsculas. Por ejemplo, para un canal con identificador demo.hd y nombre Demo, coloca demo.hd.png o Demo.webp directamente en esa carpeta. Admite PNG, JPEG y WebP de hasta 512 KiB y 4096 píxeles por lado. Se indexan hasta 10 000 nombres distintos y se leen imágenes bajo demanda. Selecciona de nuevo la carpeta si cambias sus archivos o restauras en otro dispositivo.

## 0.1.29 · Cámara y filtros de canales

En Fuentes → Añadir → M3U · Escanear QR, permite el acceso a la cámara y centra un QR con una URL HTTP o HTTPS de una lista autorizada. Revisa la dirección en el formulario y pulsa Guardar. Puedes cancelar antes de importar. El escáner funciona localmente y no guarda la imagen. Si el dispositivo no declara una cámara, usa Imagen QR o URL.

En Ajustes → Canales y categorías → Ajustes de proveedor hay cuatro opciones nuevas, desactivadas inicialmente. Cambian la vista sin borrar los canales.

- **Combinar categorías del mismo nombre** agrupa títulos idénticos tras quitar espacios exteriores. Distingue mayúsculas. Mantiene el proveedor de cada canal y deja separados los grupos sin nombre y los proveedores configurados como lista simple. Desactiva la lista simple global para ver las categorías.
- **Ocultar SD si hay mejor calidad** busca en la misma categoría del mismo proveedor. Para «Demo SD» busca «Demo HD», «Demo FHD», «Demo UHD», «Demo 4K», «Demo 720p», «Demo 1080p» o «Demo 2160p». No comprueba el bitrate real ni la disponibilidad de la emisión. Es excluyente con ocultar todas las SD.
- **Ocultar canales con desfase horario** reconoce marcas en los títulos como +1, +2H, (+1), +1 HD, UTC+2 o GMT-5. No modifica la zona horaria de la guía.
- **Ocultar eventos sin guía actual o futura** usa palabras indicativas de evento en el nombre o la categoría y exige algún programa con título y hora de fin futura. Con XMLTV ausente o desactualizado puede ocultar eventos válidos. Desactívalo para recuperarlos.

Los tres filtros de programación y calidad se aplican al directo. La combinación de categorías también funciona en la biblioteca.

## 0.1.30 · Guía y archivo

Abre **Guía** y pulsa **☰** en la fila superior para buscar por título o descripción y abrir Ver después, Seguimiento, Archivo reciente, Próximos a caducar o Recordatorios. Cada consulta muestra hasta 150 resultados del perfil y de los canales disponibles. La comparación de mayúsculas de SQLite es limitada para caracteres con acento. Mantén pulsado el nombre del canal para ver la programación como lista.

- Selecciona un programa para consultar la hora inicial y final, duración, descripción, progreso actual, año y clasificación si están disponibles. Actualiza XMLTV para que se lean los nuevos datos.
- **Desde el inicio** requiere una plantilla HTTP o HTTPS de Catch-up, archivo habilitado y una emisión ya comenzada dentro de los días configurados. Para el programa en curso se solicita el tramo transcurrido al abrir la ficha. La disponibilidad que muestra Mundi es una estimación y depende del proveedor. **Directo** vuelve al canal en vivo.
- **Reanudar** usa la posición guardada al cerrar una reproducción de archivo si la opción de reanudación está activa. El lector de archivo es Media3. La fuente debe admitir desplazamiento. Si Android conserva la actividad, al volver desde el fondo se intenta abrir el mismo enlace desde su posición. Si el enlace caduca, vuelve a abrir la ficha.
- **Ver después** guarda esa emisión. **Seguimiento** reúne programas actuales y futuros con el mismo título exacto. Pulsa el signo menos para quitar la selección. Los resultados requieren que las emisiones sigan en la guía. **Archivo reciente** usa el historial habilitado. **Próximos a caducar** muestra emisiones terminadas cuya ventana estimada finaliza en las próximas 24 horas.
- En una emisión futura pulsa **＋ Recordatorios**. En Android 13 o posterior acepta las notificaciones. Pulsa **− Recordatorios** para cancelarlo. El aviso se pide para el inicio por hora local y puede retrasarse por ahorro energético. Se muestra solo si el perfil sigue activo. El título se oculta con PIN. Tras reiniciar el equipo, abre Mundi para reprogramar los avisos futuros. Si cambias la corrección horaria o la guía cambia de hora, vuelve a crear el aviso. La notificación abre Mundi sin cambiar automáticamente de canal.

En **Ajustes → Guía** configura de 0 a 100 programas anteriores por canal, de 1 a 8 siguientes en Directo (4 inicialmente), opacidad de la cuadrícula y franjas opcionales de 30 minutos para canales sin guía en el intervalo visible. Estas franjas indican únicamente la hora. Permiten pedir archivo si hay plantilla. La vista previa opcional de TV aprovecha el vídeo Media3 en pantalla completa al abrir la cuadrícula en pantallas de al menos 700 dp de ancho. No abre otra conexión.

Los marcadores, posiciones, avisos y títulos seguidos se incluyen en la copia de todos los perfiles. Revisa los permisos de notificación en el dispositivo de destino.

## Fuentes EPG y protección de canales en 0.1.31

En **Ajustes → Guía → Fuentes EPG**, elige el proveedor. También puedes abrir **Propiedades del proveedor → Fuentes EPG**. Marca una o varias guías ES o FR de Free EPG, EPGShare01, Open EPG, dobleM y XMLTV FR. Pulsa **Guardar** para actualizar. Se guardan por proveedor y perfil. Las ocho son opcionales y se descargan sin las cabeceras privadas del proveedor. Los canales se asocian primero por tvg-id exacto, después por identificador normalizado (`La1.es` y `La.1.es`) y después por nombre, incluidos prefijos `ES|`/`FR|`, calidad y alias como `TVE 1` o `M+`. Un canal con país detectado no se enlaza a la guía del otro país. Si fijas el tvg-id a mano, esa asociación no se sustituye. Cuando hay varias guías, la siguiente solo completa canales cuyo identificador XMLTV aún no tiene programas.

**EPG de la fuente** aparece en la misma lista que las guías públicas. La aplicación cambia el segmento de ruta /m3u/ por /xml/ o la extensión .m3u o .m3u8 por .xml. Conserva el dominio y los parámetros. En Xtream de directo usa xmltv.php con la cuenta del proveedor. Desmarca la casilla para dejar de consultarla. Al añadir una lista puedes desactivarla en Ajustes avanzados antes de guardarla. En listas existentes se aplica al guardar o al actualizar la guía. Se mantienen los cinco enlaces manuales, que se recargan antes de la lista ordenable.

**Protección de la caché**. Las actualizaciones automáticas y manuales preparan la lista antes de reemplazar los datos. Si la descarga falla, llega vacía, es parcial HTTP 206 o termina con una ficha sin enlace, Mundi conserva la lista anterior. También rechaza una caída de al menos el 25 % de canales de directo en la misma URL. Este umbral puede rechazar reducciones reales y no detecta todos los cortes. La caché conserva los datos de canales, no el vídeo. La reproducción sigue necesitando conexión.

## Iconos de inicio en 0.1.32

La barra izquierda y la cuadrícula compacta muestran el nombre bajo el icono al mover el foco con el mando. Historial se muestra por defecto, salvo que se haya desactivado en Módulos habilitados. Gestiona las listas desde **Ajustes → Fuentes**.

Se admiten logotipos HTTP y HTTPS sin credenciales en la autoridad de la URL. Utiliza HTTPS cuando esté disponible. HTTP expone la ruta de la imagen a la red y permite alterar la respuesta.

## Logotipos y guía compartida en 0.1.34

En **Ajustes → Canales**, **Logotipos** empieza en **Solo lista IPTV**. **Buscar logos que faltan en internet** consulta una colección pública cuando el canal no trae imagen. Un canal sin guía puede tomar el identificador de otro canal de la misma lista con el mismo nombre.

## Marco de logotipos en 0.1.35

Cada logotipo se muestra sobre un rectángulo de tono medio `#6E7B8F`, esquinas de 7 dp, borde fino y margen interior, para que se lean tanto los logos oscuros como los claros. Si el canal no tiene imagen, no aparece un recuadro vacío. La búsqueda en internet reconoce prefijos como `ES|`, `ES-AV|` o `[UK]`, etiquetas `ENF|` o `DOC|`, calidad o país pegados al nombre y alias como Discovery o Junior.

## Fuentes EPG ordenables en 0.1.39

En **Fuentes EPG** cada proveedor muestra una sola lista: **EPG de la fuente** y las guías públicas. Marca o desmarca cada fila y usa **▲** y **▼** para cambiar la prioridad. El número de la izquierda es el orden de recarga. Por ejemplo, si dejas primero **ES · dobleM**, después **ES · EPGShare01**, luego **FR · XMLTV FR** y al final **EPG de la fuente**, los canales de España toman la primera guía y solo los que sigan sin programas pasan a la siguiente. Los canales de Francia usan **FR · XMLTV FR**. Si desmarcas **EPG de la fuente**, esa guía no se descarga. **Guardar** aplica el orden y vuelve a cargar la guía.

## Fuentes EPG y programas sin duplicar en 0.1.38

El selector incluye **ES · dobleM** y **FR · XMLTV FR**. Las seis fuentes anteriores conservan su posición. Si dos guías publican el mismo identificador de canal, Mundi guarda la programación de la primera que aporta programas y usa las siguientes solo para canales que aún no tenían guía.

## Enlace automático de EPG en 0.1.37

Al actualizar las fuentes EPG, Mundi lee los nombres publicados en cada XMLTV y puede asociar canales cuyo tvg-id esté vacío o use otro formato. Las guías de España y Francia no se cruzan. La asociación manual del canal sigue teniendo prioridad.

## Media3, NextLib y MPV en 0.1.43

Los lectores Media3, Fast, Classic, automático, Live+ y **NextLib · FFmpeg** usan la misma fábrica NextLib. El hardware va primero; FFmpeg entra si el televisor no abre el formato o si pides vídeo por software. El APK ya no incluye `libffmpegJNI.so`. Al cambiar de canal con **MPV · libmpv** en reproducción, Mundi espera a cerrar la sesión nativa anterior antes de abrir la siguiente.

## Lectores NextLib y MPV en 0.1.42

En **Ajustes → Reproductor → Lector interno** aparecen al final **NextLib · FFmpeg** y, en la edición completa, **MPV · libmpv**. Los lectores anteriores conservan su posición. NextLib usa Media3 con MediaCodec primero y FFmpeg de respaldo, el mismo arranque de directo `.ts` y el DSP por reproductor. Sirve para probar canales `.ts` que fallen con los códecs del televisor. MPV abre una `SurfaceView` propia, espera a esa superficie, admite pausa, pistas, formato y reintentos de directo. En Lite, MPV no se ofrece; un valor guardado vuelve a Media3. El APK universal y Lite de 0.1.42 solo incluyen `armeabi-v7a` y `arm64-v8a`.

## Guía y logotipos en 0.1.40

`ES| 24H TVE FHD` se asocia a **24 Horas**. `La 1`, `TVE 1`, `La 2`, `TVE 2` y `Clan TVE` conservan su canal. `France 24` sigue en la guía francesa. Si el tvg-id de la lista apunta a otro canal y el título coincide con uno del mismo feed, Mundi usa el título. Un tvg-id fijado a mano no cambia.

En **Solo lista IPTV**, si el canal no trae logotipo o la imagen falla, se prueba el icono XMLTV. En **XMLTV → IPTV** se mantiene XMLTV primero y la lista como respaldo. **Solo carpeta** y el guion no cambian. Tras actualizar la guía, las filas vuelven a pedir el logotipo.

## Marco de logotipos en 0.1.36

Cada logotipo se muestra sobre un rectángulo claro `#AEB8C4` de 56×30 dp, esquinas de 6 dp, borde `#CBD4DF` y un margen interior de 2 dp. La imagen se ajusta al marco conservando su proporción, de modo que los logos anchos no se aplastan. Si el canal no tiene imagen, no aparece un recuadro vacío.

## Diagnóstico en 0.1.63
Ajustes → Sistema → Diagnóstico muestra el último fallo Java registrado localmente, sin el mensaje de la excepción, y en Android 11 o posterior consulta también el tipo de cierre registrado por Android. El archivo privado se reemplaza con el siguiente fallo y no se envía automáticamente.

## Directo en 0.1.69

- Pulsa OK, luego izquierda para ver categorías y otra vez izquierda para acceder a la barra lateral. Derecha o Atrás devuelve el foco a las categorías. Las direcciones se invierten en árabe. Los módulos visibles se toman de la barra de inicio.
- El nombre del canal va acompañado de la resolución que comunica el lector. Si aún no se conoce, se espera a tener datos. La cifra corresponde al vídeo y puede diferir de la resolución de pantalla.
- El aviso semitransparente dura tres segundos. Los reintentos pendientes esperan mientras navegas por la lista o por los controles. Cierra el menú para que continúen. Puedes elegir otro canal en cualquier momento.
- NextLib vuelve a probar la configuración de inicio tras un corte de señal. El cupo de reintentos se recupera tras un minuto estable. El valor cero sigue desactivando los reintentos automáticos. Si el búfer aumenta, se permite hasta el doble del límite de carga. El tiempo de arranque inicial se sigue ajustando por separado.
- Si el decodificador de audio deja de entregar muestras durante doce segundos con la reproducción activa, NextLib intenta recuperar la señal. Un silencio con muestras válidas no activa esta detección.
- Para reintentos inmediatos en NextLib, deja **Red y conexión → Espera para reintentar** en Automático. Si un TS ya iniciado entra en carga con 150 ms o menos en reserva y lleva al menos un segundo sin recibir datos, se inicia la reconexión sin esperar el límite de carga. Si la primera señal es ambigua, se comprueba de nuevo tras 650 ms sin datos. El tiempo de respuesta del servidor y la preparación del vídeo siguen afectando a la pausa visible.
