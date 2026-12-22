# Propiedades del proveedor

[Menú de fuente](screenshots/v0.1.16/720x1280-0/sourceactions.jpg) · [Propiedades](screenshots/v0.1.16/720x1280-0/sourceproperties.jpg) · [Elegir lector](screenshots/v0.1.16/720x1280-0/sourcereader.jpg)

En **Fuentes**, elige una lista y abre **Propiedades del proveedor → Lector interno**. En francés, el recorrido es **Sources → [nom de la liste] → Propriétés du fournisseur → Lecteur interne**. Elige Media3, Android o VLC. **Auto** usa el lector del perfil. Abre otra vez el canal para aplicar el cambio.

La elección puntual tiene prioridad. Después se consulta la excepción guardada por canal, el lector del proveedor y finalmente el del perfil. Si un canal tiene su propio lector, mantén pulsado el canal y elige **Lector interno → Auto** para borrar esa excepción. Los programas de archivo continúan con Media3.

## Gestión

- **Editar** modifica el nombre o la dirección. La dirección se oculta de inicio. En una lista local se puede editar el nombre. Para cambiar el archivo se necesita una nueva importación mediante el selector de Android.
- Si solo cambias el nombre se conservan los canales. Si cambias la URL de una lista, la importación debe terminar correctamente para guardar el cambio. La identidad de los canales se basa en la URL de cada emisión. Los enlaces idénticos conservan las preferencias y los favoritos. Los que desaparecen se eliminan. Guarda una copia antes de cambiar de lista.
- **Desactivar** conserva la fuente sin mostrar su contenido. **Eliminar** pide confirmación y borra la fuente, su guía y sus canales.
- **Directo** controla la visibilidad de los canales en vivo sin desactivar las películas. **Lista sin categorías** reúne los grupos de esa fuente. El orden alfabético afecta a los canales del proveedor. La lista plana del perfil, si está activada, continúa siendo global.

## Red y programación

- User-Agent y Referer siguen siendo opcionales. Se aplican a la recarga de la lista y al volver a abrir un canal. Las cabeceras personalizadas adicionales se aplican a la importación de la lista, una por línea con formato `X-Name: valor`. Se descartan al redirigir a otro servidor. Para cambiar de origen, vacía antes los campos de red personalizados. No envíes credenciales ni enlaces en capturas.
- Cada proveedor admite cinco direcciones XMLTV o XMLTV comprimido con GZIP. La primera admite también un documento local. Para quitar una dirección borra el valor y guarda. Al modificar una dirección se recargan todas las guías de esa fuente en una transacción. Si una falla se conserva la guía anterior. Los programas que comparten canal y horas de inicio y fin se deduplican.
- El desfase del proveedor se aplica a los horarios almacenados y se suma a la corrección del perfil. Cambiarlo ajusta la guía ya importada. Para catch-up se conserva la hora original del programa. La ventana se configura por proveedor y la plantilla procede de `catchup-source` en la lista autorizada. También puede desactivarse. No hay grabación.
- El límite de una reproducción activa es informativo. No representa una consulta de las conexiones contratadas. Quedan pendientes el estado de vencimiento, límites configurables para multipantalla, más tipos de catch-up y descubrimiento de guías automáticas del proveedor. Las fuentes XMLTV son las que configura el usuario.

Los ajustes nuevos se guardan en la base de datos de cada perfil. Los campos sensibles se cifran con Android Keystore y se incluyen en la copia cifrada de configuración. La versión 3 del formato ampliado admite restaurar las copias anteriores.
