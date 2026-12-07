# BreakMarket — Estructura y descripción del repositorio

> Documento generado a partir del estado actual del repositorio (`git HEAD` ≈ `a2ce182 desactivar modo de desarrollo`).
> Describe **qué hay** y **para qué sirve cada cosa**. No sustituye a `README.md` ni a `AUTHENTICATION.md`.

---

## 1. Visión general

**BreakMarket** es una aplicación web de "mercados de predicción" (estilo Polymarket) sobre relaciones de pareja:
los usuarios crean mercados/apuestas sobre una pareja, apuestan monedas virtuales ("Karma Coins") a opciones,
suben pruebas y un administrador las valida. Los puntos definen un ranking. Ver `ideas` para el diseño funcional.

Arquitectura en **tres piezas** orquestadas con Docker Compose:

```
┌──────────────────────┐        /api/*        ┌──────────────────────┐      JDBC       ┌────────────────┐
│  frontend (React)    │ ───────────────────▶ │  backend (Spring     │ ──────────────▶ │  sql (Postgres)│
│  Vite + Tailwind     │   (proxy nginx/vite) │  Boot + JPA + REST)  │                 │  puerto 5433   │
│  puerto 5173         │                      │  puerto 8080         │                 │                │
└──────────────────────┘                      └──────────┬───────────┘                 └────────────────┘
        │                                                │
        └──────────── Auth0 (SPA, PKCE) ─────────────────┘
              El frontend obtiene un access token JWT;
              el backend lo valida como resource server.
```

- **Frontend**: SPA React (Vite, React Router, Tailwind, Recharts, Auth0 React SDK).
- **Backend**: API REST Spring Boot 4 (Java 25) con Spring Data JPA, seguridad OAuth2 resource server (Auth0) y OpenAPI.
- **Base de datos**: PostgreSQL (contenedor `sql`).
- **Autenticación**: Auth0 SPA con Authorization Code + PKCE; el backend solo valida el JWT (sin sesión ni callback).
- **Despliegue local**: `docker compose build && docker compose up` (ver `README.md`).

Aunque el proyecto tiene plugins de Kotlin en Gradle, **todo el código es Java**.

---

## 2. Árbol del repositorio (nivel relevante)

```
BreakMarket/
├── README.md                     # Instrucciones mínimas de ejecución (docker compose)
├── AUTHENTICATION.md             # Guía detallada de la integración con Auth0 (claims, action, CORS)
├── ideas                         # Documento de diseño funcional del producto (niveles de apuestas, economía…)
├── DiagramaBaseDeDatos.drawio    # Diagrama entidad-relación (editable con draw.io)
├── compose.yaml                  # Docker Compose: servicios sql, backend, frontend
├── .env.example                  # Plantilla de variables de entorno (DB, Auth0, CORS)
├── .gitignore / .gitattributes
├── gradle.properties             # Propiedades de Gradle (no versionado realmente; ver .gitignore)
│
├── backend/                      # API REST (Spring Boot)
│   ├── build.gradle              # Dependencias y build
│   ├── settings.gradle
│   ├── gradlew / gradlew.bat
│   ├── gradle/wrapper/           # Wrapper de Gradle
│   ├── Dockerfile                # Build multi-stage (JDK 25 → JRE 25 Alpine)
│   └── src/
│       ├── main/java/com/albadiego/breakmarket/…
│       ├── main/resources/application.properties
│       └── test/java/…           # Tests de contexto, servicios y seguridad
│
├── frontend/                     # SPA React
│   ├── package.json              # Dependencias y scripts (dev/build/preview)
│   ├── vite.config.js            # Proxy /api, /oauth2, /login → backend :8080
│   ├── tailwind.config.js
│   ├── postcss.config.js
│   ├── index.html
│   ├── nginx.conf                # Config de nginx para producción (proxy /api → backend)
│   ├── Dockerfile                # Build multi-stage (Node 24 → nginx)
│   └── src/…                     # Código fuente React
│
├── build/                        # ⚠️ Artefactos de compilación (clases, informes de tests). NO editar.
├── dist/                         # ⚠️ Build antiguo del frontend (HTML/CSS/JS generados). NO editar.
├── node_modules/                 # ⚠️ Dependencias JS instaladas en la raíz (residuo). NO editar.
├── .gradle/ .idea/ .DS_Store     # Cachés/ajustes locales de herramientas. No forman parte del producto.
└── .git/                         # Metadatos de Git.
```

