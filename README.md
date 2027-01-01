# Mundi IPTV Player

Reproductor IPTV para Android TV y teléfono.

## Manual

1. Abre **Ajustes → Fuentes** y añade una lista M3U o un acceso Xtream.
2. En **Directo** elige una categoría y un canal. Atrás vuelve a la lista.
3. El lector, el audio y la guía se cambian en **Ajustes**.
4. **Mi Freebox** abre los vídeos del disco de la Freebox con su propio túnel.

### VPN

En **Ajustes → Red y conexión → VPN** puedes dejar la aplicación sin VPN, usar **IKEv2 integrada** o seguir con **OpenVPN for Android**.

Para IKEv2 escribe el usuario de red (`usuario@namecheap`) y la contraseña de red de FastVPN. Añade uno o varios servidores en el orden que quieras, por ejemplo `mad-a05.vpn.wlvpn.com`. Mundi se queda en el primero y en la misma IP. Si ese servidor falla varias veces, pasa al siguiente de la lista y lo indica. Mientras la VPN no está conectada no se reproduce ningún canal.

Al entrar en Mi Freebox se usa el túnel de la Freebox. Al salir se vuelve al mismo servidor IKEv2 antes de reproducir.
