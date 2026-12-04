# CLAUDE.md

Coding practices for this Spring Boot service. Follow them for every change; if a request conflicts with a rule,
say so before deviating.

## Stack

- Java 21, Spring Boot 4.2.
- Build with the Maven wrapper (`./mvnw`), never a globally installed `mvn`, so everyone uses the pinned Maven
  version (`.mvn/wrapper/maven-wrapper.properties`).
- Spring Web MVC, Spring Data JPA (Hibernate) + MySQL 8.4, Spring Data Redis (Lettuce), AWS SDK v2 DynamoDB.
- Tests: JUnit 5, Mockito, MockMvc (`@WebMvcTest`), `@DataJpaTest` on H2 in MySQL mode.

## Package layout (`com.orders`)

| Package | Contains |
|---|---|
| `Application` | `@SpringBootApplication` entry point only |
| `controller` | `@RestController`s and `GlobalExceptionHandler` |
| `controller.dto` | Request/response bodies for the HTTP API |
| `service` | Business logic, one service per MySQL table (see below) |
| `repository` | Spring Data JPA repositories |
| `entity` | JPA entities, one per MySQL table |
| `client` | Wrappers around external systems (`RedisClient`, `DynamoClient`) |
| `config` | `@Configuration` classes and `@ConfigurationProperties` |
| `common` | Cross-cutting types: `ApiResponse`, `ResponseCodeEnum` |

## General Java rules

- **No Java `record`s.** Use regular classes with private fields, a no-arg constructor, an all-args constructor
  where useful, and getters/setters. (Jackson, JPA and `@ConfigurationProperties` rely on this shape.)
- **Getters/setters come from Lombok** (`@Getter` / `@Setter` on the class); don't hand-write them. Enums with
  fields use `@Getter`.
  - On JPA entities use only `@Getter`/`@Setter`; never `@Data`, `@EqualsAndHashCode` or `@ToString` (they break
    the id-based `equals`/`hashCode` and can trigger lazy loading). Keep entity `equals`/`hashCode`/`toString`
    hand-written.
  - Lombok is compile-time only (`optional` dependency, registered in `maven-compiler-plugin`
    `annotationProcessorPaths`, excluded from the jar); its version comes from Spring Boot.
- Constructor injection only (no `@Autowired` on fields in production code). Dependencies are `private final`.
- **`BigDecimal` values are always rounded to 2 decimal places with `RoundingMode.HALF_EVEN`**:
  `value.setScale(2, RoundingMode.HALF_EVEN)`. Apply it whenever a `BigDecimal` is created from input, after every
  arithmetic result (`multiply`, `divide`, ...), and before storing or returning it. Never call `setScale(2)` or
  `divide(...)` without the rounding mode.
  - Use `BigDecimal` (never `double`/`float`) for money and other exact decimals; create it from a `String` or
    `BigDecimal.valueOf(...)`, not `new BigDecimal(double)`; compare with `compareTo`, not `equals`.
  - Matching MySQL columns are `DECIMAL(<precision>, 2)`.
- Name things after what they represent; keep the suffix conventions: `*Entity`, `*Repository`, `*Service`,
  `*Controller`, `*Client`, `*Config`, `*Properties`, `*Request`/`*Response` (DTOs).

## MySQL: entities, repositories, services

1. **Every table is a JPA entity** in `entity/`, annotated with `@Entity` and `@Table(name = ...)`.
   - Primary key: `@Id` + `@GeneratedValue(strategy = GenerationType.IDENTITY)` for AUTO_INCREMENT columns.
   - Map every column explicitly with `@Column(name = ...)`. Keep table/column names as `public static final`
     constants on the entity.
   - Table names containing a hyphen must be quoted with backticks everywhere: `` @Table(name = "`temp-table`") ``
     and in SQL.
   - `equals`/`hashCode` are id-based (an entity without an id is only equal to itself; `hashCode` is class-based).
2. **Rows are read and written only through a repository** in `repository/` that
   `extends JpaRepository<Entity, IdType>`. Prefer derived query methods (e.g. `findTopByOrderByIdDesc()`); use
   `@Query` only when a derived name would be unreadable. No hand-written JDBC (`JdbcClient`, `JdbcTemplate`,
   `RowMapper`) for tables.
3. **Each table has its own service class** in `service/` that owns its repository. The service is the only class
   that talks to that repository; controllers and other services get the table's data by calling this service.
   Annotate write methods `@Transactional` and read methods `@Transactional(readOnly = true)`.
4. **Schema changes go in `src/main/resources/db/migration.sql`.** Any new table, new column, index or other change
   to a table must be added there (idempotent where possible, e.g. `CREATE TABLE IF NOT EXISTS`). Hibernate never
   manages the schema (`spring.jpa.hibernate.ddl-auto=none`). The JPA repository tests build their schema from this
   file, so a missing migration fails the tests.

## HTTP API

1. **Every response body is an `ApiResponse`**: `{ "success", "data", "message", "code" }`.
   - Build it only with `ApiResponse.buildSuccess(data)` / `buildSuccess(data, message)` and
     `ApiResponse.buildFail(ResponseCodeEnum, message)`.
   - Controllers return `ResponseEntity<ApiResponse<T>>` and set a matching HTTP status
     (200/201 for success, 4xx/5xx for failures). Never return raw strings, entities or maps.
   - Errors not handled in a controller (validation, malformed JSON, 404/405, unexpected exceptions) are turned
     into `ApiResponse` failures by `GlobalExceptionHandler`. Don't add per-controller `@ExceptionHandler`s for
     generic cases; extend the global handler instead.
