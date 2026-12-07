# Plan de corrección de la API — BreakMarket

> **Para un agente que vaya a modificar el código.** Lee este documento completo antes de tocar nada.
> El objetivo es que la API quede **coherente y funcional**, priorizando los flujos que hoy están rotos o a medias:
> apostar, calcular cuotas, cerrar un mercado, pagar ganancias y proteger las operaciones de administrador.
> El detalle descriptivo del repositorio está en `ESTRUCTURA-REPOSITORIO.md`.

> **Estado actual (6 de diciembre de 2026 · HEAD `e4f4829`):** P0, P1 y P2 cerrados en lo
> esencial. 42 tests en verde contra PostgreSQL real; build del frontend correcto.
> Liquidación manual disponible como `POST /bets/{uuid}/resolve` (ADMIN); pedidos
> condicionales completos en backend y frontend; identidad de tickets/pedidos tomada
> del JWT; Flyway con `V1`–`V3` y `ddl-auto=validate`; perfil `development`
> desactivado por defecto. La rama `main` está **un commit por delante de
> `origin/main` y sin push**. El detalle de lo que falta está en
> «Estado de ejecución».

---

## 0. TL;DR — las 6 correcciones imprescindibles

1. **Filtrar tickets por apuesta** (`TicketSpecification` + `BetTicketService.findByBet`).
2. **No recrear la entidad en `updateBet`** (guardar la entidad cargada, no un `Bet` nuevo).
3. **Coste = fichas apostadas** y **cuota = totalPool / pool de la opción** (`BetTicketService.create`).
4. **Liquidar mercado** con `POST /api/bets/{uuid}/resolve?winningOptionUuid=...` y pagar a los ganadores (`BetService.resolveBet`).
5. **Añadir `TicketState.LOST`** y usarlo para los perdedores.
6. **`@PreAuthorize("hasRole('ADMIN')")`** en revisión/resolución y **tomar las identidades del JWT**, no del body.

Con eso, más los ajustes de fecha y el `BetSlip` del frontend, la API queda funcional. El resto del documento detalla cada cambio.

---

## Estado de ejecución (6 de diciembre de 2026)

**P0, P1 y P2 completados en lo esencial.** HEAD `e4f4829` en `main` (un commit por delante
de `origin/main`, sin push). Los tests se ejecutan contra el PostgreSQL de desarrollo en
`localhost:5433`; los tests de servicios usan Mockito y los de seguridad, MockMvc.

| Comprobación | Resultado |
|---|---|
| `sh gradlew clean test --no-daemon` (backend) | **42 tests, 0 fallos, 0 errores** |
| Arranque de contexto sin perfil `development` (seguridad JWT real) | correcto |
| `npm run build --prefix frontend` | `✓ built` (2598 módulos) |
| `git diff --check` | limpio |

