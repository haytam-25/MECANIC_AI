# MecanicAI · Tu mecánico con IA

SaaS web (pensado para el móvil) en el que el usuario elige su coche —**marca → modelo → año → motorización → matrícula y kilómetros**— y
después pregunta lo que necesite a un mecánico de inteligencia artificial que responde teniendo en cuenta ese coche
concreto.

| Portada | Elige la marca | Motorización | Tu coche |
| :---: | :---: | :---: | :---: |
| ![Portada con inicio de sesión con Google o modo invitado](docs/capturas/1-portada.png) | ![Asistente: elegir la marca](docs/capturas/2-elige-marca.png) | ![Sugerencias de motorización por modelo y año](docs/capturas/3-motorizacion.png) | ![Página del coche: chat e informe médico](docs/capturas/4-coche.png) |
| **Chat con la IA** | **Garaje** | **Informe médico** | |
| ![Chat con el mecánico IA](docs/capturas/5-chat.png) | ![Garaje en el menú lateral](docs/capturas/6-garaje.png) | ![Informe médico por colores](docs/capturas/7-informe.png) | |

## Funcionalidades

- **Asistente del coche** en 5 pasos con buscador. Catálogo de 57 marcas y 690 modelos del mercado español con sus
  años de venta. El [catálogo local](docs/catalogo-motores.md) sugiere hasta seis motores por modelo y año para
  19 marcas, incluida Fiat. Si falta un año en una marca local, puedes introducir el motor a mano sin consultar a Gemini. Para las demás se consulta la caché y, si falta la combinación, Gemini.
  Si el coche no está, se puede escribir a mano o elegir "no sé el motor". El último paso pide los
  **kilómetros actuales** (obligatorios, entre 0 y 2.000.000) y la **matrícula** opcional. El chat usa el kilometraje
  y omite la matrícula. El PDF del historial incluye ambos datos si se conocen.
- **Kilometraje del garaje**. Los coches anteriores a V13 siguen disponibles sin lectura. Puedes introducirla o
  corregirla manualmente en la ficha. Las nuevas reparaciones y los nuevos informes proponen los km actuales.
  Guardar una lectura superior actualiza el coche. Una reparación de 70.000 km conserva esa cifra en su historial
  aunque el coche ya tenga 150.000 km. Los informes guardados conservan su propia lectura.
- **Chat con IA en tiempo real** (streaming, como ChatGPT/Gemini): respuestas en Markdown, botón de detener, reintentar
  si falla, copiar la respuesta y sugerencias rápidas. El "mecánico" conoce el coche, avisa de los riesgos de seguridad y
  dice cuándo ir al taller.
- **Página de cada coche**: al elegir un coche (con el asistente o desde el garaje) se abre su página con dos
  opciones: **Chat con el mecánico** (sus consultas anteriores y el botón para empezar una nueva) e **Informe médico**.
- **Cesta**: la lista de la compra de cada coche (recambios, aceite, herramientas…). Se escribe en un bloc de notas,
  el papel cae dentro de una cesta que marca cuántos artículos lleva y, al tocarla, sale un ticket para ir marcando
  lo comprado: al cerrarlo, lo marcado sale de la cesta. **Con cuenta de Google** se guarda en la base de datos
  (`basket_item`, hasta 30 artículos entre todos los coches: `app.limits.max-basket-items`); **como invitado** vive
  en la pestaña y pasa a la cuenta al iniciar sesión.
