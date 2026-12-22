# Firma de Mundi IPTV Player

A partir de [0.1.17](https://github.com/Mundial-45/Mundi-IPTV-Player/releases/tag/v0.1.17), el paquete com.mundi.iptvplayer debe conservar el certificado de distribución en todas las arquitecturas. Su huella pública SHA-256 es

`9cf342e551f8fb269b32c253e97d8eee9842b65e7e0bc23a159d0e811bc400b3`

Cada archivo APK tiene su propia suma de integridad. La huella del certificado se mantiene entre versiones. Verifica los APK con Android SDK Build Tools antes de distribuirlos.

```sh
apksigner verify --print-certs app-universal-release.apk
adb install -r app-universal-release.apk
```

## Custodia

Solo el almacén PKCS12 original y su contraseña permiten continuar la firma. El certificado público del APK no contiene la clave privada. Mantén una copia privada cifrada y guarda la contraseña por separado en un gestor de contraseñas. No añadas el almacén, las contraseñas, su representación Base64 ni sus copias al repositorio, a incidencias o a los artefactos de CI. No sustituyas la huella de referencia para solventar un fallo de compilación.

El permiso de administración de secretos de GitHub Actions no estaba disponible durante la primera publicación. Hasta aprovisionar los secretos, hace falta firmar desde el entorno privado que custodia la clave. Los cambios en main siguen compilándose y comprobándose sin publicar APK de depuración.

## Automatización

Desde un equipo de confianza con la clave original, Bash, JDK 17 y GitHub CLI autorizado para gestionar los secretos de este repositorio, el siguiente script comprueba la huella y carga los cuatro secretos requeridos sin mostrar sus valores.

```sh
bash ci/configure-signing.sh "$KEYSTORE" "$PASSWORD_FILE"
```

Se emplean KEYSTORE_BASE64, STORE_PASS, KEY_ALIAS y KEY_PASS. La contraseña del alias mundi es la del almacén. En la compilación local, KEYSTORE indica el archivo privado. El número de versión de distribución se toma de GITHUB_RUN_NUMBER y debe aumentar en cada publicación. Ejecuta assembleRelease y luego `bash ci/check-signature.sh "$GITHUB_RUN_NUMBER"` con ANDROID_HOME configurado.

El flujo alternativo publish-signed reconstruye los APK ya firmados desde una rama que solo contiene fragmentos de archivos de distribución. Comprueba el identificador de la revisión de transporte, las sumas, el certificado y la versión antes de publicar un borrador existente. Nunca necesita la clave. No modifica una versión ya publicada.