| Bloque | Estado | Evidencia / nota |
|---|---|---|
| P0-1 · Filtro de tickets por apuesta | ✅ HECHO | `TicketSpecification.ticketBetUuidEquals` + `findByBet` combinan apuesta, usuario, opción y fecha. Test unitario sobre la `Specification`. |
| P0-2 · `updateBet` conserva entidad | ✅ HECHO | Mutación de la entidad cargada; valida `ACTIVE → CLOSED`. Test: `save` recibe el mismo objeto con creator/couple/fechas/opciones. |
| P0-3 · Economía y cuotas | ✅ HECHO | Coste = `quantity`; pools semilla = 1; cuotas = `totalPool / pool` con `BigDecimal` escala 4; guardia de opciones vacías; seed coherente. Test de coste, pools y cuotas. |
| P0-4 · Liquidación de mercado | ✅ HECHO | `TicketState.PENDING/REDEEMED/LOST`, `BetService.resolveBet`, `POST /bets/{uuid}/resolve?winningOptionUuid=...` con `@PreAuthorize("hasRole('ADMIN')")`. Test de pago a ganador, `LOST` y cierre; tests HTTP de `USER` → 403 y `ADMIN` → 200. |
| P0-5 · Autorización e identidad JWT | ✅ HECHO | `UserService.currentUser(Jwt)`; identidades del JWT en tickets, pedidos y revisión; `@PreAuthorize` en mutaciones sensibles; cancelación de pedidos solo dueño o ADMIN; perfil `development` con JWT falso, desactivado por defecto. |
| P1-1 · Validar fechas y estados | ✅ HECHO | `@NotNull @Future` en `endDate`, rechazo de tickets/pedidos vencidos o cerrados, `review` normaliza estado, parejas con miembros distintos. |
| P1-2 · `findAllOpenBets` | ✅ HECHO | Usa `BetState.ACTIVE.name()`. |
| P1-3 · DTOs de respuesta | ✅ HECHO | `BetTicketDto.resolvedDate`; `EvidenceDto.reviewerUuid` y `reviewedDate`; `BetOrderDto`; `PublicUserDto` sin email. |
| P1-4 · Frontend mínimo | ✅ HECHO | `BetSlip`: coste = fichas, retorno = fichas × cuota, `maxAmount = floor(balance)`; `Portfolio`: `LOST` = resuelta con retorno 0; `CreateMarket`: exige fecha futura. |
| Pedidos condicionales (`BetOrder`) | ✅ HECHO | Entidad + `bet_order` (`V3`), `BetOrderService`, endpoints GET/POST/DELETE bajo `/bets/{betUuid}/orders`, listener que ejecuta/cancela pedidos, `GET /users/{uuid}/orders`. UI completa en `MarketDetail` (alta/listado/cancelación) y pestaña «Pedidos» en `Portfolio`. |
| P2-1 · Cierre automático | ✅ HECHO | `BetClosingScheduler` (`@Scheduled` cada 60 s) cierra mercados vencidos y cancela pedidos pendientes. |
| P2-2 · Concurrencia | ✅ HECHO | `findByIdForUpdate` con `@Lock(PESSIMISTIC_WRITE)` en `UserRepository` y `BetRepository`; `BetOptionRepository.findByIdForUpdate`; `create` y `buyPosition` transaccionales sobre entidades gestionadas. |
| P2-3 · Paginación | ✅ HECHO | `GET /api/bets` devuelve `Page<BetDto>` con `Pageable` (20 por defecto, orden por `startDate`). |
| P2-4 · Tickets/pedidos por usuario | ✅ HECHO | `GET /api/users/{uuid}/tickets` y `GET /api/users/{uuid}/orders` (dueño o ADMIN). |
| P2-5 · Privacidad | ✅ HECHO | `GET /api/users/{uuid}` devuelve `PublicUserDto` sin email; el detalle completo queda para ADMIN. |
| P2-6 · Migraciones | ✅ HECHO | Flyway `V1__init`, `V2__ticket_state_lost`, `V3__bet_order`; `ddl-auto=validate`; historial validado sobre BD existente y BD vacía. |
| P2-7 · Tests | ⚠️ PARCIAL | 42 tests (1 contexto, 3 seguridad de métodos, 17 MockMvc, 11 pedidos, 6 `BetService`, 4 tickets). Cubren servicios y seguridad; **no** hay Testcontainers ni tests de frontend. |
| CI | ✅ HECHO | `.github/workflows/ci.yml`: backend con PostgreSQL 16 + Java 25 y build del frontend en push/PR a `main`. **No se ha ejecutado aún en GitHub** (solo validación local). |
| README y documentación | ✅ HECHO | `README.md` reescrito (configuración, Docker, local, tests, flujo y endpoints); `ESTRUCTURA-REPOSITORIO.md` y `PLAN-CAMBIOS-API.md` versionados (salieron del `.gitignore`). |

**Qué queda pendiente (real, no bloqueante)**

- **Push**: `main` está un commit por delante de `origin/main`; falta `git push origin main` cuando se autorice.
- **Liquidación desde la UI**: existe el endpoint ADMIN, pero `MarketDetail` no muestra botón para declarar la opción ganadora; hoy se hace desde Scalar/HTTP.
- **Tests de integración**: no hay Testcontainers ni pruebas de persistencia reales de servicios; el contexto de Spring sí arranca contra el PostgreSQL local. Tampoco hay tests unitarios/E2E del frontend.
- **Identidad heredada en DTOs**: `CreateBetOrderDto.userUUID` sigue siendo `@NotNull` aunque el backend lo ignora (la identidad sale del JWT). `CreateBetTicketDto.userUUID` ya es opcional y está documentado como ignorado.
- **Validación de `targetRate`**: usa `@Min(0)` con mensaje «mayor que 0»; debería ser `@DecimalMin("0.01")` para alinear mensaje y comportamiento.
- **TODOs menores**: documentación de fechas en `BetDto`/`BetOrderDto` y filtro de fecha pendiente en `CoupleService`.
- **Prueba manual con Auth0 real**: no se ha hecho un smoke test end-to-end con un tenant real; la suite usa JWT simulado.
- **Caché de Gradle**: dentro de OneDrive se corrompe. Usar `sh gradlew test --no-daemon --project-cache-dir /private/var/folders/nl/3f510p1x5d178jh336k7sz240000gn/T/opencode/breakmarket-gradle-cache` o ejecutar desde una copia temporal fuera de OneDrive. El wrapper no es ejecutable directamente: usar `sh gradlew`.

---

## 1. Resumen del repositorio (orientación rápida)

