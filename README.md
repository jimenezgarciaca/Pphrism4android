# Pphrism

Visor Android para bibliotecas [PhotoPrism](https://www.photoprism.app/), con una experiencia de uso similar a la de las galerías habituales en el móvil: línea temporal, colecciones y búsqueda.

Proyecto personal. No es un cliente oficial de PhotoPrism.


## Origen y licencia

Pphrism es un fork independiente de [Gallery for PhotoPrism](https://github.com/Radiokot/photoprism-android-client), de Oleg Koretsky. El historial de commits del proyecto original se conserva en este repositorio.

Se distribuye bajo la misma licencia, GNU GPL v3 (ver `LICENSE`).


## Diferencias con el original

- Identificador propio (`io.github.jimenezgarciaca.pphrism`), nombre e icono.

- Sin tienda de extensiones ni claves de licencia: Recuerdos y el widget de marco de fotos están siempre disponibles.

- Navegación al estilo de Google Fotos: menú lateral con Fotos, Archivo y las colecciones, búsqueda en un botón flotante y ajustes en la hoja de cuenta.

- Colecciones: personas, álbumes, favoritos, vídeos, archivo (con restaurar), mapa, calendario, etiquetas y carpetas.

- Página de búsqueda con personas, lugares y categorías.

- Cambio del tamaño de la cuadrícula con el gesto de pellizco.

- Cabeceras de día con el lugar más frecuente.

- Visor con panel de información (deslizar hacia arriba) y acciones en la barra inferior.

- Ocultación de borrar e importar cuando la biblioteca está en modo solo lectura.

- Informe de errores para compartir tras un cierre inesperado.

- Ajustes reducidos a lo imprescindible.

- Credenciales y sesión cifradas en el teléfono y cierre de la sesión en el servidor al desconectarse.

- Requiere Android 14 o posterior; destino Android 17, con el permiso de red local que exige.


## Compilación

Cada push a `main` compila un APK release en GitHub Actions (workflow "Build APK"). El APK se descarga desde los artefactos de la ejecución.

La firma usa la clave release de los secretos del repositorio `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD` y `RELEASE_KEY_ALIAS`. Si faltan, la compilación se detiene: nunca se firma con otra clave. La clave se borra del runner al terminar, también si falla la compilación.

Subir una etiqueta como `v0.2.0`, o publicar en GitHub una release con esa etiqueta, compila el APK firmado con la clave release, crea la release si no existe (con las notas de `CHANGELOG.md` desde la última release publicada) y le adjunta el APK (workflow "Publish release"). La etiqueta debe coincidir con `versionName` de `app/build.gradle`.

El push a la rama `analysis` lanza el análisis de código (Android Lint y avisos de Kotlin) y publica los resultados en la rama `analysis-results`.

La API de PhotoPrism no tiene política de compatibilidad entre versiones; conviene probar la app antes de actualizar el servidor.