> **Nota:** `build/`, `dist/`, `node_modules/`, `.gradle/` e `.idea/` son artefactos o configuración local.
> El `.gitignore` excluye `build/`, `dist/`, `node_modules`, `.env`, etc. Si aparecen en el árbol de trabajo es porque
> se generaron localmente; no deben modificarse a mano.

---

## 3. Backend — `backend/`

Aplicación Spring Boot. Paquete raíz: `com.albadiego.breakmarket`.

### 3.1 Configuración de build

- **`build.gradle`**
  - Spring Boot **4.1.1**, Java **25**.
  - Starters: `webmvc`, `validation`, `data-jpa`, `security`, `oauth2-resource-server`, `docker-compose` (dev only).
  - Driver PostgreSQL, Lombok (compile-only), OpenAPI (`springdoc-openapi-starter-webmvc-scalar`).
  - Plugins de Kotlin presentes (dependencias de stdlib) pero el código es Java.
- **`settings.gradle`**: nombre del proyecto Gradle (`BreakMarket`).
- **`Dockerfile`**: compila con `./gradlew bootJar` (JDK 25 Alpine) y ejecuta el JAR con un usuario `spring` no-root en JRE 25 Alpine.

### 3.2 Configuración de la aplicación — `src/main/resources/application.properties`

| Propiedad | Valor / significado |
|---|---|
| `spring.application.name` | `BreakMarket` |
| `spring.jpa.generate-ddl` | `true` (Hibernate genera el esquema) |
| `spring.datasource.*` | PostgreSQL en `localhost:5433/db`, usuario `postgres` |
| `spring.security.oauth2.resourceserver.jwt.issuer-uri` | Issuer de Auth0 (`AUTH0_ISSUER_URI`, con valor por defecto) |
| `…jwt.audiences` | `AUTH0_API_AUDIENCE` (por defecto `https://breakmarket-api/`) |
| `app.cors.allowed-origins` | `APP_CORS_ALLOWED_ORIGINS` (por defecto `http://localhost:5173`) |
| `spring.mvc.problemdetails.enabled` | `true` → errores en formato RFC 9457 Problem Details |
| `spring.profiles.active` | Comentado; existe un perfil `development` con seguridad desactivada |

### 3.3 Capas del backend (por paquete)

#### `BreakMarketApplication.java`
Punto de entrada (`@SpringBootApplication`).

#### `config/` — Configuración transversal
| Clase | Función |
|---|---|
| `SecurityConfig` | Configuración de seguridad **en producción** (`@Profile("!development")`): JWT resource server, `/v3/api-docs/**` y `/scalar/**` públicos, todo lo demás autenticado. |
| `DevelopmentSecurityConfig` | Perfil `development`: permite **todas** las peticiones (`permitAll()`), para trabajar sin Auth0. |
| `CorsConfig` | Registra CORS con los orígenes de `app.cors.allowed-origins`. |
| `OpenApiConfig` | Metadatos/beans de OpenAPI (documentación interactiva en `/scalar`). |
| `SeedInitialData` | `CommandLineRunner` que siembra datos de ejemplo si no hay un usuario `admin`: admin, personas "Ana García"/"Luis Pérez", una pareja, una apuesta `YES_NO` con opciones Sí/No. |

#### `security/`
- `Auth0Claims`: utilidades para extraer y **validar** los claims del JWT de Auth0
  (`sub`, `https://breakmarket-api/email`, `email_verified`, `roles`). Lanza `AccessDeniedException` si faltan.

#### `controller/` — API REST (capa HTTP)
| Controlador | Ruta base | Endpoints principales |
|---|---|---|
| `AuthController` | `/api/auth` | `GET /me` (sincroniza/da el usuario a partir del JWT) |
| `BetController` | `/api/bets` | Listar/filtrar apuestas, `GET/POST /{uuid}`, `PATCH /{uuid}`; opciones (`/{betUuid}/options` CRUD + `PATCH` de cuota); evidencias (`/{betUuid}/evidence` listar/crear); tickets (`/{betUuid}/tickets`, `GET /tickets/{id}`, `PATCH /tickets/{id}/resolve`) |
| `CoupleController` | `/api/couples` | Listar, `GET /{uuid}`, `POST`, `PATCH /{uuid}` (estado) |
| `EvidenceController` | `/api/evidence` | Listar (con filtro `state`), `GET /{uuid}`, `PATCH /{uuid}/review` |
| `PersonController` | `/api/people` | Listar, `GET /{uuid}`, `POST` |
| `UserController` | `/api/users` | Listar, `GET /{uuid}`, `PATCH /{uuid}` |
| `ErrorController` | — | `@RestControllerAdvice`: traduce excepciones a respuestas HTTP (Problem Details / `Map` de errores de validación) |