```
backend/                      API REST — Spring Boot 4, Java 25, JPA, Postgres
└── src/main/java/com/albadiego/breakmarket/
    ├── controller/           Endpoints REST (/api/bets, /api/couples, /api/evidence, /api/people, /api/users, /api/auth)
    ├── service/              Lógica de negocio y transacciones  ← AQUÍ ESTÁ EL 80% DE LOS CAMBIOS
    ├── repository/           Spring Data JPA
    ├── model/                Entidades (User, Person, Couple, Bet, BetOption, BetTicket, Evidence)
    ├── dto/                  Records de entrada (CreateXxxDto) y salida (XxxDto)
    ├── exceptions/           Excepciones de dominio
    ├── config/               SecurityConfig, CorsConfig, OpenApiConfig, SeedInitialData
    ├── security/Auth0Claims  Lectura/validación de claims del JWT
    └── utils/                enums, JSON Patch, Specifications

frontend/                     SPA React + Vite + Auth0 (consume /api)
compose.yaml                  Postgres + backend + frontend
```

**Flujo de una petición:** React → `Authorization: Bearer <JWT Auth0>` → nginx/Vite proxy → Spring Security valida el JWT →
`Controller` → `Service` (transacción) → `Repository` → Postgres → DTO JSON.

**Modelo mental del negocio:**
`Person` ↔ `Couple` → `Bet` (mercado) → `BetOption` (resultados posibles, con `totalPool` y `currentRate`) →
`BetTicket` (apuesta de un `User` a una `BetOption`, con `quantity` y `rate`) + `Evidence` (pruebas, revisadas por un admin).

**No tocar:** `build/`, `dist/`, `node_modules/`, `.gradle/`, `.idea/`, `.env`. Son artefactos o configuración local.

---

## 2. Punto de partida y objetivo

> Esta sección describe **el estado original que motivó el plan** (diciembre de 2026,
> antes de los cambios). Todo lo listado como «roto o incompleto» se ha corregido; el
> estado real y las limitaciones que quedan están en «Estado de ejecución».

**Ya funciona:** login Auth0, `/auth/me`, CRUD de personas/parejas, crear/listar apuestas y opciones, crear tickets,
enviar/revisar pruebas, errores Problem Details, frontend con feed/detalle/crear/portfolio/revisión.

**Roto o incompleto en el punto de partida (ya corregido):**
1. `GET /bets/{uuid}/tickets` devuelve tickets de **todas** las apuestas.
2. `PATCH /bets/{uuid}` puede **anular relaciones** de la apuesta (bug de guardado).
3. Las cuotas se calculan como proporción (<1) y se usan como multiplicador de coste → economía incorrecta.
4. `PATCH /bets/tickets/{uuid}/resolve` **no liquida nada** (siempre deja `PENDING`, no paga).
5. No existe flujo de **cierre/liquidación de un mercado** ni pago de ganancias.
6. No hay **autorización real por rol** en el backend; cualquier usuario autenticado puede revisar pruebas o resolver.
7. Las identidades (`creatorUuid`, `userUUID`, `authorUUID`, `reviewerUuid`) se aceptan del cliente → suplantación.
8. No se valida que un ticket se compre antes de `endDate`.
9. `TicketState` no tiene estado de derrota; los tickets perdedores se quedan `PENDING` para siempre.

**Definición de “terminado”:** ver §5 (pruebas de aceptación). Si esas pruebas pasan, la API es correcta para el MVP.

---

## 3. Reglas para el agente

- Haz los cambios **en el orden P0 → P1 → P2**. No empieces por el frontend.
- No cambies nombres de endpoints existentes que el frontend ya usa, salvo lo indicado.
- No añadas columnas nuevas si puedes evitarlo: `TicketState` es `EnumType.STRING`, así que **añadir un valor al enum no requiere migración**.
- Ejecuta `./gradlew test` (dentro de `backend/`) al terminar cada bloque.
- Mantén el estilo existente: constructor con Lombok (`@RequiredArgsConstructor` / `@AllArgsConstructor`), DTOs como `record`, excepciones de dominio.
- Si algo no está claro, **no inventes un modelo nuevo**: sigue la solución descrita aquí.

---

## 4. Cambios por prioridad

### P0-1 · Filtrar los tickets por apuesta (bug crítico)

**Dónde**
- `backend/src/main/java/com/albadiego/breakmarket/utils/specifications/TicketSpecification.java`
- `backend/src/main/java/com/albadiego/breakmarket/service/BetTicketService.java` → método `findByBet(...)`

**Qué hacer**
1. Añade a `TicketSpecification`:
   ```java
   public static Specification<BetTicket> ticketBetUuidEquals(UUID betUuid) {
       return (root, query, builder) -> betUuid == null
               ? builder.conjunction()
               : builder.equal(root.get("bet").get("uuid"), betUuid);
   }

   public static Specification<BetTicket> ticketCreatedDateAfterOrEqual(LocalDate date) {
       return (root, query, builder) -> date == null
               ? builder.conjunction()
               : builder.greaterThanOrEqualTo(root.get("createdDate"), date.atStartOfDay(ZoneOffset.UTC).toInstant());
   }
   ```