2. **Result codes come from `ResponseCodeEnum`** (`int codeNumber`). `0` = success; otherwise the first three digits
   are the HTTP status and the last digit is the specific case (e.g. `4041 KEY_NOT_FOUND`, `4042 TABLE_EMPTY`).
   Add a new enum constant for each new failure case; code numbers must stay unique (a test enforces this).
3. **Endpoints follow REST naming:**
   - URLs name resources with plural, lowercase, hyphenated nouns: `/orders`, `/orders/{id}`, `/payment-methods`.
     No verbs (`/getOrder`, `/createOrder`) and no storage technology (`/mysql/...`, `/redis/...`) in the path.
   - Nested resources for ownership: `/customers/{customerId}/orders`.
   - Methods: `GET` read, `POST` create (201 + created resource), `PUT` full replace / idempotent set,
     `PATCH` partial update, `DELETE` remove (204 or 200 with `ApiResponse`).
   - Filtering, sorting and paging via query parameters: `/orders?status=PAID&sort=createdAt,desc&page=0&size=20`.
   - Request/response bodies are DTOs in `controller/dto/`, not entities, for new endpoints.
4. **Request validation lives in the service, in its own function, and runs before any business logic.**
   - For every new API, the service has a separate method, e.g. `validateCreateOrderRequest(CreateOrderRequest request)`,
     that only validates the request (required fields, formats, ranges, cross-field rules, existence checks) and
     has no side effects.
   - The service's API method calls it as its first statement; business logic starts only after validation passes.
     Controllers don't validate; they pass the request to the service and wrap the result in an `ApiResponse`.
   - A failed check throws an exception that carries a `ResponseCodeEnum` (`INVALID_REQUEST` or a more specific
     code) and a message naming the bad field; `GlobalExceptionHandler` turns it into a `400` `ApiResponse`.
     Add that exception class and its handler with the first API that needs it.
   - Unit-test the validation method on its own (one test per rule) as well as through the controller.

## Postman collection

Every new or changed endpoint must be added to `postman/<project>.postman_collection.json` in the same change:

- Put it in the folder for its resource; use `{{baseUrl}}` and collection variables, never hard-coded hosts.
- Add a request for the success case **and** each failure case (validation 400s, not found 404, etc.),
  each with a realistic sample payload.
- Each request has a saved example response and a test script that checks the HTTP status and the `ApiResponse`
  shape, `success` and `code`. Chain requests through collection variables where one depends on another
  (e.g. save the created id, then fetch it).
- Keep the file valid JSON (`python3 -c 'import json; json.load(open("postman/<file>"))'`).
- The file is the source of truth. A Claude Code `Stop` hook (`.claude/settings.json`) runs
  `postman/sync-postman.sh --hook` after every turn, which uploads the collection to Postman via the Postman API
  when its content changed. Edits made only in the Postman app are overwritten, so make changes in the file.
  Run `postman/sync-postman.sh` (or `--force`) manually after editing the file outside Claude Code.

## Tests

Every change ships with tests; `./mvnw verify` must pass.

| Layer | How |
|---|---|
| Controller | `@WebMvcTest(<Controller>.class)` + MockMvc, services/clients as `@MockitoBean`; assert status and the full `ApiResponse` (`success`, `code`, `data`) for success and failure paths |
| Repository | `@DataJpaTest` on H2 (`MODE=MySQL`) with schema from `db/migration.sql` (see `TempTableRepositoryTest`) |
| Service / client | Plain unit tests with Mockito mocks |
| Entity | Mapping annotations (`@Entity`, `@Table` name, `@Id`/`@GeneratedValue`) |

## Configuration

- All settings live in `src/main/resources/application.properties`, grouped by system (Redis, MySQL, JPA, DynamoDB),
  with defaults for local development. Anything can be overridden with environment variables
  (`SPRING_DATASOURCE_URL`, `SPRING_DATA_REDIS_HOST`, `AWS_DYNAMODB_ENDPOINT`, ...). No secrets for real
  environments in the repo.
- Typed settings use a `@ConfigurationProperties` class in `config/`.
- **The app must start even if MySQL, Redis or DynamoDB are down**; connections are made on first use. Keep
  `spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false` with the declared database version, and
  don't add beans that connect at startup. Verify by running the jar with the backends stopped.
- Local backends: Homebrew MySQL/Redis on the default ports, or `docker compose up -d` (`compose.yaml`).

## Before finishing a change

1. `./mvnw verify` passes.
2. New/changed tables are in `db/migration.sql`.
3. New/changed endpoints are in the Postman collection with success and failure cases.
4. Run the app (`./mvnw spring-boot:run` or the jar) and hit the changed endpoints.
5. In the base project only (where `create-project.sh` exists): don't hard-code the project name, package or MySQL
   database name anywhere the script doesn't rewrite (it rewrites `.java`, `.xml`, `.properties`, `.yaml`, `.sql`,
   `.json`, `.md`), and re-run it into a temp folder to confirm the generated project still builds.

## Known gaps in the current example code

These predate the rules above; fix them when touching the code, don't copy them:

- Example endpoints break REST naming: `/redis/{key}` and `/mysql/temp-table...` put the storage technology in the
  path, `/mysql/temp-table/latest` is not a resource, and `POST /redis/{key}` is an idempotent set (should be `PUT`).
- `TestMysqlService` is the service for `temp-table`; per the naming rule it should be `TempTableService`.
- `HttpController` returns `TempTableEntity` directly instead of a DTO.
- `POST /redis/{key}` validates `value`/`ttlSeconds` in the controller instead of a service validation method.
- `converter/TempTableEntityRowMapper` is deprecated (JDBC mapping) and unused; delete it.