#### `service/` — Lógica de negocio (transaccional)
| Servicio | Responsabilidad |
|---|---|
| `BetService` | Crear/buscar/filtrar apuestas, validar tipo y opciones, actualizar vía JSON-Patch. |
| `BetOptionService` | CRUD y actualización de cuota de las opciones de una apuesta. |
| `BetTicketService` | Colocar apuestas (valida cantidad, monedas suficientes, apuesta abierta), resolver tickets (pago/estado). |
| `CoupleService` | Alta y actualización de parejas (validaciones de tamaño/existencia). |
| `EvidenceService` | Envío de pruebas y revisión por administrador (estados). |
| `PersonService` | Alta y consulta de personas. |
| `UserService` | Consulta, sincronización de usuario OAuth (email, nombre, username único, rol) y actualización. |
| `PatchUtils` | Aplica parches JSON genéricos sobre entidades DTO. |

#### `repository/`
Interfaces Spring Data JPA, una por entidad: `BetRepository`, `BetOptionRepository`, `BetTicketRepository`,
`CoupleRepository`, `EvidenceRepository`, `PersonRepository`, `UserRepository`.

#### `model/` — Entidades JPA (tablas)
| Entidad | Tabla | Campos clave |
|---|---|---|
| `User` | `users` | `uuid`, `username`, `fullName`, `email`, `coins` (1000 por defecto), `role`; relaciones a tickets, apuestas creadas y evidencias enviadas/revisadas. |
| `Person` | `person` | `uuid`, `fullName`; relaciones como miembro A/B de parejas. |
| `Couple` | `couples` | `uuid`, `status` (`CoupleState`), `startDate`, `endDate`, `personA`, `personB`, lista de apuestas. |
| `Bet` | `bets` | `uuid`, `creator`, `couple`, `type` (`BetType`), `description`, `state` (`BetState`), fechas, opciones, tickets, evidencias. |
| `BetOption` | `bet_options` | `uuid`, `bet`, `description`, `currentRate` (cuota), `totalPool` (bote). |
| `BetTicket` | `bet_tickets` | `uuid`, `user`, `bet`, `option`, `rate`, `quantity`, `state` (`TicketState`), fechas. |
| `Evidence` | `evidences` | `uuid`, `bet`, `author`, `reviewer`, `comment`, fechas, `state` (`EvidenceState`). |

#### `dto/`
Objetos de transferencia. Se separan los de **salida** (`BetDto`, `BetOptionDto`, `BetTicketDto`, `CoupleDto`,
`EvidenceDto`, `PersonDto`, `UserDto`, `UserDetailsDto`) de los de **entrada** (`CreateBetDto`, `CreateBetTicketDto`,
`CreateCoupleDto`, `CreateEvidenceDto`, `CreatePersonDto`).

#### `exceptions/`
~20 excepciones de negocio específicas (p. ej. `BetNotFoundException`, `NotEnoughCoinsException`,
`CoupleAlreadyExistsException`, `InvalidCoupleSizeException`, `UsernameAlreadyUsedException`…), traducidas a HTTP por `ErrorController`.

#### `utils/`
| Subpaquete | Contenido |
|---|---|
| `annotations/` | `ApiErrorStatus`: anotación personalizada para documentar el estado HTTP de cada error. |
| `enums/` | Enumeraciones del dominio: `BetState` (ACTIVE/CLOSED), `BetType` (DATE/PERSON/YES_NO), `CoupleState`, `EvidenceState` (PENDING/VALIDATED/NOT_ACCEPTED), `TicketState` (PENDING/REDEEMED/LOST), `UserRole` (ADMIN/USER); más `ValueOfEnum` + validador para validar enums en requests. |
| `exceptions/` | `JsonPatchFailedException`. |
| `patch/` | Implementación de JSON Patch: `JsonPatch`, `JsonPatchOperation`, `JsonPatchOperationType`, `JsonPatchUtil`, `JsonPatchValidation`. |
| `specifications/` | `Specification` de JPA para filtrado dinámico: `BetSpecification`, `CoupleSpecification`, `EvidenceSpecification`, `PeopleSpecification`, `TicketSpecification`, `UserSpecification`. |

#### `src/test/`
Los tests siguen la misma organización por capas que `src/main/java`:

| Archivo | Contenido |
|---|---|
| `BreakMarketApplicationTests` | Test de carga de contexto de Spring (`@SpringBootTest`). |
| `service/BetTicketServiceAcceptanceTest` | Filtro de tickets por apuesta, economía del ticket (coste = `quantity`, pools y cuotas), identidad tomada del JWT y rechazo de apuestas tras `endDate`. |
| `service/BetServiceAcceptanceTest` | `PATCH /bets/{uuid}` sin destruir relaciones/fechas, liquidación con pago a ganadores y `LOST` a perdedores, y reembolso cuando la opción ganadora no tiene pool. |
| `security/SecurityAcceptanceTest` | `@PreAuthorize` a nivel de método: `USER` no puede ejecutar operaciones de administrador; `ADMIN` sí, con reviewer tomado del JWT. |
| `security/SecurityMockMvcAcceptanceTest` | Seguridad a nivel HTTP con MockMvc: `USER` → `403` y `ADMIN` → `200` en revisión de evidencias, resolución de mercado y resolución de ticket. |

En total, la suite suma 19 tests (1 de contexto, 4 de tickets, 3 de `BetService`, 5 de seguridad de métodos y 6 de seguridad HTTP con MockMvc), todos con servicios simulados y sin persistencia real.

Convención: los tests unitarios de servicios viven en `service/`; los de autorización, en `security/`. Los tests de integración con base de datos deberían ir en un futuro paquete `integration/` para no mezclarlos con pruebas rápidas de Mockito.

---

## 4. Frontend — `frontend/`

SPA React 18+ con Vite. No usa TypeScript.

### 4.1 Configuración
| Archivo | Función |
|---|---|
| `package.json` | Scripts `dev` (Vite en `0.0.0.0`), `build`, `preview`. Dependencias: React, React Router, Axios, Auth0 React, Lucide (iconos), Recharts (gráficas), Tailwind 3.4. |
| `vite.config.js` | Plugin React + **proxy de desarrollo**: `/api`, `/oauth2`, `/login` → `http://127.0.0.1:8080`. |
| `tailwind.config.js` / `postcss.config.js` | Configuración de estilos. |
| `index.html` | Documento raíz de la SPA. |
| `nginx.conf` | En producción: sirve la SPA y hace proxy de `/api/`, `/oauth2/`, `/login/` a `backend:8080`; fallback a `index.html` para las rutas del router. |
| `Dockerfile` | Build con Node 24 (`npm ci && npm run build`) y servido con nginx; recibe `VITE_AUTH0_*` como `ARG` en build. |

### 4.2 Código fuente — `src/`
| Archivo/carpeta | Función |
|---|---|
| `main.jsx` | Punto de entrada: monta `Auth0Provider` (cache en memoria, PKCE, audience) → `BrowserRouter` → `AuthProvider` → `BetSlipProvider` → `App`. Si faltan las variables `VITE_AUTH0_*`, muestra un aviso. |
| `App.jsx` | Layout (`Header`, `DesktopNav`, `BottomNav`, `BetSlip`) y **rutas**: `/` (Feed), `/auth`, `/market/:id`, `/create`, `/portfolio`, `/leaderboard`, `/evidence-review`. |
| `styles.css` | Estilos globales / utilidades Tailwind. |

**`context/`**
- `AuthContext.jsx`: envuelve Auth0; expone usuario, login/logout, estado de carga y registra el proveedor del access token en Axios.
- `BetSlipContext.jsx`: estado global del "cupón de apuestas" (selecciones pendientes del usuario).

**`services/`**
- `api.js`: instancia de Axios (`baseURL = VITE_API_URL || /api`, timeout 2.5 s), interceptor que añade `Authorization: Bearer <token>`.
  Contiene **datos mock** (`mockMarkets`, `mockComments`, `mockActivity`) y agrupaciones de llamadas:
  `marketService`, `evidenceService`, `ticketService`, `betService`, `authService`, `userService`, `personService`, `coupleService`.

**`components/`**
- `Header.jsx`: barra superior (sesión, saldo).
- `SideNav.jsx`: `DesktopNav` + `BottomNav` (navegación responsive).
- `MarketCard.jsx`: tarjeta de mercado en el feed.
- `BetSlip.jsx`: panel de cupón de apuestas.

