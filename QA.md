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
