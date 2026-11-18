# Pelucas Caninas — guía para el grupo

Proyecto académico con Spring Boot, Thymeleaf, Spring Data JPA, Spring Security y MySQL.
Esta guía permite ejecutar el proyecto en otra computadora desde cero.

## 1. Instalar los requisitos

- **JDK 25**. Verifica con `java -version` y `javac -version`: ambos deben indicar 25.
  Configura `JAVA_HOME` con la carpeta de tu JDK y agrega su carpeta `bin` al PATH.
- **MySQL Server 8.0.16 o superior**, iniciado en `localhost:3306`.
  MySQL Workbench es la herramienta gráfica; también necesitas el servidor instalado.
- **VS Code** con **Extension Pack for Java**. Spring Boot Extension Pack es opcional.
- **Git**, si vas a clonar el repositorio. También puedes descargarlo como ZIP.

No necesitas instalar Maven ni Node.js: el repositorio incluye Maven Wrapper.
La primera ejecución necesita conexión a Internet para descargar las dependencias.
Las fuentes, Bootstrap, Font Awesome y el mapa también usan servicios externos.

## 2. Descargar y abrir el proyecto

En GitHub, pulsa **Code → HTTPS**, copia la URL y ejecuta:

```powershell
git clone URL_DEL_REPOSITORIO
```

También puedes usar **Code → Download ZIP** y extraerlo. En VS Code selecciona
**Archivo → Abrir carpeta** y abre la carpeta que contiene `pom.xml`, `mvnw.cmd`,
`.mvn` y `src`. Espera a que Java termine de importar el proyecto Maven.

## 3. Crear la base de datos de tu computadora

Solo si todavía no tienes instalada la base de Pelucas Caninas:

1. Abre MySQL Workbench y conéctate a tu servidor local.
2. Usa **File → Open SQL Script** y selecciona `database/pelucas_caninas.sql`.
3. Ejecuta el archivo completo. Crea `pelucas_caninas`, sus diez tablas y los datos iniciales.
4. Actualiza la lista de esquemas. Para comprobar las tablas, ejecuta:

```sql
USE pelucas_caninas;
SHOW TABLES;
```

**Ejecuta el script de instalación una sola vez, en una base nueva.** Si ya tienes
las tablas, no lo vuelvas a importar: conserva tus registros existentes.
`spring.jpa.hibernate.ddl-auto=validate` comprueba el esquema; no lo crea ni modifica.
Cada compañero usa su propia instancia y sus propios datos locales.

**Si tu base ya existía antes de agregar las fotos de mascotas**, detén el proyecto,
ejecuta en Workbench `database/migrations/20261030_foto_mascota.sql` y vuelve a
iniciarlo. Solo añade la columna opcional `foto`; conserva los datos existentes.
El script puede ejecutarse otra vez sin volver a agregar la columna. Para pedidos
y respuestas a reclamos ejecuta además `database/migrations/20261030_pedidos_reclamos.sql`. Las bases
nuevas creadas con el SQL de instalación actualizado ya incluyen ese campo.

## 4. Configurar el usuario y la contraseña de MySQL

En la terminal PowerShell de VS Code, dentro del proyecto:

```powershell
Copy-Item .env.example .env
```

Hazlo solo si no existe ya tu `.env`, para no reemplazar tu configuración.
Después abre `.env` en VS Code y completa estos valores:

```dotenv
DB_URL=jdbc:mysql://localhost:3306/pelucas_caninas?allowPublicKeyRetrieval=true&connectionTimeZone=America/Lima
DB_USER=root
DB_PASSWORD=TU_CONTRASEÑA_LOCAL
```

Usa tu contraseña de MySQL, no la de otro integrante. Si tu usuario no tiene
contraseña, deja `DB_PASSWORD=` vacío. Si usas otro usuario o puerto, modifica
`DB_USER` o `DB_URL`. `.env` está excluido de Git: comparte únicamente `.env.example`.

## 5. Ejecutar con un clic en VS Code (recomendado)

El repositorio incluye `.vscode/launch.json`, que carga `${workspaceFolder}/.env`.

