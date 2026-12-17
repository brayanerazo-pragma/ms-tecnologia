# Microservicio de tecnologias

## Configuracion

Se requiere Java 17, Docker Compose y MySQL 8.4. Copie `.env.example` a `.env`,
defina contrasenas locales para `DB_PASSWORD` y `MYSQL_ROOT_PASSWORD`, y ejecute
`docker compose up -d`. MySQL escucha en el puerto local `DB_PORT` (3307 por
defecto), redirigido al puerto 3306 del contenedor. Espere a que el servicio
este saludable con `docker compose ps`.

Configure `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME` y `DB_PASSWORD` en
el entorno de la aplicacion antes de iniciarla con `gradlew.bat bootRun`
(Windows) o `./gradlew bootRun`. Para ejecutarla fuera de Docker, use
`DB_HOST=localhost` y el mismo `DB_PORT` de Compose. Compose lee `.env`
automaticamente, pero la aplicacion no lo carga.

El microservicio HTTP escucha en `8080` por defecto (`http://localhost:8080`).
Puede cambiarlo con la variable de entorno `SERVER_PORT`. Este puerto es
independiente de `DB_PORT` (3307 para MySQL). Swagger UI esta disponible en
`http://localhost:8080/swagger-ui.html` y OpenAPI en
`http://localhost:8080/v3/api-docs` con el puerto predeterminado.
Los consumidores deben apuntar al puerto HTTP; para `ms-capacidad`, configure
`TECHNOLOGY_SERVICE_BASE_URL=http://localhost:8080`.

## Ambientes

Selecciona el perfil con la variable de entorno `SPRING_PROFILES_ACTIVE`:

| Perfil | Inicializacion de `schema.sql` |
| --- | --- |
| `local` | Activada |
| `dev` | Activada |
| `staging` | Desactivada |
| `prod` | Desactivada |

Sin perfil activo, o con un perfil distinto, la inicializacion esta desactivada.
Configura las variables `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME` y
`DB_PASSWORD` por separado para cada ambiente; no incluyas credenciales reales
en archivos versionados. En PowerShell, por ejemplo, activa el perfil local con
`$env:SPRING_PROFILES_ACTIVE = "local"` antes de ejecutar la aplicacion.

Cuando esta activado, `schema.sql` crea la tabla `technologies` si no existe;
no modifica tablas existentes. En staging y prod el esquema debe estar
preparado previamente mediante el proceso de despliegue. El proyecto aun no
incluye una herramienta de migraciones.

Los valores de inicializacion de MySQL solo se aplican al crear el volumen por
primera vez. Cambiar las variables despues no modifica las credenciales ni la
base ya existentes. El volumen `mysql_data` conserva los datos al detener
Compose; una base PostgreSQL anterior no se migra automaticamente.

## Registrar tecnologia

`POST /tecnologias` con `Content-Type: application/json` y `X-Role: ADMIN`:

```json
{"nombre":"Java","descripcion":"Lenguaje de programacion"}
```

Devuelve HTTP 201 con `id`, `nombre` y `descripcion`. El nombre y la
descripcion son obligatorios, no pueden contener solo espacios y tienen un
maximo de 50 y 90 caracteres, respectivamente. Antes de validar y guardar el
nombre se eliminan sus espacios iniciales y finales; los espacios interiores se
conservan. La unicidad no distingue mayusculas de minusculas y si distingue
acentos. Un cuerpo invalido devuelve 400; un nombre duplicado devuelve 409.

En una base existente, `CREATE TABLE IF NOT EXISTS` no cambia la colacion.
Antes de aplicar la nueva regla, revisa y resuelve manualmente posibles
duplicados con `SELECT TRIM(nombre) COLLATE utf8mb4_0900_as_ci, COUNT(*)
FROM technologies GROUP BY TRIM(nombre) COLLATE utf8mb4_0900_as_ci
HAVING COUNT(*) > 1;`. Haz una copia de seguridad y aplica el script
`migrations\001-nombre-unico.sql` una sola vez. La operacion falla si existen
duplicados al normalizar los nombres; no elimina ni combina registros.

