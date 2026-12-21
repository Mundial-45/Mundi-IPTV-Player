# Validación en un TCL Android TV 8

Este protocolo describe ensayos pendientes en hardware. Los resultados del emulador no cubren la decodificación del televisor.

## Preparación

Instalar el APK universal desde la versión elegida y contrastar su SHA-256. Registrar la versión del APK y la plataforma sin incluir IP, MAC, identificador del equipo, listas, usuario, contraseña ni URL. Usar material generado o contenido propio con permisos suficientes. Efectuar las pruebas en un perfil temporal vacío.

```powershell
adb shell getprop ro.build.version.sdk
adb shell getprop ro.product.cpu.abilist
adb shell cat /proc/meminfo | Select-String 'MemTotal|MemAvailable'
adb shell am start -W -n com.mundi.iptvplayer/.Main
adb shell dumpsys meminfo com.mundi.iptvplayer
```

## Matriz de pruebas

| Área | Ensayo | Señal que verificar |
|---|---|---|
| Inicio | Medir cinco aperturas desde reposo y tras reiniciar | Registrar TotalTime, primer foco visible y memoria PSS |
| Importación | Servir una M3U propia con 100, 1.000 y 10.000 elementos y recargarla | Duración, RAM, duplicados, favoritos y estado tras cancelar la conexión |
| Mando | Probar OK prolongado, flechas, Atrás, CH+, CH−, anterior y Menú | Ningún foco perdido. Revisar los límites de página |
| Guía | Probar una XMLTV y la misma comprimida, con fechas UTC y offset local | Inicio y fin correctos, cambio de día y progreso |
| Emisión | Probar muestras HLS, DASH, RTSP y TS compatibles con el equipo | Anotar tiempo de primer fotograma, resolución y pistas disponibles |
| Recuperación | Interrumpir una fuente de prueba y restablecerla durante los reintentos | Registrar si vuelve la imagen y si se libera el reproductor al salir |
| Audio | Comparar fragmentos propios en estéreo y 5.1 con diálogo central | Evaluar inteligibilidad, clipping, carga, sincronía labial y efecto del passthrough |
| Continuidad | Cambiar de aplicación, volver y abrir otro VOD | Confirmar que no hay dos audios, comprobar posición y liberación |
| Perfiles | Crear dos perfiles. Exportar y restaurar sobre un tercero vacío | Aislamiento, contraseña incorrecta, integridad de favoritos y EPG |
| Sesión larga | Medir PSS al inicio, a los 15 minutos y tras dos horas de zapping | Registrar tendencia de memoria, bloqueos y cierre por el sistema |

Para probar un error de red, detén únicamente el servidor de pruebas que controles. Evita publicar volcados completos de logcat. Los errores de bibliotecas multimedia pueden incluir direcciones de emisión y credenciales.

## Casos añadidos para 0.1.6

1. Cambiar columnas, orden, tamaño de página y fuente con una lista grande. Probar foco y pulsación prolongada en primera y última fila.
2. Asignar un número a un canal, renombrar su categoría y vincularlo a una EPG. Actualizar con la misma URL de emisión y verificar persistencia.
3. Probar CH+/− en ambos sentidos, extremos sin bucle y con bucle. Comprobar qué teclas de color transmite el mando TCL.
4. Seleccionar una resolución preferida y probar pistas con más de un idioma. Validar Solo audio y la recuperación de la imagen al desactivarlo.
5. Con fuentes de prueba, configurar un PIN y bloquear canal y categoría. Comprobar que no aparecen por búsqueda, historial, favoritos ni acceso numérico. Salir y volver a entrar. Probar el bloqueo de un minuto tras cinco intentos fallidos.
6. Comprobar la restauración de una copia de 0.1.5 en otro dispositivo. Nunca desinstalar una versión con datos importantes sin comprobar la copia.

## Guía y reproducción en 0.1.7

1. Cargar una fuente con dos canales y programas de diferentes duraciones, incluyendo un programa iniciado antes de la hora visible. Contrastar anchuras, huecos, favoritos y cruce de medianoche en ventanas de una y cuatro horas.
2. Cambiar el reloj entre las cuatro esquinas, alternar segundos y seleccionar formato de 12 horas. Revisar legibilidad en 720p y 1080p.
3. Probar subtítulos de texto, imagen y vídeo con texto incrustado. Verificar qué ajustes respeta cada tipo.
4. Activar la espera de zapping, pulsar CH varias veces y comprobar que solo se solicita la última emisión. Confirmar que Atrás respeta la selección, también sin soporte de PiP.
5. Silenciar la vista previa y comprobar que al volver a pantalla completa se respeta el volumen interno. Ajustar el búfer de películas y comprobar el comportamiento de la siguiente apertura.

## Importación por URL en 0.1.8

Usar un servidor de pruebas local y rutas ficticias. Verificar en francés y español que el campo URL se oculta inicialmente y el conmutador mantiene el texto intacto. Consultar una ruta sin extensión que devuelva una lista de prueba y comprobar los contadores. Repetir desde Continuar y comprobar que la vista cambia al catálogo correspondiente. Probar respuestas HTML, una lista vacía, errores HTTP y GZIP. Revisar que el formulario conserva los datos y que los mensajes no incluyen el enlace. Una recarga fallida debe conservar el catálogo anterior.

## Redirecciones en 0.1.9

Usar un servidor propio de prueba que devuelva 302 con Location relativo hacia otra carpeta y, en el destino, una lista con rutas relativas. Confirmar que se guarda la dirección del canal resuelta desde esa carpeta. Verificar que la recarga solicita de nuevo la dirección original. Probar también subida de HTTP a HTTPS con certificado válido, destino ausente, bucle, cambio de servidor y rechazo de HTTPS a HTTP. No registrar enlaces de proveedores.