- **Documentación** (solo con cuenta de Google): los papeles de cada coche en tres carpetas fijas
  (**permiso de circulación / cédula**, **ITV / VTV / RTO** y **seguro obligatorio**) y las que cree el usuario con el
  nombre que quiera. En cada una se suben **fotos o PDF** (las fotos se reducen en el navegador antes de subirse y el
  servidor comprueba el tipo real de cada archivo: solo JPEG, PNG, WebP o PDF de hasta 5 MB). Se guardan en la base de
  datos (`document_section` y `document_file`), hasta 10 archivos por cuenta entre todos los coches
  (`app.limits.max-documents`; la app no muestra la cifra). La ITV y el seguro llevan **fecha de caducidad** y un
  **aviso por email**: desde dos meses antes se manda uno cada semana hasta el día en que caduca (ver
  [Avisos por email](#avisos-por-email)). Los invitados ven la sección y la invitación a iniciar sesión.
- **Informe médico**: indicas sus kilómetros y hace cuántos km o cuánto tiempo se
  le cambió cada cosa (aceite, filtros, bujías, correa o cadena de distribución, correa de accesorios, frenos,
  neumáticos, refrigerante, batería, amortiguadores…). Devuelve un informe por colores: **rojo** (toca cambiarlo),
  **ámbar** (pronto), **verde** (al día) y **gris** (sin datos), con un botón para preguntar al mecánico IA por lo
  pendiente. La IA indica si ese motor lleva correa (o correa bañada en aceite) o cadena y sus intervalos de
  mantenimiento; se guarda en caché (`maintenance_cache`) y, si la IA no responde, se usan intervalos habituales.
  Lo poco importante (filtro de habitáculo y escobillas) se revisa siempre cada 4 años.
  **Con cuenta de Google** se guarda el último informe de cada coche (`health_report`) y se pueden hacer 20 informes a
  la semana; **como invitado** no se guarda nada y se pueden hacer 3 al día (se le invita a iniciar sesión). Solo cuenta
  el primer informe de cada coche: actualizar sus datos después es gratis. El límite no se muestra hasta que quedan
  pocos (5 con cuenta, 1 como invitado). Hacer un informe no gasta IA: solo el plan de
  cada versión de coche, una vez. Configurable con `FREE_WEEKLY_REPORTS` y `GUEST_DAILY_REPORTS`.
- **Portada** con dos opciones: **Iniciar con Google** o **Modo Invitado** (pocos mensajes al día y nada guardado en
  el servidor). Como invitado, los coches y sus consultas solo duran mientras la pestaña esté abierta
  (`sessionStorage`); al iniciar sesión se guardan automáticamente en la cuenta.
- **Garaje** en el menú lateral (hasta 5 coches por usuario), con la recomendación de iniciar sesión para los
  invitados. Historial de consultas por coche (se guardan las 20 más recientes: al empezar la 21ª se borra la más
  antigua; cada una admite hasta 100 mensajes, `app.limits.max-messages-per-conversation`), borrar consultas/coches y
  **eliminar la cuenta** (RGPD).
- **Compartir una consulta por WhatsApp** (botón «Compartir» del chat). Con cuenta se crea un enlace público de solo
  lectura, `/compartido/<código>`, que enseña la consulta hasta el último mensaje de ese momento (sin nombre ni
  matrícula), caduca a los 30 días y se puede dejar de compartir; al volver a compartir, el mismo enlace se pone al
  día. Como invitado, la consulta se envía como texto en el propio mensaje de WhatsApp (no se sube nada). La página
  compartida no se indexa (`noindex`) y lleva un botón que abre el asistente con ese mismo coche.
- **Límites**: invitado 5 mensajes/día y 3 informes médicos/día; cuenta gratuita 20 mensajes/día y 20
  informes/semana (configurable). Plan **PRO** preparado para el futuro (más mensajes y otro modelo de IA).
  Contra abusos: 6 mensajes y 10 consultas de motores o mantenimiento por minuto, y un cupo diario entre todos los
  invitados (`GUEST_DAILY_MESSAGES_TOTAL` y `GUEST_DAILY_LOOKUPS_TOTAL`, 300 por defecto) para que nadie pueda
  agotar la cuota de Gemini que comparten con las cuentas. Los topes están en `app.limits` (`application.yml`).
  Delante de todo, nginx limita la API a 10 peticiones por segundo (ráfagas de 40) y 20 conexiones a la vez por IP
  (`frontend/nginx.conf`).
- **Dictado por voz** (botón de micrófono, Web Speech API del navegador, sin coste).
- **Instalable como app** (PWA): pantalla completa y vertical, icono propio.
- Diseño mecánico: grafito y acero cepillado, logotipo circular con la M, llanta como indicador de carga, tapacubos
  por marca, pasos en forma de tuerca y franja de dibujo de neumático.
- **Páginas legales**: política de privacidad (`/privacidad`), términos y aviso legal (`/terminos`) y política de
  cookies (`/cookies`), enlazadas desde la portada y el menú. Son HTML estático en `frontend/public/*.html`:
  actualízalas si cambia qué datos se guardan o con quién se comparten.
- **SEO**: `robots.txt`, `sitemap.xml`, etiquetas Open Graph (vista previa al compartir, con `og-image.png`) y datos
  estructurados (schema.org) en `index.html`. La portada explica la app bajo el inicio de sesión para que Google tenga
  texto que leer, y hay **guías de mecánica** en HTML estático (`/guias`, en `frontend/public/guias*`) pensadas para
  atraer búsquedas. Para añadir una guía, copia una existente, enlázala en `guias.html` y ejecuta
  `npm run generate-seo` (la añade al sitemap). Las rutas que no existen devuelven 404 (nginx) para que Google no las
  indexe.
- **Averías por modelo y códigos de avería** (`/coches`, `/coches/seat-ibiza`, `/codigos`, `/codigos/p0420`): páginas
  estáticas para búsquedas como «averías Seat Ibiza», «Golf correa o cadena» o «código P0420». El contenido está en
  `frontend/seo/coches.json` y `frontend/seo/codigos.json`, y `npm run generate-seo` (en `frontend/`) escribe con él
  los HTML de `frontend/public/coches*` y `frontend/public/codigos*` y el `sitemap.xml`. Esos HTML se suben al
  repositorio: el build de Docker no los genera. Para añadir un modelo o un código, añade su entrada al JSON y vuelve
  a ejecutar el script (comprueba la marca y el modelo contra el catálogo del backend).
- **Enlaces con el coche o la pregunta ya puestos**: `/?marca=seat&modelo=ibiza` abre el asistente con la marca y el
  modelo elegidos, y `/?q=…` lleva esa pregunta al chat al terminar de elegir el coche (escrita, sin enviar). Quien
  llega por uno de estos enlaces entra directamente como invitado. Los usan las páginas estáticas.

## Tecnologías

| Parte | Tecnología |
| --- | --- |
| Frontend | React 19 + TypeScript + Vite 8, React Router 8, react-markdown, vite-plugin-pwa |
| Backend | Java 25 + Spring Boot 4.1 + Maven (Spring Security OAuth2, Spring Data JPA, Flyway, validación) |
| Base de datos | PostgreSQL 17 |
| IA | Google Gemini con el SDK oficial `com.google.genai` (detrás de una interfaz `AiClient` para poder cambiar de proveedor) |

```
MecanicAI/
├── backend/            API REST (Spring Boot)
│   └── src/main/
│       ├── java/com/mecanicai/   auth, user, vehicle, catalog, chat, ai, usage, config
│       └── resources/            application.yml, catalog/{vehicles,engines}.json, db/migration (Flyway)
├── frontend/           Web (React + Vite)
│   └── src/            api, components, context, features (wizard, chat), pages, styles
├── compose.yaml        Despliegue con contenedores (PostgreSQL + backend + nginx)
└── docs/
    ├── capturas/
    └── marca/          Logotipo en PNG (120 px para la consola de Google y 512 px)
```

**Logotipo**: el original es `frontend/public/logo.svg`. Si lo cambias, regenera el favicon y los iconos de la app con
`cd frontend && npm run generate-pwa-assets`.

## Puesta en marcha en local

El orden siempre es el mismo: **1) base de datos → 2) backend → 3) frontend**. El backend necesita la base de datos
para arrancar (crea las tablas al iniciar) y la web necesita el backend para funcionar.