**`pages/`**
| Página | Ruta | Contenido |
|---|---|---|
| `Feed.jsx` | `/` | Listado de mercados. |
| `MarketDetail.jsx` | `/market/:id` | Detalle de un mercado: opciones, cuotas, historial, apostar. |
| `CreateMarket.jsx` | `/create` | Crear un mercado/apuesta. |
| `Portfolio.jsx` | `/portfolio` | Tickets/apuestas del usuario. |
| `Leaderboard.jsx` | `/leaderboard` | Ranking de usuarios. |
| `EvidenceReview.jsx` | `/evidence-review` | Revisión de pruebas (flujo administrador). |
| `Auth.jsx` | `/auth` | Login/registro vía Auth0. |

---

## 5. Infraestructura y configuración raíz

| Archivo | Función |
|---|---|
| `compose.yaml` | Define 3 servicios: **`sql`** (Postgres, expone `5433:5432`, healthcheck), **`backend`** (build `./backend`, `8080:8080`, variables de DB/Auth0/CORS, espera a `sql` sano) y **`frontend`** (build `./frontend` con args `VITE_AUTH0_*`, `5173:80`). |
| `.env.example` | Plantilla de variables: `VITE_API_URL`, `VITE_USE_MOCKS`, `VITE_AUTH0_DOMAIN/CLIENT_ID/API_AUDIENCE`, `AUTH0_ISSUER_URI`, `AUTH0_API_AUDIENCE`, `APP_CORS_ALLOWED_ORIGINS`, `POSTGRES_USER/PASSWORD/DB`. Copiar a `.env` antes de `docker compose up`. |
| `README.md` | Instrucciones de ejecución (`docker compose build` / `up`). |
| `AUTHENTICATION.md` | Guía de Auth0: configurar SPA (callback/logout/web origins), crear la API, **Action** de Post Login que añade los claims `https://breakmarket-api/*` (email, email_verified, name, nickname, roles) al access token, y rol `ADMIN` para revisores. Explica que el backend valida firma/issuer/audience y que el rol local es una copia sincronizada. |
| `ideas` | Diseño funcional: árbol de predicciones por niveles (ruptura, side quests, infidelidades, combos), economía de "Karma Coins", sistema parimutuel, rankings y lista de funcionalidades. |
| `DiagramaBaseDeDatos.drawio` | Modelo entidad-relación editable. |
| `gradle.properties` | Propiedades de Gradle. |
| `.gitignore` | Ignora `build/`, `dist/`, `node_modules`, `.env*` (salvo `.env.example`), `.idea`, etc. |
| `.gitattributes` | Normalización de fin de línea. |

---

## 6. Flujo de una petición típica

1. El usuario abre la SPA (nginx en `:5173` o Vite en dev).
2. `main.jsx` inicializa Auth0; al hacer login se obtiene un **access token** (en memoria).
3. `api.js` adjunta `Authorization: Bearer <token>` a cada llamada a `/api/*`.
4. nginx (o el proxy de Vite) reenvía `/api/*` al **backend** (`:8080`).
5. Spring Security valida el JWT (firma, issuer, audience); `Auth0Claims` extrae email/roles.
6. El controlador delega en el **servicio** (transacción) → **repositorio** (JPA) → **PostgreSQL**.
7. La respuesta se mapea a un **DTO** y se devuelve como JSON; los errores salen como Problem Details.

---

## 7. Puesta en marcha rápida

```bash
cp .env.example .env      # rellenar VITE_AUTH0_CLIENT_ID y credenciales
docker compose build
docker compose up
```

- Frontend: http://localhost:5173
- Backend: http://localhost:8080 (documentación en `/scalar`)
- Postgres: localhost:5433

**Desarrollo sin Auth0:** activar el perfil `development` en el backend
(`spring.profiles.active=development` en `application.properties`) para que `DevelopmentSecurityConfig` permita todas las peticiones.

---

## 8. Convenciones y observaciones

- **Idioma:** documentación y UI en español; nombres de código en inglés.
- **Identificadores:** las entidades usan `UUID` como clave primaria.
- **Errores:** excepciones de dominio + `@RestControllerAdvice` (`ErrorController`) + Problem Details.
- **Paginación/filtrado:** mediante `Specification` de JPA.
- **Actualizaciones parciales:** JSON Patch implementado a mano (`utils/patch`) en lugar de PATCH campo a campo.
- **Autenticación:** el rol de la base de datos es una **copia sincronizada**; la autorización se basa en el claim `roles` verificado de Auth0.
- **Artefactos versionados/localmente presentes** (`build/`, `dist/`, `node_modules/` en la raíz): no editar; son residuos de compilación.
- **Deuda técnica visible:** `dist/` y `node_modules/` en la raíz no pertenecen al proyecto actual; plugins de Kotlin sin código Kotlin; el `README.md` es mínimo.