2. En `findByBet`, construye la especificación incluyendo **el bet** y la fecha (hoy hay un `// TODO`):
   ```java
   Specification<BetTicket> specification = Specification
           .where(TicketSpecification.ticketBetUuidEquals(betUuid))
           .and(TicketSpecification.ticketUserUuidEquals(authorID))
           .and(TicketSpecification.ticketOptionTypeEquals(option))
           .and(TicketSpecification.ticketCreatedDateAfterOrEqual(date));
   ```

**Por qué:** hoy `ticketRepository.findAll(specification)` no filtra por apuesta y el chart/portfolio reciben tickets ajenos.
**Verificar:** crear 2 apuestas con tickets; `GET /api/bets/{bet1}/tickets` solo devuelve los de `bet1`.

---

### P0-2 · Arreglar `updateBet` (no debe recrear la entidad)

**Dónde:** `backend/src/main/java/com/albadiego/breakmarket/service/BetService.java` → `updateBet(...)`

**Qué hacer**
- Elimina el bloque final:
  ```java
  Bet updated = mapper.convertValue(patched, Bet.class);
  Bet saved = betRepository.save(updated);
  ```
- Deja solo la mutación sobre la entidad cargada y guarda **esa**:
  ```java
  bet.setDescription(updatedDto.description());
  bet.setState(updatedDto.state());
  return toDto(betRepository.save(bet));
  ```
- Valida la transición: solo permitir `ACTIVE → CLOSED` (no reabrir). Si el estado pedido no cambia, aceptar igualmente.

**Por qué:** `convertValue(..., Bet.class)` crea un `Bet` nuevo sin `creator`, `couple` ni fechas y `save` lo fusiona por UUID, sobrescribiendo relaciones con `null`.
**Verificar:** `PATCH /api/bets/{uuid}` con `[{"op":"replace","path":"/description","value":"..."}]`; después `GET` debe conservar pareja, creador y fechas.

---

### P0-3 · Corregir la economía y las cuotas (parimutuel simple)

**Dónde**
- `service/BetService.java` → `createBet(...)` (inicialización de opciones)
- `service/BetTicketService.java` → `create(...)` (compra de ticket)
- `service/BetOptionService.java` → `create(...)` (guardia)

**Modelo que se debe implementar (sencillo y solvente):**
- `quantity` = **monedas apostadas** (el coste).
- `totalPool` = monedas acumuladas en cada opción (se inicializa a `1` por opción como liquidez semilla).
- `currentRate` = **cuota decimal** (`≥ 1`): `rate_i = totalPool / pool_i`.
- La probabilidad implícita es `pool_i / totalPool` (suma 1).
- El pago se calcula **al liquidar el mercado** con la cuota final de la opción ganadora (no al comprar). Así el sistema siempre es solvente.

**Qué hacer**

1. En `BetService.createBet`, al crear opciones cambia la cuota inicial:
   - `DATE` y `PERSON`: `betOption.setCurrentRate(BigDecimal.valueOf(numberOfOptions));`
   - `YES_NO`: `BigDecimal.valueOf(2)` en ambas.
   - Si `numberOfOptions == 0` → lanza `BetOptionsNotSpecifiedException` (evita división por cero).
   - Mantén `totalPool = 1`.

2. En `BetTicketService.create`:
   - Sustituye el cálculo del coste:
     ```java
     BigDecimal totalAmount = BigDecimal.valueOf(quantity); // coste = monedas apostadas
     ```
   - Mantén la resta de monedas y la creación del ticket, pero guarda `rate` como la cuota **en el momento de la compra** solo para mostrar (se recalculará al liquidar):
     ```java
     ticket.setRate(selectedOption.getCurrentRate().floatValue());
     ```
   - Actualiza pools y recalcula cuotas con `BigDecimal` (nunca `double`):
     ```java
     selectedOption.setTotalPool(selectedOption.getTotalPool() + quantity);
     int total = bet.getBetOptions().stream().map(BetOption::getTotalPool).reduce(0, Integer::sum);
     for (BetOption opt : bet.getBetOptions()) {
         BigDecimal rate = opt.getTotalPool() <= 0
                 ? BigDecimal.valueOf(total)
                 : BigDecimal.valueOf(total)
                     .divide(BigDecimal.valueOf(opt.getTotalPool()), 4, RoundingMode.HALF_UP);
         opt.setCurrentRate(rate.max(BigDecimal.ONE));
     }
     ```
   - **No** restes `rate * quantity`.

