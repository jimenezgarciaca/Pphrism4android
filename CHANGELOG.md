# Cambios

Versiones de Pphrism. Los cambios del proyecto original (Gallery for PhotoPrism, hasta la versión 1.47.1) están en el historial de git.


## 0.2.2

- El calendario cuenta las fotos de cada mes con una sola consulta: si quedan más de 50 por ver, la sexta foto muestra "+50" en lugar del número exacto.


## 0.2.1

- Calendario al estilo de Google Fotos: cada mes con sus primeras fotos en una cuadrícula de tres columnas; si hay más de seis, la sexta indica cuántas fotos más tiene el mes y abre el mes completo. Pulsar una foto la abre en el visor.


## 0.2.0

- Navegación al estilo de Google Fotos: barra superior con el botón de menú, el nombre de la app en el centro y el botón de cuenta; menú lateral con Fotos, Archivo, las colecciones e Importar; búsqueda con un botón flotante. Desaparece la barra inferior.

- Los ajustes y la desconexión pasan a la hoja que abre el botón de cuenta, que muestra también el usuario y la dirección de la biblioteca.

- La disposición con barra lateral de las pantallas anchas se sustituye por el mismo menú lateral.


## 0.1.2

- Las credenciales y la sesión guardadas en el teléfono se cifran con una clave del almacén de claves de Android (Android 6 o superior). Los datos guardados por versiones anteriores se cifran al primer arranque.

- Al desconectarse de la biblioteca se cierra también la sesión en el servidor. Si el servidor no responde en 5 segundos, la desconexión local sigue adelante.

- El registro de peticiones HTTP ya no muestra las cabeceras de sesión, tokens y cookies, ni el contenido de las peticiones de inicio de sesión.


## 0.1.1

- Corregido el cierre al arrancar: la pantalla de arranque usaba el icono adaptativo como imagen de mapa de bits, lo que Android no admite desde la versión 8. Vuelve a tener su propio logo en PNG.


## 0.1.0

Primera versión del fork.

- Identificador, nombre e icono propios.

- Eliminados la tienda de extensiones, las claves de licencia, la pantalla de bienvenida y las variantes de Google Play y clon.

- Navegación inferior con Fotos, Colecciones y Buscar, en lugar del menú lateral.

- Colecciones con personas, álbumes, favoritos, vídeos, archivo, mapa, calendario, etiquetas, carpetas y ajustes.

- Página de búsqueda con personas, lugares y categorías.

- Restaurar elementos archivados.

- Cuadrícula con gesto de pellizco y cabeceras de fecha con lugar, también en las vistas filtradas.

- Visor con panel de información, acciones de información y archivar en la barra inferior y detección de zoom más tolerante.

- Borrar e importar ocultos en bibliotecas de solo lectura.

- Informe de errores tras un cierre inesperado.

- Ajustes simplificados.

- Corregido el cierre al abrir la búsqueda desde la pestaña Buscar y elegir una persona.

- APK release firmado con la clave propia de Pphrism.