La prueba concurrente con MySQL real esta desactivada por defecto. Para
ejecutarla, prepara una base de datos aislada y configura las variables
`TECHNOLOGY_TEST_DB_URL` (URL R2DBC), `TECHNOLOGY_TEST_DB_USERNAME` y
`TECHNOLOGY_TEST_DB_PASSWORD`. Despues ejecuta:
`$env:TECHNOLOGY_MYSQL_INTEGRATION_TEST = "true"; .\gradlew.bat test --tests "*TechnologyConcurrencyIntegrationTest" --rerun-tasks`.
La prueba crea la tabla si no existe e inserta datos de prueba; no uses una
base compartida o con datos importantes.

El filtro WebFlux exige una unica cabecera `X-Role` con el valor exacto `ADMIN`
para registrar tecnologias y consultarlas por ID. Si falta o es invalida devuelve
HTTP 403. No afecta otras rutas o metodos. Esto no autentica al usuario: cualquier cliente que pueda
acceder directamente al servicio puede enviar esa cabecera. Para usarlo como
control de acceso confiable, un gateway autenticado debe sobrescribir la
cabecera y restringir el acceso directo al microservicio.

Las reglas se declaran como beans `RouteRoleRule` en `RouteAuthorizationConfig`,
con metodo HTTP, patron de ruta, conjunto de roles permitidos y mensaje de rechazo.
Para habilitar mas roles en una ruta, amplia su conjunto; para nuevas rutas,
agrega otra regla sin modificar `RoleAuthorizationWebFilter`. La solicitud sigue
enviando un solo rol y basta con que pertenezca al conjunto permitido.
Si varias reglas coinciden, debe satisfacerlas todas. Las rutas sin regla
continuan sin restriccion de rol, incluidas las de Swagger.

El modelo valida sus campos y normaliza el nombre al construirse; el caso de uso
consulta si existe antes de guardarlo.
MySQL conserva el indice unico y la comparacion sin distinguir mayusculas como
respaldo para registros concurrentes; la consulta previa por si sola no evita
duplicados simultaneos.

Los adaptadores HTTP y de persistencia utilizan mappers para convertir los DTO y
las entidades al modelo de dominio y viceversa. Los puertos del dominio definen
los contratos que implementan o utilizan esos adaptadores.

Un manejador global WebFlux devuelve los errores HTTP con un campo `message`.
Los errores internos responden con HTTP 500 y un mensaje generico, sin exponer
detalles de infraestructura. `ErrorResponseTranslator` centraliza la traduccion:
los errores de negocio usan HTTP 400 salvo los estados especificos declarados en
su mapa, como HTTP 409 para nombres duplicados. El manejador tiene prioridad sobre
el manejador de estados de WebFlux para conservar el cuerpo JSON.

## Consultar tecnologia

`GET /tecnologias/{id}` con `X-Role: ADMIN` consulta un identificador entero positivo y devuelve
HTTP 200 con `id`, `nombre` y `descripcion`. Si el ID no es valido devuelve
400, y si no existe devuelve 404. Si falta la cabecera de rol o es invalida,
devuelve 403. La cabecera no implementa autenticacion: se requiere un gateway
confiable para restringir el acceso.

## Swagger / OpenAPI

Con la aplicacion iniciada, abre `/swagger-ui.html` en el mismo host y puerto
del microservicio. El contrato JSON esta disponible en `/v3/api-docs`.
La documentacion incluye los DTO, las restricciones de los campos, la cabecera
obligatoria `X-Role: ADMIN` y las respuestas de ambas operaciones.
En Swagger UI usa **Try it out** y conserva `ADMIN` en el parametro `X-Role`.
Las rutas de documentacion no requieren esa cabecera.
Las configuraciones HTTP se ubican en `infrastructure.entrypoints.config`.
El contrato de las operaciones se configura en `TechnologyOpenApiConfig`;
`TechnologyRouter` contiene solamente el enrutamiento.

## HU-6B: coordinacion y eliminacion de tecnologias

Las operaciones internas requieren una unica cabecera `X-Role: ADMIN`. Se
reutiliza el filtro existente por decision explicita: NO autentica a
`ms-capacidad`, cualquiera puede enviar esa cabecera. La seguridad efectiva
requerida por la HU queda pendiente; no exponer estas rutas como si estuvieran
autenticadas.

| Operacion | Ruta | Respuesta |
| --- | --- | --- |
| Reservar referencias | `PUT /tecnologias/referencias/{operationId}` | 204 |
| Liberar referencias | `PUT /tecnologias/referencias/{operationId}/liberacion` | 204 |
| Solicitar/reintentar borrado | `POST /tecnologias/eliminaciones` | 200 o 202 |