3. En `BetOptionService.create`, si la apuesta ya tiene tickets, rechaza añadir opciones (`IllegalStateException`) o exige `totalPool >= 1`; evita `pool = 0` porque rompe `total/pool`.

4. Actualiza `config/SeedInitialData.java`: la apuesta de ejemplo crea opciones con `totalPool = 0` y cuotas `1.80/2.20`, incoherente con el nuevo cálculo. Déjalas con `totalPool = 1` y `currentRate = 2.0` (o elimina el seed si no se usa).

**Por qué:** con el código actual un ticket cuesta `rate * quantity` (rate < 1) y el pago sería `quantity * rate`, generando pérdidas y cuotas sin sentido.
**Verificar:** con 2 opciones y pools `50/50`, ambas cuotas deben ser `2.0`; tras apostar 100 a la opción A, pools `150/50` y cuotas `1.3333 / 4.0`.
**Nota para el frontend:** el “retorno potencial” que muestra la UI (`quantity * rate`) es **orientativo**; el pago real se fija con la cuota final al liquidar el mercado. No prometas el pago exacto antes de la liquidación.

---

### P0-4 · Implementar la liquidación de un mercado y el pago de ganancias

**Dónde**
- `backend/src/main/java/com/albadiego/breakmarket/utils/enums/TicketState.java`
- `service/BetTicketService.java`
- `service/BetService.java` y `controller/BetController.java`

**Qué hacer**

1. Añade un estado terminal al enum (no requiere migración):
   ```java
   public enum TicketState { PENDING, REDEEMED, LOST }
   ```

2. En `BetService.resolveBet(UUID betUuid, UUID winningOptionUuid)` (nuevo, `@Transactional`):
   - Carga la apuesta (`@Transactional` para que las opciones/tickets estén inicializados).
   - Rechaza si ya está `CLOSED` (idempotencia: devolver la apuesta o lanzar `IllegalStateException`).
   - Valida que `winningOptionUuid` pertenece a `bet.getBetOptions()`; si no, `BetOptionNotFoundException`.
   - Calcula:
     ```java
     int total = bet.getBetOptions().stream().map(BetOption::getTotalPool).reduce(0, Integer::sum);
     int winningPool = winner.getTotalPool();
     BigDecimal finalRate = winningPool <= 0
             ? BigDecimal.ONE
             : BigDecimal.valueOf(total).divide(BigDecimal.valueOf(winningPool), 4, RoundingMode.HALF_UP);
     ```
   - Recorre `bet.getBetTickets()` y para cada ticket `PENDING`:
     - Si `ticket.getOption().getUuid().equals(winningOptionUuid)`:
       ```java
       BigDecimal payout = BigDecimal.valueOf(ticket.getQuantity())
               .multiply(finalRate).setScale(2, RoundingMode.HALF_UP);
       User user = ticket.getUser();
       user.setCoins(user.getCoins().add(payout));
       userRepository.save(user);
       ticket.setRate(finalRate.floatValue());
       ticket.setState(TicketState.REDEEMED);
       ```
     - Si no: `ticket.setState(TicketState.LOST);`
     - En ambos: `ticket.setResolvedDate(Instant.now());`
   - **Caso borde:** si `winningPool == 0` (nadie apostó al ganador), reembolsa a todos: `payout = quantity`, estado `REDEEMED`.
   - Marca `bet.setState(BetState.CLOSED)` y guarda. Añade `BetTicketRepository` al constructor de `BetService` (`UserRepository` ya está) y persiste los usuarios con `userRepository.save(user)`; los tickets se guardan por cascada al guardar la apuesta.

3. Nuevo endpoint en `BetController`:
   ```java
   @PostMapping("/{uuid}/resolve")
   @PreAuthorize("hasRole('ADMIN')")
   public ResponseEntity<BetDto> resolveBet(
           @PathVariable UUID uuid,
           @RequestParam UUID winningOptionUuid) {
       return ResponseEntity.ok().headers(jsonHeaders())
               .body(betService.resolveBet(uuid, winningOptionUuid));
   }
   ```

4. Arregla `BetTicketService.resolve(UUID, String)` (el endpoint actual `PATCH /bets/tickets/{uuid}/resolve`):
   - Normaliza el estado: `state.trim().toUpperCase(Locale.ROOT)`.
   - Acepta solo `REDEEMED` o `LOST`; si no, `IllegalArgumentException`.
   - Solo si el ticket está `PENDING`; si ya está resuelto, devuélvelo sin cambios (idempotente).
   - Si el ticket pasa a `REDEEMED`, paga `quantity * rate` (la cuota guardada) y suma a `User.coins`.
   - Guarda `resolvedDate`.
   - Restringe el endpoint a `@PreAuthorize("hasRole('ADMIN')")` en `BetController`.
   > Nota: el flujo recomendado es `resolveBet` (mercado). Este endpoint queda como corrección manual de admin.

