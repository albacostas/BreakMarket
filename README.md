# BreakMarket

Aplicación web para crear mercados de apuestas entre parejas, comprar posiciones,
programar pedidos condicionales y liquidar los mercados con reparto de ganancias.

- **Backend:** Java 25, Spring Boot, Spring Security (OAuth2/JWT), JPA, Flyway, PostgreSQL.
- **Frontend:** React + Vite, Auth0, Recharts.
- **Infraestructura:** Docker Compose (PostgreSQL + backend + frontend).

## Requisitos

- Docker y Docker Compose.
- Para ejecución local sin Docker: JDK 25, Node 22+ y PostgreSQL 16.

## Configuración

Crea un `.env` en la raíz con las variables que usa `compose.yaml`:

```env
POSTGRES_USER=postgres
POSTGRES_PASSWORD=admin
POSTGRES_DB=db

AUTH0_ISSUER_URI=https://<tu-dominio>.us.auth0.com/
AUTH0_API_AUDIENCE=https://breakmarket-api/
APP_CORS_ALLOWED_ORIGINS=http://localhost:5173

VITE_AUTH0_DOMAIN=<tu-dominio>.us.auth0.com
VITE_AUTH0_CLIENT_ID=<client-id>
VITE_AUTH0_API_AUDIENCE=https://breakmarket-api/
```

## Ejecución con Docker

```bash
docker compose build
docker compose up
```

- Frontend: http://localhost:5173
- Backend: http://localhost:8080
- Swagger/Scalar: http://localhost:8080/scalar
- PostgreSQL: `localhost:5433`

La base de datos se migra automáticamente con Flyway (`V1` esquema base, `V2` estado
`LOST`, `V3` pedidos). `ddl-auto=validate` impide que Hibernate modifique el esquema.

## Ejecución local

```bash
# Base de datos
docker compose up sql

# Backend (perfil normal: seguridad JWT real)
cd backend && ./gradlew bootRun

# Backend en modo desarrollo (autenticación simulada como ADMIN, solo local)
SPRING_PROFILES_ACTIVE=development ./gradlew bootRun

# Frontend
cd frontend && npm install && npm run dev
```

> El perfil `development` inyecta un usuario ADMIN falso y permite todas las peticiones.
> **No debe usarse en producción**: por defecto la aplicación arranca sin perfil, con
> seguridad JWT real.

## Pruebas y validación

```bash
# Backend: 42 tests (servicios, seguridad y MockMvc)
cd backend && ./gradlew test

# Frontend: build de producción
npm run build --prefix frontend
```

El CI de GitHub Actions ejecuta ambas cosas en cada push y pull request a `main`.

## Flujo funcional

1. **Mercados:** se crean con una pareja y varias opciones; las cuotas se recalculan
   según los pools (`totalPool / pool de la opción`).
2. **Tickets:** compra directa de posiciones. Descuenta monedas en el momento y crea
   una posición `PENDING`.
3. **Pedidos programados:** compra condicional ("cuando la cuota supere/baje de X").
   No gastan monedas hasta que se ejecutan; al ejecutarse generan un ticket.
   Pueden cancelarse mientras estén `PENDING`.
4. **Cierre:** un scheduler cierra los mercados cuya fecha ya pasó y cancela los
   pedidos que seguían pendientes.
5. **Liquidación:** un ADMIN declara la opción ganadora con
   `POST /api/bets/{uuid}/resolve?winningOptionUuid=...`. Se paga a los acertantes
   (`REDEEMED`), se marcan los perdedores (`LOST`) y el mercado queda `CLOSED`.

## Endpoints principales

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/bets` | Listado paginado de mercados |
| POST | `/api/bets` | Crear mercado (ADMIN) |
| GET | `/api/bets/{uuid}` | Detalle de mercado |
| GET | `/api/bets/{uuid}/options` | Opciones y cuotas |
| POST | `/api/bets/{uuid}/tickets` | Comprar posiciones |
| GET | `/api/bets/{uuid}/orders` | Pedidos de un mercado |
| POST | `/api/bets/{uuid}/orders` | Programar pedido (identidad del JWT) |
| DELETE | `/api/bets/{uuid}/orders/{orderUuid}` | Cancelar pedido propio (o ADMIN) |
| POST | `/api/bets/{uuid}/resolve` | Liquidar mercado (ADMIN) |
| GET | `/api/users/{uuid}/tickets` | Tickets de un usuario |
| GET | `/api/users/{uuid}/orders` | Pedidos de un usuario |
| PATCH | `/api/evidence/{uuid}` | Revisar prueba (ADMIN) |
| GET | `/api/auth/me` | Usuario autenticado |

## Estructura

```
backend/   API REST (Spring Boot), migraciones Flyway y tests
frontend/  SPA React (Vite)
compose.yaml
```

Documentación adicional: `ESTRUCTURA-REPOSITORIO.md` y `PLAN-CAMBIOS-API.md`.