### 1. Requisitos

- **JDK 25** (Fedora solo trae el JRE; para compilar hace falta el JDK):
  ```bash
  sudo dnf install java-25-openjdk-devel
  ```
- **Node.js 22+** y **podman** (ya los tienes).

### 2. Base de datos (primero)

```bash
podman run -d --name mecanicai-db -p 5432:5432 \
  -e POSTGRES_DB=mecanicai -e POSTGRES_USER=mecanicai -e POSTGRES_PASSWORD=mecanicai \
  -v mecanicai-data:/var/lib/postgresql/data docker.io/library/postgres:17-alpine
```

Las siguientes veces basta con `podman start mecanicai-db`. Las tablas las crea Flyway al arrancar el backend.

### 3. Backend (segundo)

```bash
cd backend
cp .env.example .env        # y pon tu GEMINI_API_KEY (ver más abajo)
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Sin `GEMINI_API_KEY`, el perfil `dev` arranca la IA en **modo demo** (respuestas de ejemplo) para poder trabajar en la
interfaz sin clave. Sin credenciales de Google, la portada solo ofrece el **Modo Invitado**.

### 4. Frontend (tercero)

```bash
cd frontend
npm install
npm run dev
```

Abre <http://localhost:5173>. Vite reenvía `/api`, `/oauth2` y `/login/oauth2` al backend (puerto 8080), así el
navegador ve un único dominio y las cookies de sesión funcionan.

**Probar en tu móvil** (misma wifi): `npm run dev -- --host` y abre `http://IP-DE-TU-PC:5173`. El micrófono y la
instalación como app requieren HTTPS fuera de `localhost`, así que para probarlos en el móvil hay que desplegarla con
HTTPS.

## Conseguir la API key de Gemini (gratis)

1. Entra en <https://aistudio.google.com/apikey> con tu cuenta de Google y pulsa **Create API key**.
2. Ponla en `backend/.env` como `GEMINI_API_KEY=...` y reinicia el backend.

Modelos por defecto, **en orden de preferencia**: si uno está saturado (algo habitual en la capa gratuita), la app
prueba automáticamente el siguiente. Se cambian con variables de entorno (ver `application.yml`):

| Uso | Modelos | Variable |
| --- | --- | --- |
| Chat plan gratuito (razonamiento mínimo) | `gemini-3.5-flash-lite`, `gemini-3.5-flash`, `gemini-3-flash-preview`, `gemini-3.1-flash-lite`, `gemini-3.8-flash`, `gemini-3.7-flash`, `gemini-3.6-flash` | `GEMINI_CHAT_MODELS` |
| Sugerir motorizaciones | `gemini-3.5-flash`, `gemini-3-flash-preview`, `gemini-3.5-flash-lite`, `gemini-3.1-flash-lite`, `gemini-3.8-flash`, `gemini-3.7-flash`, `gemini-3.6-flash` | `GEMINI_ENGINES_MODELS` |
| Plan PRO (futuro) | `gemini-3.8-flash`, `gemini-3.7-flash`, `gemini-3.6-flash` | `GEMINI_PRO_MODELS` |