**Por qué:** hoy no se paga nunca y `resolve` ignora el estado.
**Verificar:** crear mercado Sí/No, apostar 100 a “Sí” y 100 a “No”; resolver “Sí” → el usuario de “Sí” recibe `100 * (202/101) ≈ 200` (con pools semilla), el de “No” queda `LOST`, y el saldo total no aumenta más que el pool.

---

### P0-5 · Autorización real y eliminar la suplantación

**Dónde**
- `service/UserService.java`
- `controller/EvidenceController.java`
- `controller/BetController.java`
- `controller/UserController.java`
- `security/Auth0Claims.java` (si hace falta)

**Qué hacer**

1. Añade a `UserService` un método para obtener el usuario del JWT:
   ```java
   public UserDto currentUser(Jwt principal) {
       String email = Auth0Claims.requireVerifiedEmail(principal);
       return userRepository.findByEmailIgnoreCase(email)
               .map(this::toDto)
               .orElseGet(() -> syncOAuthUser(
                       email,
                       principal.getClaimAsString("https://breakmarket-api/name"),
                       principal.getClaimAsString("https://breakmarket-api/nickname"),
                       Auth0Claims.requireRole(principal)));
   }
   ```

2. En los controladores, añade `@AuthenticationPrincipal Jwt principal` y **usa su UUID**, ignorando el que llega del cliente. Inyecta `UserService` donde falte (`BetController`, `EvidenceController`) y obtén el UUID con `userService.currentUser(principal).uuid()`:
   - `EvidenceController.reviewEvidence`: elimina `@RequestParam UUID reviewerUuid`; usa `userService.currentUser(principal).uuid()` como reviewer. Añade `@PreAuthorize("hasRole('ADMIN')")`.
   - `BetController.createBet`: ignora `dto.creatorUuid()`; pasa el UUID del principal a `betService.createBet(dto, creatorUuid)`. Cambia la firma del servicio para recibirlo.
   - `BetController.createBetTicket`: usa el UUID del principal en lugar de `dto.userUUID()` (pasa `userUuid` a `betTicketService.create(betUuid, dto, userUuid)`).
   - `BetController.submitBetEvidence`: usa el UUID del principal como autor (`authorUUID`).
   - `UserController.updateUser`: permite solo si el UUID del path es el del principal **o** el principal es `ADMIN`.
   - `BetController.updateBetOptionRate`, `deleteBetOption`, `updateBet`: `@PreAuthorize("hasRole('ADMIN')")`.

3. Deja de confiar en los campos de identidad del body. Los DTOs pueden conservarlos por compatibilidad con el frontend, pero el backend los **ignora**.

**Por qué:** hay `@EnableMethodSecurity` y roles cargados en `SecurityConfig`, pero **no hay ningún `@PreAuthorize`**; además, hoy se puede actuar como otro usuario enviando su UUID.
**Verificar:** con un token de rol `USER`, `PATCH /api/evidence/{uuid}/review` debe devolver **403**; con `ADMIN`, 200. Crear un ticket enviando `userUUID` de otro usuario debe crear el ticket a nombre del token.

> **Modo `development`:** el perfil desactiva la seguridad y `@AuthenticationPrincipal` será `null`. Si vais a probar sin Auth0, añadid un filtro que inyecte un `JwtAuthenticationToken` falso (email `dev@breakmarket.com`, rol `ADMIN`) o no uséis ese perfil. No mezcléis ambos modos.

---

### P1-1 · Validar fechas y estados

**Dónde:** `dto/CreateBetDto.java`, `service/BetService.java`, `service/BetTicketService.java`, `service/EvidenceService.java`

**Qué hacer**
- `CreateBetDto.endDate`: añade `@NotNull` y `@Future` (o valida en el servicio). Si se permite `null`, rechaza apuestas sin fecha en `createBet`.
- `BetTicketService.create`: antes de cobrar, rechaza si `bet.getEndDate() != null && !bet.getEndDate().isAfter(Instant.now())` con `BetClosedException`.
- `BetTicketService.create`: comprueba también que `bet.getState() == ACTIVE`.
- `EvidenceService.review`: normaliza `state` a mayúsculas antes de `Enum.valueOf` (hoy `"validated"` pasa la validación pero rompe el `valueOf`).
- `CoupleService.insertCouple`: valida que los dos miembros son distintos (`!personA.getUuid().equals(personB.getUuid())`), no solo el tamaño.
- `BetService.createBet`: si `options` está vacío en `DATE`/`PERSON`, lanza `BetOptionsNotSpecifiedException` (evita `numberOfOptions = 0`).

---

### P1-2 · `findAllOpenBets` y estados

**Dónde:** `service/BetService.java` → `findAllOpenBets()`