1. Abre **Ejecutar y depurar** con **Ctrl+Shift+D**.
2. Selecciona **Spring Boot-PelucasCaninasApplication<pelucas-caninas>**.
3. Pulsa el triángulo verde o **F5**. **Ctrl+F5** ejecuta sin depuración.
4. Espera a que la consola indique que Tomcat inició en el puerto **8080**.
5. Abre [el sitio](http://localhost:8080) o [el administrador](http://localhost:8080/admin).

Para detenerlo, pulsa el botón rojo de la depuración. Si cambias `.env`, detén y
vuelve a iniciar la aplicación. Si la configuración no aparece, comprueba que
abriste la carpeta de `pom.xml` y que las extensiones Java terminaron de cargar.

### Alternativa: ejecutar desde una terminal PowerShell

Maven desde la terminal **no carga `.env` automáticamente**. Configura las
variables en esa misma terminal antes de arrancar:

```powershell
$env:DB_USER = 'root'
$env:DB_URL = 'jdbc:mysql://localhost:3306/pelucas_caninas?allowPublicKeyRetrieval=true&connectionTimeZone=America/Lima'
$credencial = Read-Host 'Contraseña de MySQL' -AsSecureString
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $credencial).Password
.\mvnw.cmd spring-boot:run
```

Si MySQL no tiene contraseña, reemplaza las dos líneas de captura por
`$env:DB_PASSWORD = ''`. Detén el servidor con **Ctrl+C**.
En macOS/Linux, usa variables de entorno de tu terminal y `./mvnw spring-boot:run`;
si el wrapper no tiene permiso de ejecución, primero ejecuta `chmod +x mvnw`.

## 6. Comprobar que todo funciona

- `/`: inicio, galería de mascotas, mapa y preguntas frecuentes.
- `/productos`: catálogo, filtros, búsqueda y carrito.
- `/servicios`, `/nosotros`, `/contacto`: páginas públicas independientes.
- `/login`: inicio de sesión real con correo y contraseña de una cuenta activa.
- `/mi-cuenta`: espacio privado del cliente; un administrador se redirige al panel.
- `/admin`: panel exclusivo del rol ADMIN; prueba crear una categoría y después un producto asociado.
- `/admin/servicios`: gestión de planes y cuidados adicionales.
- `/admin/usuarios`, `/admin/clientes`, `/admin/mascotas`, `/admin/citas`: cuentas, familias, mascotas y agenda.
- `/admin/pedidos`, `/admin/detalles-pedido`, `/admin/reclamos`: pedidos, sus productos y solicitudes de clientes.

La web pública mantiene el contacto por WhatsApp. Los clientes autenticados también
pueden solicitar citas y pedidos desde **Mi cuenta**. El libro de reclamaciones
registra solicitudes en MySQL; el cliente puede consultar las
respuestas y el administrador gestionarlas en `/admin/reclamos`. Usa datos ficticios.

## Problemas frecuentes

| Mensaje o problema | Qué revisar |
| --- | --- |
| `Access denied for user` | Usuario y contraseña de tu MySQL en `.env`; reinicia la ejecución. |
| `Communications link failure` / conexión rechazada | MySQL Server debe estar iniciado y el puerto de `DB_URL` debe ser el correcto. |
| `Unknown database` / `Schema-validation: missing table` | Ejecuta el script completo solo si aún no instalaste la base y sus diez tablas. |
| `Port 8080 was already in use` | Detén la otra ejecución. Si cambias `server.port` en `application.properties`, abre la web con ese nuevo puerto. |
| Java no admite la versión 25 | Selecciona JDK 25 en **Java: Configure Java Runtime** y revisa `JAVA_HOME`. |
| Maven no descarga dependencias | Revisa tu conexión a Internet y vuelve a ejecutar el wrapper. |
| Faltan imágenes o estilos externos | Comprueba la conexión y recarga el navegador. Las imágenes locales vienen en el repositorio. |
| El login rechaza la cuenta | Verifica correo, contraseña, rol y estado activo. Si no hay un ADMIN activo, usa el alta inicial descrita abajo. |
| La web muestra 403 al guardar | Vuelve a cargar el formulario; el token CSRF puede haber vencido al cerrar sesión o reiniciar. |

Para recibir cambios del grupo, detén el proyecto y usa `git pull`. Si Git indica
cambios locales en conflicto, consérvalos y resuélvelos con tu grupo antes de continuar.

## Funcionalidades de este avance

- CRUD de categorías: `/admin/categorias`.
- CRUD de productos: `/admin/productos`, con selector de categoría.
- CRUD de servicios: `/admin/servicios`, para planes y servicios adicionales,
  con precio y duración opcionales, descripción, imagen, destacado y estado.
- Validaciones en servidor y formularios, mensajes de éxito/error y confirmación
  antes de eliminar. Las eliminaciones se realizan por POST.
- El catálogo público y sus filtros leen MySQL. Los productos INACTIVOS se ocultan.
- La página de servicios y las opciones de reserva también leen MySQL y ocultan
  los servicios INACTIVOS. Los precios sin definir se muestran como «Consultar
  precio». Los beneficios de un plan se separan por líneas o punto y coma.
- Una categoría con productos no se puede eliminar. Un producto con pedidos
  asociados tampoco; puede marcarse INACTIVO para conservar el historial.
- Los servicios con citas asociadas no se pueden eliminar; pueden desactivarse.
- La imagen se indica mediante una ruta local, por ejemplo `/img/bexter.jpg`.
  Debe existir en `src/main/resources/static/img`; no hay carga de archivos.
- Hibernate valida el esquema existente; no crea, borra ni modifica tablas.

El panel requiere iniciar sesión con una cuenta ADMIN activa. Las cuentas CLIENTE
acceden a su página privada; el mantenimiento de usuarios se realiza desde el panel.
Consulta la sección **Seguridad y acceso** para activar el primer administrador.
La galería conserva las imágenes del sitio en memoria.
Las antiguas direcciones con `.html` y `/detalle-producto?id=...` se han retirado;
se utilizan las rutas actuales, por ejemplo `/productos` y `/servicios`.
La ficha individual `/productos/{id}` también se retiró: los productos se
consultan y se añaden al carrito desde el catálogo.

## Diseño público

Las páginas públicas adaptan el diseño de Figma Make a HTML/Thymeleaf. La
navegación conserva rutas independientes para servicios, productos, nosotros,
contacto y libro de reclamaciones. Los productos se añaden al carrito desde su
tarjeta, sin navegar a una ficha separada. El inicio conserva la galería de
mascotas y la ubicación; las preguntas frecuentes aparecen después del mapa y se
retiró la sección de recomendaciones.

Los estilos compartidos están en `style-figma.css` y su adaptación al proyecto en
`style-adaptaciones.css`. Las fotografías estáticas de la referencia se guardan en
`static/img/figma`; las imágenes de productos y servicios siguen viniendo de MySQL.
El menú móvil, el carrusel, los filtros, el carrito y el modo oscuro funcionan con
JavaScript, conservando las operaciones del administrador.

Los bloques aparecen con animaciones al bajar y vuelven a animarse al subir.
`scroll-reveal.js` coordina estos efectos y respeta la preferencia del sistema
de reducir movimiento. El login utiliza la imagen local `img-login.webp`.

Las páginas públicas cargan `style-general.css`, `style-figma.css` y
`style-adaptaciones.css`. Administración, documentos legales y errores agregan su CSS específico mediante el fragmento `head`. Las hojas del
diseño anterior se retiraron; se usa `null` cuando la página no necesita CSS propio.

## Estructura

El administrador usa el diseño de Figma: cabecera con el logo y «Administrador»,
tarjetas con los conteos de MySQL y una tabla con los tres productos de mayor ID
(los últimos registrados), incluidos los inactivos. Las acciones del resumen
abren los formularios existentes; al eliminar un producto se solicita confirmación
y se vuelve a su lista. Categorías, productos y servicios comparten cabecera,
navegación, formularios y pie del panel. `style-admin.css` contiene su diseño
adaptable y reutiliza los colores y las fuentes del sitio; `theme.js` conserva
el tema claro u oscuro entre todas las páginas.

`entity` contiene diez entidades JPA: usuario, cliente, mascota, categoria_producto,
producto, servicio, cita, pedido, detalle_pedido y reclamo. Cada una incluye las
validaciones de sus datos y los mapeos de sus claves foráneas. Los identificadores
se generan en MySQL y los booleanos primitivos no admiten null. El subtotal del
detalle de pedido es de solo lectura y MySQL lo calcula al insertar o actualizar.

`repository` accede a MySQL con Spring Data JPA. `service` implementa consultas y
operaciones transaccionales. `dto` contiene los formularios validados. `controller`
gestiona las rutas Thymeleaf. Estas cuatro capas y las páginas HTML de listado y formulario están implementadas
para las diez tablas. Los mantenimientos usan `@Controller`, formularios DTO
validados y Thymeleaf. Los identificadores, fechas de registro y valores calculados
no se pueden sobrescribir enviando campos adicionales. `config` define la cadena
de seguridad y el alta inicial del administrador. `security` contiene el principal
de sesión y el filtro que comprueba que la cuenta conserva el acceso.
`model/Producto` es la vista de lectura utilizada por el catálogo público.

## Mantenimientos del administrador

Las diez tablas tienen entidad, repositorio, servicio, controlador y páginas
Thymeleaf. Todos los registros se muestran en el administrador, incluidos los
inactivos; el catálogo público conserva sus filtros de visibilidad.

| Módulo | Ruta | Relaciones principales |
| --- | --- | --- |
| Usuarios | `/admin/usuarios` | Cuenta opcional de un cliente |
| Clientes | `/admin/clientes` | Usuario opcional, único por cliente |
| Mascotas | `/admin/mascotas` | Cliente responsable |
| Citas | `/admin/citas` | Mascota y servicio |
| Pedidos | `/admin/pedidos` | Cliente |
| Detalles de pedidos | `/admin/detalles-pedido` | Pedido y producto |
| Reclamos | `/admin/reclamos` | Cliente opcional y datos del reclamante |
| Categorías | `/admin/categorias` | Categoría de productos |
| Productos | `/admin/productos` | Categoría |
| Servicios | `/admin/servicios` | Servicio de una cita |

Para una demostración: registra un cliente, su mascota y una cita. Después crea
un pedido para ese cliente y usa **Ver detalles → Añadir un producto**. Las cuentas
de usuario son opcionales para los clientes presenciales. No vuelvas a importar
el SQL de instalación en una base existente; para agregar la columna de fotos,
usa únicamente la migración indicada en **Fotos de mascotas**.

Los selectores de relaciones usan registros existentes y el servidor vuelve a
comprobarlos al guardar. Una cuenta solo puede vincularse a un cliente. Las claves
foráneas impiden eliminar un usuario vinculado, un cliente con dependientes, una
mascota con citas o un pedido con detalles; la página muestra el motivo.

Cada producto aparece una sola vez por pedido. MySQL genera el subtotal a partir
de cantidad × precio unitario; Java recalcula el total al insertar, cambiar,
mover o eliminar detalles. Mover un detalle actualiza ambos pedidos dentro de
una transacción. Los importes que exceden la precisión de MySQL se rechazan.
El total no se introduce manualmente. Confirmar pedidos descuenta stock y cancelar
pedidos con reserva devuelve ese stock una sola vez. Los detalles solo se pueden
modificar mientras el pedido está pendiente. No se procesan pagos en línea.

Las fechas de nacimiento no pueden ser futuras. Pedidos y reclamos admiten
fechas pasadas o actuales; las citas admiten fechas futuras e históricas para su
mantenimiento. Las fechas de registro se asignan automáticamente.

## Seguridad y acceso

Spring Security autentica contra la tabla `usuario`, con sesiones HTTP y BCrypt
(factor de trabajo 12). No se usa JWT ni se almacenan contraseñas en texto plano.
No necesitas recrear la base ni volver a importar el script SQL.

### Primer administrador

Si ya creaste una cuenta **ADMIN**, activa y con contraseña desde el CRUD, inicia
sesión con ese correo y contraseña en `/login`. Las cuentas del tercer avance con
PBKDF2 siguen siendo válidas y se migran automáticamente a BCrypt después de un
inicio de sesión correcto. Las contraseñas anteriores que superan 72 bytes se
mantienen en PBKDF2 hasta que el administrador les asigne una nueva compatible.

Si todavía no tienes ningún administrador activo, agrega a tu `.env`:

```dotenv
ADMIN_BOOTSTRAP_ENABLED=true
ADMIN_NAME=Administrador
ADMIN_EMAIL=admin@pelucascaninas.example
ADMIN_PASSWORD=ESCRIBE_UNA_CONTRASEÑA_PROPIA
```

Usa una contraseña propia de al menos 8 caracteres y hasta 72 bytes UTF-8
(las tildes y los emojis pueden ocupar varios bytes). `ADMIN_EMAIL` debe coincidir
con el administrador desactivado del script si quieres activar esa cuenta; si
no existe, se crea una nueva. Nunca se convierte una cuenta CLIENTE en ADMIN por
este mecanismo. Si ya hay un ADMIN activo, estas variables no cambian sus datos
ni restablecen su contraseña.

1. Detén y vuelve a ejecutar con **F5** para cargar las variables.
2. Abre `/login` y entra con el correo y contraseña que configuraste.
3. Comprueba que puedes abrir `/admin`.
4. Cambia `ADMIN_BOOTSTRAP_ENABLED=false`, elimina `ADMIN_PASSWORD` de `.env`
   y reinicia. El usuario y su hash quedan guardados en MySQL.

Este alta inicial también permite recuperar acceso si no queda ningún ADMIN
activo; requiere acceso local a la configuración de la aplicación. No hay una
página pública de registro de administradores ni contraseñas predeterminadas.
Si ejecutas desde PowerShell, configura estas mismas variables con `$env:...`;
Maven no lee `.env` por sí solo. No publiques tu `.env` en GitHub.

### Roles, páginas y cierre de sesión

- **Visitante:** inicio, catálogo, servicios, nosotros, contacto, libro,
  política, términos, login y registro son públicos.
- **ADMIN:** acceso a `/admin` y los diez módulos CRUD. Los endpoints de Actuator
  también requieren ADMIN.
- **CLIENTE:** después de entrar ve `/mi-cuenta`, con su resumen, perfil, mascotas
  y citas. No puede leer, crear, editar ni eliminar registros del panel, incluso
  escribiendo la dirección directamente. Los pedidos son solicitudes sin cobro en línea;
  la disponibilidad, el pago y la entrega se coordinan con el negocio.

El botón de la web cambia a **Administrador** o **Mi cuenta** al iniciar sesión.
El panel y la cuenta tienen un botón **Cerrar sesión**, enviado mediante POST.
Cerrar sesión invalida la sesión y elimina su cookie. La sesión caduca después
de 30 minutos de inactividad; su identificador se renueva al autenticar.

### Registro de clientes

En `/login`, **Crear cuenta** abre `/registro`. El visitante completa nombres,
apellidos opcionales, teléfono, correo y contraseña con su confirmación. La clave
debe tener al menos 8 caracteres y ocupar como máximo 72 bytes en UTF-8.
El registro crea en una sola transacción un usuario activo con rol **CLIENTE** y
su perfil de contacto. La contraseña se almacena con BCrypt, nunca en texto plano.
Después se muestra el login con la confirmación para iniciar sesión.

El correo de acceso es único y se normaliza a minúsculas. El rol, el estado y los
identificadores no se aceptan desde el formulario público. Los administradores
se siguen creando desde el panel o el mecanismo inicial configurado. Si existe
un cliente sin cuenta con el mismo correo de contacto, no se vincula automáticamente:
se crea una ficha propia para evitar dar acceso a datos de otra persona.
Este registro utiliza las tablas existentes y no requiere otra migración.

Los formularios POST de Thymeleaf incluyen automáticamente el token CSRF; sin
él no se permite modificar datos ni cerrar sesión. No desactives esta protección.
Las respuestas privadas no se guardan en caché. Si se elimina o desactiva una
cuenta, o cambian su correo, rol o contraseña, su sesión anterior se invalida
en la siguiente navegación. Al cambiar tus propias credenciales deberás entrar
de nuevo. La página 403 conserva el estilo del sitio.

### Crear usuarios de prueba

Desde **Administrador → Usuarios → Nuevo usuario**, introduce un nombre, un correo
único, una contraseña y el rol CLIENTE o ADMIN, y marca **Cuenta activa**. Guarda.
Para comprobar al cliente sin cerrar la sesión del administrador, entra desde
otra ventana privada. El vínculo opcional en **Clientes → Cuenta de usuario**
asocia la cuenta con la ficha del cliente presencial.

Al editar un usuario, dejar la contraseña vacía conserva el hash anterior. Nunca
se muestra el hash ni se vuelve a imprimir la contraseña enviada si el formulario
contiene errores. Las contraseñas nuevas admiten entre 8 caracteres y 72 bytes;
una cuenta sin contraseña debe quedar desactivada.

La implementación sigue la documentación oficial de
[autenticación con base de datos](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/dao-authentication-provider.html)
y [protección CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html).

## Portal del cliente

Accede con una cuenta activa de rol CLIENTE. El administrador puede crearla en
**Usuarios** y vincularla opcionalmente a una ficha existente desde **Clientes**.
No hay registro público de cuentas.

| Página | Funciones |
| --- | --- |
| `/mi-cuenta` | Resumen, total de mascotas, próximas solicitudes/citas y siguiente visita |
| `/mi-cuenta/perfil` | Completar o actualizar nombres, apellidos, teléfono y correo de contacto |
| `/mi-cuenta/mascotas` | Consultar las mascotas propias, registrar y editar sus datos |
| `/mi-cuenta/citas` | Consultar todo el historial propio y cancelar solicitudes pendientes futuras |
| `/mi-cuenta/citas/nueva` | Solicitar atención para una mascota propia y un servicio activo |

Si el usuario aún no tiene ficha de cliente, su primer guardado de perfil crea
una vinculada a su cuenta. Si el administrador ya lo vinculó, se reutiliza esa
ficha. **No se vinculan fichas por coincidencia de correos.** Cambiar el correo de
contacto no cambia el correo de acceso, el nombre de usuario ni la contraseña.
Completar el perfil es obligatorio antes de registrar mascotas o solicitar citas.

Las solicitudes se guardan en MySQL como PENDIENTE, sin precio acordado. El
administrador las ve en **Citas**, confirma la disponibilidad y define el precio.
No son una confirmación automática de horario. Las fechas y horas se interpretan
como hora de Perú, igual que el resto de la agenda. El cliente no puede solicitar
fechas pasadas, usar servicios inactivos o repetir una solicitud activa para la
misma mascota en la misma fecha y hora.

Solo se pueden cancelar solicitudes propias PENDIENTES cuya fecha aún no haya
llegado. No se borran las citas ni las mascotas del historial. Para cambiar una
cita confirmada, el cliente debe contactar al negocio. Se conservan las operaciones
de mantenimiento general del administrador.

Las consultas y escrituras del portal comprueban el propietario en el servidor,
usando el ID de la sesión. Los formularios del cliente no incluyen permisos,
propietarios, estados ni precios editables. Cada cliente solo ve sus mascotas y
citas, incluso si cambia un ID en la dirección o envía campos adicionales.
No se requieren tablas nuevas. Para agregar fotos a una instalación anterior,
ejecuta únicamente la migración indicada abajo, no el SQL de instalación completo.

### Fotos de mascotas

En **Mis mascotas → Registrar mascota / Editar sus datos** se puede elegir una
foto opcional JPG o PNG de hasta **5 MB**. El formulario muestra una vista previa;
al guardar aparece como portada de la tarjeta. El administrador también puede ver
y reemplazar la misma foto desde **Mascotas → Editar**, o subirla al crear una
mascota. Sus fotos se consultan mediante `/admin/mascotas/{id}/foto`, exclusivo de
ADMIN. Si se edita sin elegir una nueva,
se conserva la foto anterior. Si hay errores en el formulario, los datos guardados
y la foto anterior no cambian; vuelve a seleccionar el archivo antes de reenviar.

En una base ya instalada, ejecuta primero
`database/migrations/20261030_foto_mascota.sql`. El SQL inicial actualizado ya
incluye la columna `mascota.foto`, que guarda un nombre generado, no la imagen.

Los archivos se almacenan en `./uploads/mascotas`, fuera de `src` y `target`, y se
conservan al reiniciar o recompilar. Puedes configurar una ruta propia mediante
`PET_PHOTOS_DIR` en `.env` (se recomienda una ruta absoluta al desplegar). La
carpeta se crea al subir la primera foto; el usuario que ejecuta Java debe poder
escribir en ella. **Respalda esta carpeta junto con MySQL**: la base solo contiene
las referencias. No subas las fotos privadas al repositorio; `uploads/` se ignora.

El servidor comprueba el contenido real de la imagen, limita sus dimensiones
(hasta 20 megapíxeles y 8192 píxeles por lado), la reduce a un máximo de 1600
píxeles por lado y la vuelve a codificar como JPEG, eliminando los metadatos del
original. Los nombres UUID impiden utilizar rutas enviadas por el navegador.
Al reemplazar una foto o eliminar una mascota desde el administrador, la imagen
anterior solo se retira después de confirmar la transacción de MySQL. Un rollback
retira la imagen nueva y conserva la anterior.

Las fotos se sirven desde `/mi-cuenta/mascotas/{id}/foto`, con sesión y verificación
del propietario. No hay una carpeta pública de fotos ni se modificó la galería
pública del inicio. Los clientes sin foto conservan una tarjeta con una huella.

## Pedidos sin pasarela de pagos

**Base existente:** antes de reiniciar, ejecuta en Workbench
`database/migrations/20261030_pedidos_reclamos.sql`. Agrega `pedido.stock_descontado`,
`reclamo.respuesta` y `reclamo.fecha_respuesta` sin borrar registros ni modificar
el inventario. El SQL de instalación actualizado ya incluye esos campos.

1. El administrador registra el stock real en **Productos**; el stock inicial del
   script es cero y debe cargarse antes de solicitar pedidos.
2. El cliente agrega productos al carrito y pulsa **Revisar y enviar pedido**.
   Debe iniciar sesión como CLIENTE y completar su perfil. El carrito se conserva
   en el navegador si debe iniciar sesión o completar datos.
3. El servidor muestra precios actuales y cantidades. Se pueden enviar observaciones;
   no se reciben importes, estados ni propietarios desde el navegador.
4. **Enviar pedido** crea un PENDIENTE y sus detalles en una transacción. No cobra
   ni reserva stock. Solo después de confirmar el registro se restan del carrito
   las cantidades enviadas. Si falla el envío, el carrito se conserva.
5. En `/admin/pedidos`, el administrador revisa los datos y confirma. La confirmación
   requiere productos y stock suficiente, y descuenta inventario una sola vez.
6. CONFIRMADO puede pasar a ENTREGADO o CANCELADO. Cancelar devuelve únicamente el
   stock reservado por esta versión. Repetir un estado no duplica movimientos.
   ENTREGADO y CANCELADO son finales y no se reabren.

El cliente consulta `/mi-cuenta/pedidos` y el detalle de cada pedido propio. El
botón de WhatsApp abre una coordinación manual por número de pedido; no envía
mensajes automáticamente ni acredita pagos. El resumen vence a los 15 minutos;
si cambian precios, stock o productos, se debe actualizar antes de enviar.
Solo se mantiene un resumen activo por sesión: abrir otro reemplaza el anterior.
Los envíos repetidos con el mismo resumen no crean pedidos duplicados.

Mientras un pedido está confirmado, entregado o cancelado no se pueden modificar
ni eliminar sus detalles. Para conservar el historial no se borran pedidos con
detalles. Los pedidos anteriores a esta función no sufren descuentos retroactivos;
el indicador de reserva parte de false y solo se activa al confirmar desde PENDIENTE.

## Libro de reclamaciones

El formulario público `/libro-reclamaciones` guarda RECLAMOS o QUEJAS en PENDIENTE,
con fecha asignada por el servidor y número de registro.

Un visitante puede enviar una solicitud sin cuenta: su número se muestra al
terminar, pero no se publica una página de consulta con datos personales. Si el
usuario entra como CLIENTE debe completar su perfil y la solicitud se vincula
exclusivamente con su cuenta; no se asocia por coincidencia de correos.

En **Mis reclamos** (`/mi-cuenta/reclamos`) el cliente ve su historial y las
respuestas, pero no puede editar ni borrar envíos. En **Administrador → Reclamos**
se puede pasar a EN_PROCESO o ATENDIDO. Para marcar ATENDIDO se requiere una
respuesta; la fecha de respuesta se asigna automáticamente y se muestra al cliente.
Editar la respuesta actualiza esa fecha. No se envían correos ni mensajes externos.

## Pruebas

Las pruebas HTTP verifican el sitio, sesiones, roles, CSRF, migración de hashes y
el CRUD completo de los diez módulos contra MySQL. Necesitan una
instancia/base **exclusiva para pruebas**, con el esquema y los datos iniciales del
script. No las apuntes a tu base de trabajo: prueban inserciones y eliminaciones.
El perfil test exige TEST_DB_URL explícitamente para evitar usar la conexión normal.

```powershell
$env:TEST_DB_URL = 'jdbc:mysql://localhost:33316/pelucas_caninas?allowPublicKeyRetrieval=true'
$env:TEST_DB_USER = 'root'
# Configura TEST_DB_PASSWORD si tu instancia de pruebas tiene contraseña.
.\mvnw.cmd test
```

El puerto 33316 es un ejemplo para una segunda instancia local; no se crea
automáticamente al ejecutar Maven.

## Reserva con cuidados adicionales

En bases existentes ejecuta `database/migrations/20261031_citas_adicionales.sql`
antes de reiniciar. Añade a `cita` el campo opcional `adicionales_solicitados`;
no crea tablas nuevas ni cambia citas anteriores. El SQL de instalación ya lo incluye.

El cliente elige un servicio principal activo (PLAN) y varios cuidados ADICIONAL.
El servidor valida la selección y guarda sus nombres como el alcance solicitado
en ese momento, separado de las observaciones. Este texto se conserva si después
se renombra o retira un cuidado del catálogo. Se muestra en Mis citas y en el
listado y edición de citas del administrador. Precio y horario siguen pendientes
de confirmación.

La especie de las mascotas del cliente se fija en PERRO, también en el servidor.
Reservar desde el inicio con sesión de cliente abre `/mi-cuenta/citas/nueva`;
para visitantes se conserva el formulario de WhatsApp.

En el selector de servicio principal también aparece **Solo servicios adicionales**.
Esta opción exige al menos un cuidado adicional. El primero se guarda como servicio
de la cita y los restantes como complementos, sin duplicarlos en el historial.
No requiere otra migración.

## Protección del acceso administrativo

Desde Usuarios no se puede eliminar, desactivar ni cambiar a CLIENTE la cuenta
con la que se ha iniciado sesión. Tampoco se puede retirar el acceso del último
administrador activo. El listado y el formulario indican las cuentas protegidas;
las restricciones se verifican en el servicio aunque se manipule el HTML o el POST.
Los cambios bloqueados no guardan parcialmente el resto del formulario.

Las operaciones de mantenimiento bloquean los administradores activos en un
orden común dentro de la transacción y vuelven a comprobar la sesión tras el
bloqueo. Así dos peticiones simultáneas no pueden dejar el sistema sin acceso.
Se permite gestionar otro administrador cuando queda otro activo. El primer
administrador se puede crear con la configuración inicial habitual. No se requiere
una migración de base de datos para estas protecciones.

## Seguridad de cuentas y auditoría

**Base existente:** antes de reiniciar ejecuta en Workbench
`database/migrations/20261031_auditoria_administrativa.sql`. Crea únicamente la
nueva tabla de auditoría; no borra ni modifica los datos del negocio. Las bases
nuevas creadas con el SQL de instalación actualizado ya la incluyen. Ahora hay
10 tablas del negocio y una tabla adicional para la bitácora.

- **Contraseña propia:** el administrador necesita su clave actual al cambiarla
  en Usuarios. El cliente dispone de Mi cuenta → Seguridad, con clave actual,
  nueva y confirmación. Los campos no se rellenan al fallar. Un cambio correcto
  cierra la sesión; las demás sesiones anteriores se revocan en su siguiente
  petición. Las claves nuevas continúan almacenándose con BCrypt. El administrador
  puede restablecer claves de otras cuentas sin conocer la contraseña anterior.
- **Historial:** intentar eliminar una cuenta con citas, pedidos o reclamos
  vinculados la desactiva. Conserva su usuario, ficha de cliente y relaciones;
  una cuenta ya inactiva permanece así. Tampoco se permite desvincular o cambiar
  la cuenta de un cliente que tiene ese historial. Se mantienen las protecciones
  de cuenta propia y último administrador activo.
- **Login:** tras 5 fallos en 15 minutos para el mismo correo, espera de 5 minutos.
  Se aplica también a correos inexistentes y variantes de mayúsculas/espacios.
  Una IP tiene un límite adicional de 20 fallos. Los intentos durante la espera
  no la prolongan. Un acceso correcto limpia los fallos de la cuenta, sin limpiar
  el límite de IP. CSRF permanece habilitado y las cabeceras de IP enviadas por el
  navegador no se usan como fuente de confianza.
- **Auditoría:** `/admin/auditoria`, solo para ADMIN, muestra operaciones
  confirmadas de los 10 módulos, con paginación, fecha, acción, ID de registro
  y nombre/correo/ID del administrador. Es de solo lectura y no registra claves,
  hashes, contenido de formularios ni cambios rechazados. Se guarda en la misma
  transacción que el cambio. La identidad del actor se conserva aunque se elimine
  posteriormente su cuenta. No reconstruye acciones anteriores a esta actualización.

Los parámetros `app.login.max-intentos`, `app.login.max-intentos-ip`,
`app.login.ventana-segundos` y `app.login.bloqueo-segundos` se configuran en
`application.properties`. Los contadores son temporales, en memoria, con
caducidad y tamaño limitado por instancia. Se reinician al arrancar la aplicación;
un despliegue con varios servidores requeriría un almacén compartido.