**A tener en cuenta con la capa gratuita de Gemini:**

- Los límites (peticiones por minuto y por día) son **por proyecto de Google y modelo, compartidos por todos tus
  usuarios**. En octubre de 2026 eran de unas **20 peticiones al día por cada modelo Flash** y unas **500 para
  `gemini-3.5-flash-lite`**; consulta los tuyos en <https://aistudio.google.com/rate-limit>. Si se superan en todos los
  modelos, la app muestra "La IA está saturada, inténtalo en unos segundos" y no descuenta el mensaje al usuario. Si
  se te queda corto, activa la facturación del proyecto (los modelos Flash cuestan céntimos por conversación).
- La disponibilidad de cada modelo cambia a lo largo del día (errores 503 "high demand" o 429 sin cuota). Cuando un
  modelo falla, la app lo deja **2 minutos al final de la lista** y responde con el siguiente, sin reintentos que hagan
  esperar al usuario. Un modelo que Google ha retirado (error 404) también se salta, y el log pide quitarlo de la
  variable. Pasados 2 minutos desde la pregunta no se prueba ningún modelo más. Medido el 1 de octubre de 2026 con la misma pregunta: con el orden anterior (`gemini-3.6-flash`
  primero, sin cuota, y `3.7`/`3.8` saturados) la respuesta empezaba a los 16 s; con `gemini-3.5-flash-lite` primero y
  razonamiento mínimo, en 1 s (4 s en total).
- Uso de los datos: fuera de Europa, en la capa gratuita Google puede usar las consultas para mejorar sus productos.
  Pero **si estás en el Espacio Económico Europeo, Suiza o Reino Unido, se aplican las condiciones de la capa de pago
  también a la gratuita** (Google no las usa para eso). Aun así, la política de privacidad debe decir que las preguntas
  se envían a Google Gemini para generar la respuesta.
- Las condiciones de la API de Gemini exigen tener **18 años** y que la app no esté dirigida a menores de 18.
  Fuente: <https://ai.google.dev/gemini-api/terms>.

## Configurar el login con Google

Todo está en <https://console.cloud.google.com/auth> (**Google Auth Platform**; antes se llamaba "Pantalla de
consentimiento de OAuth"). Elige arriba el proyecto donde creaste el cliente.

1. **Marca (Branding)**:
   - Nombre "MecanicAI", correo de asistencia y correo de contacto del desarrollador.
   - Logotipo: `docs/marca/logo-120.png`.
   - Dominio de la aplicación: página principal `https://mecanicai.org`, política de privacidad
     `https://mecanicai.org/privacidad` y condiciones del servicio `https://mecanicai.org/terminos`.
   - Dominios autorizados: `mecanicai.org`.
2. **Público (Audience)**: tipo *Externo*. Mientras esté en **Prueba**, solo entran las cuentas añadidas como usuarios
   de prueba; pulsa **Publicar aplicación** para que pueda entrar **cualquier cuenta de Google**. Como la app solo pide
   `openid`, `email` y `profile` (ámbitos no sensibles), no hace falta la verificación de Google ni aparece el aviso de
   "app no verificada".
3. **Acceso a datos (Data access)**: solo `openid`, `.../auth/userinfo.email` y `.../auth/userinfo.profile`.
4. **Clientes → tu cliente web**:
   - Orígenes de JavaScript autorizados: `http://localhost:5173` y `https://mecanicai.org`.
   - URI de redirección autorizados (exactos, sin barra final): `http://localhost:5173/login/oauth2/code/google` y
     `https://mecanicai.org/login/oauth2/code/google`.
5. Copia el ID y el secreto en `backend/.env` (local) o en el `.env` del servidor (`GOOGLE_CLIENT_ID`,
   `GOOGLE_CLIENT_SECRET`) y reinicia el backend: el botón "Iniciar con Google" aparece solo.

Los cambios en la consola pueden tardar unos minutos en aplicarse. Si al volver de Google aparece
`redirect_uri_mismatch`, la URI del paso 4 no coincide exactamente con la del navegador.