**Qué hacer:** usa `BetState.ACTIVE.name()` en lugar de `"OPEN"` (el enum no tiene `OPEN`). Si el método no se usa, elimínalo para evitar confusión.

---

### P1-3 · Completar los DTOs de respuesta

**Dónde:** `dto/BetTicketDto.java`, `dto/EvidenceDto.java`, `service/*` (`toDto`)

**Qué hacer (opcional pero recomendado):**
- `BetTicketDto`: añade `Instant resolvedDate` (ya existe en la entidad). Actualiza `BetTicketService.toDto`.
- `EvidenceDto`: añade `UUID reviewerUuid` y `Instant reviewedDate` (ya existen en la entidad) para auditoría.
- No rompe al frontend: los campos extra se ignoran.

---

### P1-4 · Cambios mínimos en el frontend

**Dónde:** `frontend/src/components/BetSlip.jsx`, `frontend/src/pages/Portfolio.jsx`, `frontend/src/pages/MarketDetail.jsx`, `frontend/src/pages/CreateMarket.jsx`, `frontend/src/services/api.js`

**Qué hacer**
- **`BetSlip.jsx` (obligatorio con P0-3):** hoy calcula `cost = safeAmount * quota` y `maxAmount = balance / quota`. Con el backend corregido el coste es `safeAmount`.
  ```js
  const cost = safeAmount
  const returnAmount = (safeAmount * quota).toFixed(2)
  const maxAmount = Math.floor(balance)
  // validación: safeAmount > balance
  ```
  Ajusta también el texto de “coste” para que no multiplique por la cuota.
- `Portfolio`: trata `LOST` como resuelta con retorno `0` (hoy solo mira `PENDING`).
- `MarketDetail`: elimina el texto “La API permite resolver tickets, no mercados” y, si sobra tiempo, añade un botón de admin que llame a `POST /bets/{id}/resolve?winningOptionUuid=...`.
- `CreateMarket`: exige `closes_at` (fecha futura) antes de enviar; hoy puede ir vacío y el backend lo rechazará.
- `api.js`: `betService.place` puede seguir enviando `user_id`; el backend lo ignorará. No es necesario cambiarlo.
- `BetSlip` ya llama a `refreshUser()` después de apostar: el saldo se actualiza correctamente.
- No hace falta tocar el resto: los endpoints y formatos se mantienen.

---

### P2 · Mejoras recomendadas (estado actual)

1. **Cierre automático por fecha:** ✅ HECHO. `BetClosingScheduler` ejecuta `closeExpiredBets()` cada 60 s: cierra mercados vencidos y marca `FAILED` los pedidos pendientes. `resolveBet` acepta `ACTIVE` o `CLOSED`.
2. **Concurrencia:** ✅ HECHO. `@Lock(PESSIMISTIC_WRITE)` en `UserRepository.findByIdForUpdate`, `BetRepository.findByIdForUpdate` y `BetOptionRepository.findByIdForUpdate`; `BetOrderService.create` y `buyPosition` son transaccionales y operan sobre entidades gestionadas.
3. **Paginación:** ✅ HECHO. `GET /api/bets`, `GET /api/evidence` y `GET /api/users` devuelven `Page<…>` con `@PageableDefault(size = 20)`.
4. **Endpoint de tickets por usuario:** ✅ HECHO. `GET /api/users/{uuid}/tickets` y además `GET /api/users/{uuid}/orders` (este último añadido para la pestaña «Pedidos»).
5. **Privacidad:** ✅ HECHO. `GET /api/users` y `GET /api/users/{uuid}` devuelven `PublicUserDto` (sin email); el detalle con email queda para el propio usuario o ADMIN.
6. **Migraciones:** ✅ HECHO. Flyway `V1__init`, `V2__ticket_state_lost` y `V3__bet_order`, con `spring.flyway.baseline-on-migrate=true` y `ddl-auto=validate`.
7. **Tests:** ⚠️ PARCIAL. Hay **42 tests** (1 de contexto, 3 de seguridad de métodos, 17 HTTP con MockMvc, 11 de `BetOrderService`, 6 de `BetService` y 4 de tickets). Cubren coste = `quantity`, cuotas, pago al resolver, `LOST`, filtro por apuesta, fechas, `@PreAuthorize`, pedidos y autorización por recurso. Faltan tests de integración con Testcontainers, pruebas de persistencia de servicios y tests de frontend/E2E.

---

## 5. Pruebas de aceptación (Definition of Done)

Haz estas pruebas al terminar P0 y P1. Se pueden automatizar con `@SpringBootTest` + `MockMvc` y `SecurityMockMvcRequestPostProcessors.jwt()`.