PUT y POST reciben `{"ids":[1,2]}` (1 a 100 enteros positivos; se deduplican
y ordenan) e `Idempotency-Key` UUID canonico. En PUT la clave coincide con
`operationId`. La misma clave con otro conjunto o tipo de operacion devuelve
409. La liberacion admite llegar antes que la reserva y deja una marca durable
que impide reactivar reservas tardias. Las claves y marcas no deben purgarse
mientras puedan llegar reintentos.

El borrado devuelve `operationId`, `pending` y `results` con `id` y `status`:
`ELIMINADA` (incluye inexistentes), `CONSERVADA` (referenciada) o `PENDIENTE`.
202 nunca confirma una eliminacion; reenviar POST con los mismos IDs y clave
para reanudarla u obtener su resultado. Un resultado terminal se conserva incluso tras
liberar referencias; para evaluar de nuevo una tecnologia conservada use
otra clave. 400 indica entradas invalidas, 403 cabecera de rol invalida, 404
tecnologia a reservar inexistente, 409 conflicto y 503 resultado no
confirmado: reintentar con los mismos IDs y clave. Los errores internos
siguen el manejador global, sin detalles de infraestructura.

Todas las reservas, liberaciones y decisiones de borrado comparten una fila
InnoDB bloqueada transaccionalmente, incluso entre replicas. Esto serializa
los lotes y limita el rendimiento, pero evita la carrera entre comprobacion
y borrado sin transacciones distribuidas. Una FK RESTRICT es respaldo adicional.
Cada lote de borrado es atomico; su intencion se confirma antes, por separado,
para que un fallo deje trabajo pendiente recuperable. Las reservas no caducan.

### Despliegue inicial obligatorio

El borrado viene deshabilitado (`TECHNOLOGY_CLEANUP_ENABLED=false`); las
solicitudes se guardan como pendientes. Antes de habilitarlo:

1. Respaldar ambas bases y pausar TODOS los escritores de asociaciones y los
   consumidores de borrados, incluidas versiones antiguas.
2. Aplicar `src\main\resources\technology-coordination.sql` sobre tecnologia,
   con `technologies` ya creada y en InnoDB. En local/dev el inicializador
   aplica ambos scripts; en otros perfiles se requiere aplicacion manual.
3. Aplicar el esquema y backfill `technology-reference-jobs.sql` de capacidad
   con sus escritores aun pausados. Desplegar la version coordinada y dejar
   que su reconciliador registre todas las referencias preexistentes.
4. Verificar que todas las capacidades y asociaciones tienen un trabajo
   ACTIVE con la lista exacta de IDs, y que esas reservas existen completas
   en `technology_references`. Si alguna tecnologia falta, resolver el dato
   inconsistente; no habilitar el borrado ni marcar el trabajo a mano.
5. Habilitar `TECHNOLOGY_CLEANUP_ENABLED=true` en todas las replicas de
   tecnologia y reanudar solo escritores que usen el protocolo. Ante una
   restauracion o retorno a versiones antiguas, deshabilitar primero el borrado
   y repetir la reconciliacion con escrituras pausadas.

Nunca compartir tablas ni crear FKs entre las bases de los micros. No modificar
asociaciones directamente ni reutilizar IDs de capacidades/tecnologias.
HU-6A conserva la responsabilidad de comprobar referencias desde bootcamps:
esta entrega no expone un endpoint para eliminar capacidades sin esa proteccion.

Las pruebas opcionales `TechnologyCoordinationIntegrationTest` usan las mismas
variables `TECHNOLOGY_MYSQL_INTEGRATION_TEST`, `TECHNOLOGY_TEST_DB_URL`,
`TECHNOLOGY_TEST_DB_USERNAME` y `TECHNOLOGY_TEST_DB_PASSWORD` descritas arriba.
Requieren un esquema desechable y permisos DDL (crean tablas y triggers).

## Cobertura de pruebas

Ejecuta `.\gradlew.bat test` (o `./gradlew test`) para correr las pruebas y
generar los reportes JaCoCo en `build\reports\jacoco\test\html\index.html`
y `build\reports\jacoco\test\jacocoTestReport.xml`. Tambien puedes ejecutar
`.\gradlew.bat jacocoTestReport` para ejecutar las pruebas y generar el reporte.
Si se filtran pruebas con `--tests`, el reporte solo cubre las pruebas ejecutadas.
No se ha configurado un umbral minimo de cobertura.