**Verificación de la marca**: al subir un logotipo, Google revisa la marca antes de mostrarlo (gratis, unos días).
Para pedirla, la web ya debe estar publicada en `https://mecanicai.org` (la portada enlaza a la política de privacidad)
y el dominio verificado en [Search Console](https://search.google.com/search-console) (registro TXT en el DNS). Mientras
tanto, cualquier cuenta de Google puede iniciar sesión igualmente si la app está publicada.

## Avisos por email

Los avisos de caducidad de la ITV y el seguro se envían por **SMTP**: sirve cualquier proveedor (Brevo, Resend,
Amazon SES, Mailgun, Gmail con contraseña de aplicación…). Pon en `backend/.env` (local) o en el `.env` del servidor:

```
MAIL_HOST=smtp-relay.brevo.com
MAIL_PORT=587
MAIL_USERNAME=…
MAIL_PASSWORD=…
MAIL_FROM=MecanicAI <avisos@mecanicai.org>
```

El puerto 587 usa STARTTLS y el 465, TLS directo. El remitente tiene que ser una dirección o un dominio verificado en
tu proveedor (añade sus registros SPF y DKIM en el DNS para que los avisos no acaben en spam). Sin `MAIL_HOST` no se
envía nada: el email se escribe en el log del backend, útil para probarlo en local. La revisión es diaria a las 10:00
(hora de `app.timezone`); los enlaces del email usan `PUBLIC_URL` (en `compose.yaml`, `https://DOMAIN`).

## Cómo funciona

```mermaid
flowchart LR
  U[Móvil / navegador] -->|marca, modelo, año| C[Catálogo JSON]
  U -->|motores de 19 marcas| C
  U -->|motores de otras marcas| E[IA Gemini + caché en BD]
  U -->|pregunta| S[Backend Spring Boot]
  S -->|historial + datos del coche| G[Gemini]
  G -->|respuesta en streaming| S -->|Server-Sent Events| U
  S --- DB[(PostgreSQL)]
```

- **Sesión**: tras el login de Google, el backend crea una cookie `HttpOnly` con un JWT propio (7 días, se renueva
  sola mientras se use la app). Cada inicio de sesión lleva su id (`sid`, se mantiene al renovar): al **cerrar sesión**
  se guarda en `revoked_session` y esa cookie (y las anteriores de la misma sesión) deja de valer aunque no haya
  caducado; en cada petición se comprueba también que la cuenta existe. Protección CSRF: cookie `SameSite=Lax` +
  cabecera obligatoria `X-MecanicAI` en las peticiones que modifican datos.
- **Topes por cuenta** (coches, consultas, reparaciones, cesta): cada alta bloquea la fila del usuario
  (`SELECT … FOR UPDATE`) mientras cuenta, para que varias peticiones a la vez no se pasen del tope.
- **Invitados**: sus coches y consultas se guardan solo en la pestaña del navegador (`sessionStorage`). El límite va
  por cookie anónima (5 al día) y por conexión (20 al día entre todos los invitados de una misma IPv4 o del mismo
  bloque /64 de IPv6, porque cada cliente IPv6 tiene millones de direcciones): otro navegador o una ventana de
  incógnito es un invitado nuevo, pero desde la misma conexión no pasa de 20. Además hay un cupo diario entre todos
  los invitados.
- **Límites**: contadores atómicos en PostgreSQL (`usage_counter`): por día para los mensajes y por semana (con el
  lunes como fecha) para los informes médicos. Si la IA falla, el mensaje no se descuenta (y un contador que vuelve a
  0 se borra). Para los invitados se cuenta primero la conexión y después la cookie, que la elige el cliente: agotado
  el cupo de la conexión no se crean más contadores. El límite por minuto va en memoria (`RateLimiter`), así que vale
  para una sola instancia del backend.
- **Caché de mantenimiento**: los ids de marca y modelo que envía el navegador se comprueban contra el catálogo y a la
  IA le llegan los nombres del catálogo (`CatalogService.canonical`), para que nadie pueda guardar la respuesta de
  otro coche como la de uno conocido. El kilometraje y la matrícula quedan fuera de la clave de caché y de la petición del plan.
- **Prompt del mecánico**: `backend/src/main/java/com/mecanicai/chat/PromptBuilder.java`.
- **Catálogo**: `backend/src/main/resources/catalog/vehicles.json` (formato `"Modelo": "1991-2004,2024-"`); se puede
  ampliar sin tocar código.

### API

| Método | Ruta | Descripción |
| --- | --- | --- |
| GET | `/api/auth/me` | Usuario (o invitado), uso de hoy y opciones disponibles |
| POST | `/api/auth/logout` · DELETE `/api/auth/account` | Cerrar sesión · borrar cuenta y datos |
| GET | `/api/catalog/brands` · `/api/catalog/brands/{marca}/models` | Catálogo |
| GET | `/api/catalog/engines?brand=&model=&year=` | Motorizaciones por modelo y año. [Cobertura y fuentes del catálogo local](docs/catalogo-motores.md). Las demás marcas usan la caché y Gemini. |
| GET/POST | `/api/vehicles` | Listar o crear coches (el alta requiere `currentKm`) |
| DELETE | `/api/vehicles/{id}` | Eliminar un coche |
| POST | `/api/vehicles/import` | Importar coches de invitado, incluidos los antiguos sin lectura |
| PATCH | `/api/vehicles/{id}/kilometers` | Corregir el kilometraje con `{"currentKm":150000}` |
| GET/POST/DELETE | `/api/conversations` | Historial de consultas |
| POST | `/api/conversations/{id}/messages` · `/retry` | Pregunta / reintento (respuesta en streaming SSE) |
| POST | `/api/conversations/import` | Guarda en la cuenta la consulta hecha como invitado |
| POST/DELETE | `/api/conversations/{id}/share` | Crea o renueva el enlace público de la consulta · deja de compartirla |
| GET | `/api/shared/{token}` | Consulta compartida (pública, sin sesión): coche y mensajes. La ficha omite matrícula y kilometraje, aunque los mensajes pueden mencionar estos datos |
| POST | `/api/guest/chat` | Chat de invitado (streaming SSE) |
| GET | `/api/documents` | Documentación de todos los coches (secciones y archivos, sin su contenido) |
| POST · PUT · DELETE | `/api/documents/sections` · `/sections/{id}` | Crear, cambiar (nombre, caducidad y aviso) o borrar una sección |
| POST | `/api/documents/sections/{id}/files` | Subir una foto o PDF (`multipart/form-data`, campo `file`) |
| GET · DELETE | `/api/documents/files/{id}` | Ver o borrar un archivo |

## Tests

```bash
cd backend && ./mvnw test          # catálogo, prompt, respuestas de la IA, cambio de modelo, seguridad
cd frontend && npm run lint && npm run build
```

Lo mismo se comprueba solo en GitHub en cada push a `main` y en cada pull request
(`.github/workflows/ci.yml`). Es solo una comprobación: no despliega nada.

## Despliegue en internet, paso a paso

```
Usuario ──HTTPS──▶ Caddy ──▶ nginx (web + /api) ──▶ backend Spring Boot ──▶ PostgreSQL
                  (certificado                              └──────────────▶ Gemini
                   automático)
```

Todo va en contenedores definidos en `compose.yaml`, y compose se encarga del orden de arranque.

### Qué necesitas

- **Un servidor Linux** con IP pública y al menos 2 GB de RAM (mejor 4 GB: Java, PostgreSQL y la compilación de las
  imágenes), en una región de la Unión Europea (así lo dice la política de privacidad). Opciones en octubre de 2026:
  gratis, una máquina Ampere A1 de la capa *Always Free* de Oracle Cloud; de pago, un VPS de OVHcloud, Contabo o
  Hetzner (unos 5-7 €/mes más IVA; los precios han subido varias veces en 2026, compruébalos al contratar).
- **Un dominio** (unos 10 €/año). Google solo permite el login en producción con un dominio real y HTTPS.
- Tu **API key de Gemini** y, para el login, las credenciales OAuth de Google.

### Paso 1 · Preparar el servidor

Crea el servidor con Ubuntu 24.04 y abre los puertos 22, 80 y 443 en el firewall del proveedor.

En **Oracle Cloud**: crea la instancia en tu región de origen con la forma `VM.Standard.A1.Flex` (Arm), imagen
*Canonical Ubuntu 24.04* y 2 OCPU / 8 GB. Oracle puede recuperar las máquinas gratuitas que pasan 7 días casi sin uso
(menos del 20 % de CPU, red y memoria): con 8 GB la app supera ese 20 % de memoria; pasar la cuenta a *Pay As You Go*
(sigue siendo gratis dentro de los límites; pon una alerta de presupuesto de 1 €) también ayuda. Los puertos 80 y 443
se abren en *Networking → Virtual Cloud Networks → tu VCN → Security Lists → Add Ingress Rules* (origen `0.0.0.0/0`).

Después:

```bash
ssh root@IP-DEL-SERVIDOR
curl -fsSL https://get.docker.com | sh      # instala Docker y Docker Compose
```

### Paso 2 · Apuntar el dominio al servidor

En el panel de tu dominio crea dos registros DNS **tipo A** con la IP del servidor: `@` (es decir, `mecanicai.org`) y
`www` (Caddy redirige `www.mecanicai.org` → `mecanicai.org`). **En Cloudflare**, pon el estado del proxy en
**Solo DNS** (nube gris): con la nube naranja, Caddy no puede sacar el certificado HTTPS de forma sencilla y el
backend vería las IPs de Cloudflare en lugar de las de los visitantes. Borra los registros A/AAAA o "parking" que trajera el
dominio y **no crees registros AAAA** (IPv6) salvo que configures IPv6 en Docker: sin eso, las visitas por IPv6
llegarían al backend todas con la misma IP interna y compartirían el límite diario de invitados.

¿Tienes más dominios (p. ej. `mecanicai.es`)? Crea en ellos los mismos registros A (`@` y `www`) y ponlos en
`REDIRECT_DOMAINS` del `.env` (paso 4): Caddy saca su certificado y los redirige a `mecanicai.org`. No toques sus
registros MX si usas el correo de ese dominio.

Comprueba con `dig +short mecanicai.org` (o `ping mecanicai.org`) que ya devuelve la IP del servidor **antes del
paso 5**: Caddy lo necesita para conseguir el certificado HTTPS.

### Paso 3 · Subir el código

Lo más cómodo es un repositorio privado de GitHub (el `.gitignore` ya excluye los `.env` con las claves):

```bash
git clone https://github.com/haytam-25/MECANIC_AI.git /opt/mecanicai && cd /opt/mecanicai/MecanicAI
```

El repositorio tiene la app dentro de la carpeta `MecanicAI/`: todos los comandos de los pasos siguientes se ejecutan
en `/opt/mecanicai/MecanicAI` (ahí están `compose.yaml`, `.env` y `backups/`). Si el repositorio es privado, GitHub
pedirá usuario y un *token* de acceso personal (no la contraseña) o una *deploy key* SSH.

O cópialo desde tu PC:
`rsync -av --exclude node_modules --exclude target --exclude .env --exclude backups MecanicAI/ root@IP-DEL-SERVIDOR:/opt/mecanicai/MecanicAI/`

### Paso 4 · Configurar las claves

```bash
cp .env.example .env
nano .env
```

Rellena `DOMAIN` (`mecanicai.org`, sin `https://` ni `www`), `GEMINI_API_KEY`, `JWT_SECRET` (`openssl rand -base64 48`), `DB_PASSWORD`
(`openssl rand -base64 24`) y, para el login, `GOOGLE_CLIENT_ID` y `GOOGLE_CLIENT_SECRET`. Para los avisos de la ITV y
el seguro, rellena también las variables `MAIL_*` (ver [Avisos por email](#avisos-por-email)).

### Paso 5 · Arrancar

```bash
docker compose up -d --build
```

La primera vez tarda unos minutos (compila el backend y el frontend). Compose arranca los servicios en este orden:

1. **db**: PostgreSQL; espera a que esté lista para aceptar conexiones.
2. **backend**: Spring Boot; al arrancar crea o actualiza las tablas automáticamente (Flyway).
3. **backup**: copia de seguridad diaria de la base de datos en `backups/`.
4. **frontend**: nginx con la web; reenvía `/api` al backend.
5. **caddy**: consigue el certificado HTTPS y publica la web en los puertos 80 y 443.

### Paso 6 · Comprobar

```bash
docker compose ps                 # los 5 servicios en marcha ("Up")
docker compose logs -f backend    # debe aparecer "Started MecanicAiApplication"
docker compose logs caddy         # debe aparecer "certificate obtained successfully"
```

Abre `https://mecanicai.org` en el móvil, entra como invitado, elige un coche y haz una pregunta. Después comprueba
que el backend ve la **IP real** de cada visitante (el límite de invitados va por IP):

```bash
docker compose exec db psql -U mecanicai -c "SELECT subject, count FROM usage_counter WHERE subject LIKE 'ip:%'"
```

Debe salir la IP pública de tu conexión (la de <https://ifconfig.me>), no una del tipo `172.x.x.x` o `10.x.x.x`.

### Paso 7 · Login con Google en producción

En la consola de Google (ver [Configurar el login con Google](#configurar-el-login-con-google)) añade el origen
`https://mecanicai.org` y la redirección `https://mecanicai.org/login/oauth2/code/google`, y **publica la app**
(Público → Publicar aplicación) para que pueda entrar cualquier cuenta de Google.

### Despliegue del kilometraje en producción (V13)

1. Conserva las imágenes de la versión anterior y el volumen de PostgreSQL. Evita `docker compose down -v`.
   Ejecuta `docker compose exec backup sh /opt/backup/backup.sh`, comprueba el archivo nuevo con
   `gzip -t backups/mecanicai-FECHA.sql.gz` (sustituye el nombre por el real) y guarda una copia fuera del servidor.
   Prueba la restauración en una base aislada antes de desplegar.
2. Anota el recuento de coches y reparaciones con
   `docker compose exec db psql -U mecanicai -d mecanicai -c 'SELECT (SELECT count(*) FROM vehicle), (SELECT count(*) FROM repair)'`.
3. Ejecuta `docker compose up -d --no-deps --build backend`. Comprueba en `docker compose logs backend` que
   Flyway aplicó V13 y arrancó el servicio. La migración solo añade la columna `vehicle.current_km`, que admite valores nulos.
   Repite el recuento y comprueba que un coche antiguo conserva su historial.
4. Ejecuta `docker compose up -d --no-deps --build frontend`. Recarga las pestañas abiertas antes de dar de alta
   coches, ya que el formulario anterior no envía los kilómetros. Comprueba el alta y una reparación antigua.
5. Si hay que volver atrás, conserva la columna y el registro de Flyway. Prueba la versión anterior sobre una
   copia migrada antes de arrancarla. Si rechaza V13, despliega una corrección compatible con esa migración.

### Mantenimiento

| Tarea | Comando |
| --- | --- |
| Actualizar tras cambiar el código | `git pull && docker compose up -d --build` |
| Ver errores | `docker compose logs -f backend` |
| Copia de seguridad ahora mismo | `docker compose exec backup sh /opt/backup/backup.sh` |
| Ver las copias | `ls -lh backups/` y `docker compose logs backup` |
| Restaurar una copia | `gunzip -c backups/mecanicai-FECHA.sql.gz \| docker compose exec -T db psql -q -U mecanicai mecanicai` |
| Parar todo (los datos se conservan) | `docker compose down` (con `down -v` se **borrarían** los datos) |

**Copias de seguridad automáticas**: el servicio `backup` de `compose.yaml` hace cada día a las 04:00 (hora de
España) una copia comprimida de la base de datos en la carpeta `backups/` del servidor y borra las de más de 14 días
(es lo que dice la política de privacidad sobre los datos borrados; se cambia con `BACKUP_KEEP_DAYS` en `.env`). Si
pg_dump falla, no se deja una copia a medias y el error sale en `docker compose logs backup`. Los scripts están en
`backup/`.

Las copias llevan todos los datos personales (también los documentos), así que **solo las puede leer root** (permisos
600): si en el servidor no entras como root, antepón `sudo` a los comandos que las leen (restaurar, copiarlas). Las
hechas antes de este cambio se cierran igual con `sudo chmod 600 backups/*.sql.gz`.

**Copia fuera del servidor**: las copias están en el mismo disco que la base de datos; si se pierde el servidor, se
pierden con él. Guarda otra copia **cifrada** en otro sitio, por ejemplo con [rclone](https://rclone.org) en el
almacenamiento de otro proveedor (Hetzner Storage Box, Backblaze B2…) con un remoto `crypt` encima, cuya contraseña
guardes fuera del servidor:

```bash
sudo rclone config   # una vez: el remoto del proveedor y, encima, uno de tipo "crypt" (aquí, copias-cifradas)
sudo crontab -e      # y añade esta línea (a las 04:30, después de la copia de las 04:00):
30 4 * * * rclone copy /opt/mecanicai/MecanicAI/backups/ copias-cifradas:mecanicai --include 'mecanicai-*.sql.gz' && rclone delete --min-age 14d copias-cifradas:mecanicai
```

El `rclone delete` borra allí las de más de 14 días, que es lo que promete la política de privacidad. Ese proveedor
pasa a ser un encargado del tratamiento: añádelo en la sección 5 de `frontend/public/privacidad.html`. Si prefieres
bajarlas a tu ordenador, usa `rsync -av --delete root@IP-DEL-SERVIDOR:/opt/mecanicai/MecanicAI/backups/
~/copias-mecanicai/` (con `--delete` tu copia también se queda en 14 días).

**Prueba de restauración** (de vez en cuando, sin tocar la base de datos real): restaura la última copia en un
PostgreSQL de usar y tirar y comprueba que están las cuentas.

```bash
docker run -d --name prueba-copia -e POSTGRES_USER=mecanicai -e POSTGRES_DB=mecanicai -e POSTGRES_PASSWORD=prueba docker.io/library/postgres:17-alpine
sleep 10   # a que arranque
sudo gunzip -c "$(ls -t backups/mecanicai-*.sql.gz | head -1)" | docker exec -i prueba-copia psql -q -v ON_ERROR_STOP=1 -U mecanicai mecanicai
docker exec prueba-copia psql -U mecanicai -c "SELECT count(*) AS cuentas FROM app_user"
docker rm -f prueba-copia
```

Al restaurar una copia de verdad se sustituye todo lo que haya en la base de datos (`--clean`): para recuperar una
cuenta concreta, restáurala primero en una base de datos de prueba como la de arriba.
`DB_PASSWORD` solo se aplica al crear la base de datos la primera vez: si la cambias después en `.env`, el backend
no podrá conectar.

**¿Podman en lugar de Docker?** Funciona con `podman-compose` (probado con la versión 1.6), pero en el servidor es
más sencillo Docker. Si usas podman **sin root**, el contenedor de Caddy no ve la IP real de los visitantes (todos
llegan con la misma IP interna y compartirían el límite de 20 mensajes de invitado al día): ejecútalo como root
(`sudo podman-compose ...`) y haz la comprobación de IP del paso 6. Al actualizar usa
`podman-compose up -d --build --force-recreate`, porque podman-compose no recrea solo los contenedores que cambian.

## Próximos pasos (hoja de ruta)

- **Suscripción PRO con Stripe**: el modelo de datos ya tiene `plan` (FREE/PRO) y cada plan su modelo y su límite en
  `app.plans`. Hoy se puede probar a mano: `UPDATE app_user SET plan = 'PRO' WHERE email = '...';`
- **IA más potente para PRO (p. ej. GPT)**: implementar `AiClient` con el SDK de OpenAI y elegir el proveedor según el
  plan; el resto de la app no cambia.
- La API `generateContent` de Gemini que se usa está soportada pero Google recomienda su nueva *Interactions API* para
  proyectos nuevos; migrar solo afecta a `GeminiAiClient`.
- Fotos en el chat (testigos del cuadro, piezas): Gemini ya entiende imágenes.