| # | Escenario | Resultado esperado |
|---|---|---|
| 1 | `GET /api/auth/me` con JWT nuevo | Crea el usuario con `coins = 1000` y rol del claim |
| 2 | Crear apuesta `YES_NO` | 2 opciones con `currentRate = 2.0` y `totalPool = 1` |
| 3 | Apostar 100 a “Sí” | Saldo −100; pool Sí = 101; cuotas ≈ `1.0099` y `102.0`; ticket `PENDING` |
| 4 | Apostar 100 a “No” | Saldo −100; pools `101/101`; cuotas `2.0 / 2.0` |
| 5 | `GET /bets/{otroBet}/tickets` | Lista vacía o solo tickets de **esa** apuesta |
| 6 | `PATCH /bets/{uuid}` descripción | Se conservan `couple`, `creator`, fechas |
| 7 | `POST /bets/{uuid}/resolve?winningOptionUuid=<Sí>` como ADMIN | Apuesta `CLOSED`; tickets “Sí” `REDEEMED` con pago `100 * (202/101)`; tickets “No” `LOST` |
| 8 | Suma de saldos tras liquidar | No supera el pool total (no se imprime dinero) |
| 9 | Resolver como `USER` | `403` |
| 10 | Apostar después de `endDate` | `409/400` (`BetClosedException`) |
| 11 | Revisar prueba como `USER` | `403`; como `ADMIN`, 200 y estado actualizado |
| 12 | Enviar ticket con `userUUID` ajeno | El ticket pertenece al usuario del JWT |
| 13 | Ticket perdedor tras liquidar | Estado `LOST`, sin abono |

---

## 6. Checklist final

- [x] `GET /bets/{uuid}/tickets` filtra por apuesta y fecha (test unitario de la `Specification` y suite ejecutada contra PostgreSQL real).
- [x] `PATCH /bets/{uuid}` no destruye relaciones (test incluido).
- [x] Coste del ticket = `quantity`; cuotas = `total/pool`; probabilidades suman 1 (test incluido).
- [x] `POST /bets/{uuid}/resolve` cierra, paga y marca perdedores (test incluido + HTTP ADMIN 200 / USER 403).
- [x] `TicketState.LOST` existe y se usa (test incluido).
- [x] `@PreAuthorize("hasRole('ADMIN')")` en revisión, resolución y mutaciones sensibles.
- [x] Identidades tomadas del JWT, no del body/query (tickets y pedidos; revisión de evidencias).
- [x] No se aceptan tickets ni pedidos tras `endDate` (tests incluidos).
- [x] Pedidos condicionales: alta, listado por mercado y usuario, cancelación con dueño/ADMIN y ejecución por listener.
- [x] Concurrencia con bloqueo pesimista en usuario, apuesta y opción.
- [x] Perfil `development` desactivado por defecto (`SPRING_PROFILES_ACTIVE=development` para activarlo).
- [x] `sh gradlew clean test --no-daemon` pasa: **42 tests, 0 fallos** (contra PostgreSQL local; ver nota de caché de Gradle).
- [x] Frontend actualizado: `LOST`, fecha obligatoria, UI de pedidos en `MarketDetail` y pestaña «Pedidos» en `Portfolio`.
- [x] `npm run build --prefix frontend` compila (2598 módulos, `✓ built`).
- [x] CI de GitHub Actions definido para backend + frontend.
- [ ] Push a `origin/main` (la rama local está un commit por delante).
- [ ] Botón ADMIN de liquidación en la UI (hoy solo endpoint/Scalar).
- [ ] Tests de integración con Testcontainers / tests de frontend / smoke test con Auth0 real.

---

### Mapa rápido de archivos que se van a tocar

| Archivo | Cambio |
|---|---|
| `service/BetTicketService.java` | Filtro por apuesta, coste, cuotas, resolución de ticket |
| `service/BetService.java` | Inicialización de cuotas, `updateBet`, `resolveBet` |
| `service/BetOptionService.java` | Guardia al crear opciones |
| `service/EvidenceService.java` | Normalizar estado en `review` |
| `service/UserService.java` | `currentUser(Jwt)` |
| `controller/BetController.java` | `POST /{uuid}/resolve`, identidad desde JWT, `@PreAuthorize` |
| `controller/EvidenceController.java` | Reviewer desde JWT, `@PreAuthorize` |
| `controller/UserController.java` | Solo self o admin |
| `utils/specifications/TicketSpecification.java` | Filtros `betUuid` y fecha |
| `utils/enums/TicketState.java` | Añadir `LOST` |
| `dto/CreateBetDto.java` | `@NotNull @Future` en `endDate` |
| `config/SeedInitialData.java` | Pools/cuotas iniciales coherentes |
| `frontend/src/components/BetSlip.jsx` | Coste = fichas, retorno = fichas × cuota |
| `frontend/src/pages/Portfolio.jsx` | Estado `LOST` |
| `frontend/src/pages/CreateMarket.jsx` | Fecha obligatoria |
