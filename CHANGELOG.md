# Cambios

Versiones de Pphrism. Los cambios del proyecto original (Gallery for PhotoPrism, hasta la versión 1.47.1) están en el historial de git.


## 0.5.1

- Recuerdos: la búsqueda diaria no se ejecutaba con una VPN activa. Lo mismo en el widget de marco de fotos.

- Recuerdos: con la sesión caducada se daba el día por buscado sin encontrar nada. Ahora se renueva la sesión y, si falla, se reintenta.

- Ajustes de Recuerdos: "Buscar ahora", con la fecha y el resultado de la última búsqueda, y número de personas ocultas.

- La selección de personas indica cuántas están seleccionadas.


## 0.5.0

- Recuerdos: la app pide permiso para mostrar notificaciones. Sin él, Android las descartaba sin avisar.

- Recuerdos despierta la app 4 veces al día en lugar de 12.

- Calendario: ya no se piden los meses por los que solo se pasa al desplazarse, y hay como mucho 3 consultas a la vez.

- Aviso al conectar por HTTP con una dirección que no está en una red privada.

- El APK se publica en la release `ultima`. Dependencias actualizadas.


## 0.4.1

- Corrige el solapamiento de la barra superior con las fechas, que la 0.3.1 no llegó a arreglar: el componente de búsqueda de Material volvía transparente la barra al mostrarse la galería. Ahora la barra se mantiene opaca y la lista empieza justo debajo.


## 0.4.0

- Colores de Material You: las pantallas toman los colores del fondo de pantalla, en modo claro y oscuro. El visor de fotos y vídeos y la presentación mantienen su tema negro.

- La notificación de Recuerdos usa también el color de acento del sistema.


## 0.3.1

- La barra superior de la galería vuelve a ser opaca: al desplazarse, las fechas ya no se ven por debajo del título ni de la barra de estado.

- Se quitan las referencias visibles al proyecto original. La línea de versión de Preferencias pasa a indicar la licencia (GNU GPL v3) y que la app se basa en Gallery for PhotoPrism; ese aviso se mantiene porque lo exige la licencia.

- Se eliminan los enlaces a las guías de la wiki del proyecto original (conexión, certificados de cliente y guías de uso). La guía de búsqueda abre ahora la documentación de filtros de PhotoPrism.

- La app se identifica ante el servidor como Pphrism.

- El APK baja de 47 MB a 24 MB: solo incluye la versión de 64 bits para ARM, la de los móviles en los que se usa. El indicador de páginas del visor vuelve a la versión 4.3, que no depende de Jetpack Compose.

- La página de licencias de código abierto se genera en cada compilación de release; estaba desfasada y aún citaba librerías que la app ya no usa.


## 0.3.0

- Requiere Android 14 o posterior y está preparada para Android 17.

- En Android 17 pide el permiso de dispositivos cercanos (red local) al conectar con una biblioteca de la red local y al abrir la galería. Sin él, Android bloquea la conexión.

- Librerías actualizadas a sus últimas versiones, entre ellas Jackson 2.23, Room 2.8, WorkManager 2.12, Koin 4.2, Material 1.14 y media3 1.11. Se cierran los 18 avisos de seguridad publicados para Jackson 2.13. MapLibre se mantiene en la rama 13.5 porque las versiones posteriores pierden letras en las etiquetas del mapa.

- El visor web solo inicia sesión en las páginas de la biblioteca, y los enlaces a otros sitios se abren en el navegador.

- Ya no se confía en certificados de autoridades instaladas por el usuario y, en la versión release, no se registran las peticiones HTTP.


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
