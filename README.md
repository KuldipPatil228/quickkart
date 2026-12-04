# QuickKart

Multi-module **Spring Boot 3.3** (`Java 17`) e-commerce backend with **Shared PostgreSQL (isolated schemas + Flyway)**, **Redis JSON caching**, **trace-ID logging**, and **Dev / Prod Docker environments**.

* **Product API:** `http://localhost:8001/api/products` (Swagger: `http://localhost:8001/swagger-ui.html`)
* **User API:** `http://localhost:8002/api/users` (Swagger: `http://localhost:8002/swagger-ui.html`)
* **Order API:** `http://localhost:8003/api/orders` (Swagger: `http://localhost:8003/swagger-ui.html`)
* **Actuator Health:** `http://localhost:8001/actuator/health`, `http://localhost:8002/actuator/health`, `http://localhost:8003/actuator/health`

---

## Quick Start (Dev vs Prod)

Run everything from the root folder (`D:\Project\quickkart`):

### Development (`dev` profile + live reload)

```powershell
cd D:\Project\quickkart
docker compose up -d --build
```

### Production (`prod` profile + slim `< 150 MB` `alpine` + `jlink` images)

```powershell
cd D:\Project\quickkart
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --build
```

* **Daily start (after first build):** `docker compose up`
* **Stop containers (keep DB, Redis, and Maven cache):** `docker compose down`
* **Edit code:** Save (`Ctrl+S`) in your editor. Docker auto-compiles and hot-reloads in seconds.

---

## Table of Contents

1. [What Is Implemented](#1-what-is-implemented)
2. [High-Level Architecture (HLD)](#2-high-level-architecture-hld)
3. [Low-Level Architecture (LLD)](#3-low-level-architecture-lld)
4. [ER Diagram & Database Model](#4-er-diagram--database-model)
5. [API Reference](#5-api-reference)
6. [How Live Reload Works](#6-how-live-reload-works)
7. [Developer Commands Cheat Sheet](#7-developer-commands-cheat-sheet)
8. [Project Layout](#8-project-layout)
9. [Troubleshooting & Notes](#9-troubleshooting--notes)

---

## 1. What Is Implemented

| Area | What it does | Status |
| :--- | :--- | :--- |
| **Product CRUD & Stock** | Create, Read All, Read By ID, Update, Delete, plus pessimistic-lock stock `reserve` / `release` on `/api/products` | Active |
| **Shared PostgreSQL + Flyway** | Single `quickkart` DB with isolated schemas (`product_schema`, `user_schema`, `order_schema`) + Flyway migrations | Active |
| **Dev & Prod Profiles** | `dev` (hot reload, Swagger, `DEBUG`) and `prod` (`validate` schema, `INFO`, graceful shutdown, `< 150 MB` images) | Active |
| **Actuator Health** | Exposes `/actuator/health` and `/actuator/info` for container healthchecks | Active |
| **Redis Caching** | Caches `ProductService:product::{id}` and `ProductService:products::all` via common YAML config | Active |
| **Validation** | Validates request JSON (`@Valid`) and path ID (`@Positive`) | Active |
| **Error Handling** | Unified JSON `ErrorResponse` for 400, 404, 405, 409, 500, and 503 errors | Active |
| **Trace Logging** | Adds `X-Trace-Id` header and MDC `traceId` to every log line | Active |
| **Live Docker Dev** | Shared `docker/Dockerfile.dev` + polling compiler (`flock`-safe) + `spring-boot-devtools` | Active |
| **User CRUD & Redis** | Full `/api/users` CRUD (`user_schema.users`), PBKDF2 password hashing, Redis cache | Active |
| **Order Sync & Resilience4j** | `/api/orders` place & cancel flow using `@HttpExchange` + `RestClient`, `X-Trace-Id` forwarding, compensating rollback, and circuit breakers | Active |

---

## 2. High-Level Architecture (HLD)

```mermaid
flowchart LR
    C["Client / Swagger UI"] -->|"REST :8001"| PS["product-service"]
    C -->|"REST :8002"| US["user-service"]
    C -->|"REST :8003"| OS["order-service"]

    OS -->|"GET /api/users/{id}"| US
    OS -->|"POST /api/products/{id}/reserve & release"| PS

    PS --> CM["common-module"]
    US --> CM
    OS --> CM

    PS -->|"Cache (10m TTL)"| R[("Redis :6379")]
    PS -->|"JPA (product_schema)"| DB[("quickkart-db :5434")]
    US -->|"JPA (user_schema)"| DB
    US -->|"Cache (10m TTL)"| R
    OS -->|"JPA (order_schema)"| DB
    OS -->|"Cache (10m TTL)"| R
```

* **`common-module`:** Shared exception handling, `TraceIdFilter`, `DownstreamClientFactory`, `TraceIdClientInterceptor`, `ErrorResponse`, `CommonRedisConfig`, Resilience4j defaults, Actuator, and `dev`/`prod` profiles.
* **`product-service`:** Active REST service (`8001`) using `product_schema`, Redis cache-aside pattern, and pessimistic-locked stock reserve/release endpoints.
* **`user-service`:** Active REST service (`8002`) using `user_schema`, salted PBKDF2 password hashing, and Redis cache-aside pattern.
* **`order-service`:** Active REST service (`8003`) using `order_schema`, Redis cache-aside pattern, sync `@HttpExchange` calls (`user-service`, `product-service`), Resilience4j circuit breakers, and compensating stock rollback.

---

## 3. Low-Level Architecture (LLD)

### Layered Classes & Stereotype Annotations

| Layer | Class / Interface | Annotation | Role |
| :--- | :--- | :--- | :--- |
| **Common YAML** | `application-common.yaml` | YAML (`spring.config.import`) | Maps `.env` keys to shared Redis, cache, trace, and logging properties |
| **Environment File** | `.env` (gitignored) | `.env` | Holds hosts, ports, DB credentials, Redis settings, and runtime toggles |
| **Common Cache Config** | `CommonRedisConfig`, `CommonCacheProperties`, `CommonCacheService` | `@Configuration`, `@Component` | YAML-driven Redis template, cache manager, and cache helper |
| **Product Cache Props** | `ProductCacheProperties` | `@ConfigurationProperties` | Binds `quickkart.product-cache.*` (`item-cache`, `list-cache`, `list-key`) |
| **Common Trace Config** | `CommonTraceProperties` | `@ConfigurationProperties` | YAML-driven trace header and log settings (`quickkart.trace.*`) |
| **Filter** | `TraceIdFilter` | `@Component` | Assigns `traceId` to MDC and logs request timing |
| **Controller** | `ProductController` | `@RestController`, `@Validated` | Exposes HTTP endpoints returning `ResponseEntity` |
| **Service Contract** | `ProductService` | Interface | Declares Product CRUD methods |
| **Service Impl** | `ProductServiceImpl` | `@Service`, `@Transactional` | Validation checks, DB calls, and Redis cache rules |
| **Repository** | `ProductRepository` | `@Repository` | `JpaRepository<Product, Long>` database access |
| **Common Advice** | `GlobalExceptionHandler`, `CommonPersistenceExceptionHandler` | `@RestControllerAdvice` | Handles API, validation, DB constraint, and DB/Redis outage errors |
| **JPA Advice** | `PersistenceExceptionHandler` | `@RestControllerAdvice` | Handles JPA `EntityNotFoundException` |

### Request, Cache, & Error Flow

```mermaid
sequenceDiagram
    participant C as Client
    participant F as TraceIdFilter
    participant Ctrl as ProductController
    participant Svc as ProductServiceImpl
    participant R as Redis
    participant DB as PostgreSQL
    participant Err as GlobalExceptionHandler

    C->>F: GET /api/products/{id}
    F->>Ctrl: Set traceId + X-Trace-Id
    Ctrl->>Svc: getById(id)
    Svc->>R: Check product::{id}

    alt Cache Hit
        R-->>C: 200 OK (Cached JSON)
    else Cache Miss
        Svc->>DB: SELECT * FROM products WHERE id=?
        alt Found
            DB-->>R: Save JSON (TTL 10m)
            R-->>C: 200 OK (JSON)
        else Not Found
            Svc-->>Err: Throw ApiException (404)
            Err-->>C: 404 JSON + traceId
        end
    end
```

---

## 4. ER Diagram & Database Model

```mermaid
erDiagram
    PRODUCT {
        Long id PK
        String name "NotNull"
        String description
        Double price "Positive"
        Integer stock "Min 0"
        String category
        LocalDateTime createdAt
        LocalDateTime updatedAt
    }

    USER_PLANNED {
        Long id PK
        String email UK
        String passwordHash
        Boolean active
    }

    ORDER_PLANNED {
        Long id PK
        Long userId FK
        Long productId FK
        String status
    }

    USER_PLANNED ||--o{ ORDER_PLANNED : "places"
    PRODUCT ||--o{ ORDER_PLANNED : "contains"
```

### `Product` Validation & Column Rules

| Field | Type | Rule / Default |
| :--- | :--- | :--- |
| `id` | `Long` | Auto-generated PK (`@Positive` on path queries) |
| `name` | `String` | `@NotBlank`, max 150 chars |
| `description` | `String` | Optional, max 1000 chars |
| `price` | `Double` | `@NotNull`, `@Positive` |
| `stock` | `Integer` | `@Min(0)`, defaults to `0` if omitted |
| `category` | `String` | Optional, max 100 chars |
| `createdAt` / `updatedAt` | `LocalDateTime` | Managed automatically via `@PrePersist` / `@PreUpdate` |

---

## 5. API Reference

| Method | Endpoint | Success | Cache Action |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/products` | `201 Created` | Saves `product::{id}`, clears `products::all` |
| `GET` | `/api/products` | `200 OK` | Reads/caches `products::all` |
| `GET` | `/api/products/{id}` | `200 OK` | Reads/caches `product::{id}` |
| `PUT` | `/api/products/{id}` | `200 OK` | Updates `product::{id}`, clears `products::all` |
| `DELETE` | `/api/products/{id}` | `204 No Content` | Evicts `product::{id}` and `products::all` |
| `POST` | `/api/products/{id}/reserve?quantity=N` | `200 OK` | Decrements stock (`PESSIMISTIC_WRITE`), refreshes `product::{id}`, clears `products::all` |
| `POST` | `/api/products/{id}/release?quantity=N` | `200 OK` | Increments stock (`PESSIMISTIC_WRITE`), refreshes `product::{id}`, clears `products::all` |
| `POST` | `/api/users` | `201 Created` | Hashes password, saves to `user_schema.users`, caches `user::{id}` |
| `GET` | `/api/users` | `200 OK` | Reads/caches `users::all` |
| `GET` | `/api/users/{id}` | `200 OK` | Reads/caches `user::{id}` |
| `PUT` | `/api/users/{id}` | `200 OK` | Updates user, refreshes `user::{id}`, clears `users::all` |
| `DELETE` | `/api/users/{id}` | `204 No Content` | Evicts `user::{id}` and `users::all` |
| `POST` | `/api/orders` | `201 Created` | Verifies active user, reserves product stock, saves order, caches `order::{id}`, clears `orders::all` |
| `GET` | `/api/orders` | `200 OK` | Reads/caches `orders::all` |
| `GET` | `/api/orders/{id}` | `200 OK` | Reads/caches `order::{id}` |
| `POST` | `/api/orders/{id}/cancel` | `200 OK` | Releases product stock, marks `CANCELLED`, refreshes `order::{id}`, clears `orders::all` |

### Sample Error Response (`404` / `400`)

```json
{
  "timestamp": "2026-12-04T12:15:10.123",
  "status": 404,
  "error": "NOT_FOUND",
  "errorCode": "PRODUCT_NOT_FOUND",
  "message": "Product not found with id: 99",
  "path": "/api/products/99",
  "traceId": "a1b2c3d4e5f6"
}
```

---

## 6. How Live Reload Works

```mermaid
flowchart LR
    A["Save file (Ctrl+S)"] --> B["Mounted volume (.:/app)"]
    B --> C["dev-entrypoint.sh detects edit"]
    C --> D["mvn -o compile updates target/classes"]
    D --> E["spring-boot-devtools restarts app"]
```

* **No `docker build` needed on code edits:** [Dockerfile.dev](product-service/Dockerfile.dev) only runs Maven + Java 17; your source lives on your laptop via `.:/app`.
* **Windows-safe watcher:** [dev-entrypoint.sh](product-service/dev-entrypoint.sh) polls timestamps every `1s` so Windows file saves never get missed.
* **Multi-module support:** Edits in `common-module` trigger recompile for both `common-module` and `product-service`.

---

## 7. Developer Commands Cheat Sheet

| Goal | Command |
| :--- | :--- |
| **First-time start (or after Dockerfile change)** | `docker compose up --build` |
| **Normal start (foreground logs)** | `docker compose up` |
| **Normal start (background)** | `docker compose up -d` |
| **View app logs** | `docker compose logs -f product-service` |
| **Restart after `pom.xml` edit** | `docker compose restart product-service` |
| **Stop all (keeps DB, Redis, Maven data)** | `docker compose down` |
| **Check keys in Redis** | `docker exec -it redis redis-cli KEYS "*"` |
| **Check rows in Postgres (`product_schema`)** | `docker exec -it quickkart-db psql -U quickkart_admin -d quickkart -c "SELECT * FROM product_schema.products;"` |
| **Run only DB + Redis for local IDE run** | `docker compose up -d quickkart-db redis` |
| **Run `product-service` locally (Windows)** | `.\mvnw.cmd -pl common-module -am install -DskipTests` then `.\mvnw.cmd -pl product-service spring-boot:run` |
| **Start Production stack** | `docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --build` |

> [!WARNING]
> Do not run `docker compose down -v` unless you want to delete your PostgreSQL data, Redis cache, and Maven `.m2` volume.

---

## 8. Project Layout

```text
quickkart/
├── pom.xml                                  # Parent POM (Spring Boot 3.3.0, Java 17)
├── docker-compose.yml                       # Dev stack (quickkart-db, redis, product-service, user-service, order-service)
├── docker-compose.prod.yml                  # Prod stack (alpine + jlink images, healthchecks, restart policies)
├── docker/
│   ├── Dockerfile.dev                       # Shared dev live-reload image
│   ├── Dockerfile.prod                      # Shared multi-stage alpine + jlink prod image (< 150 MB)
│   ├── dev-entrypoint.sh                    # Shared flock-safe polling compiler + spring-boot:run
│   └── postgres/init-schemas.sql            # Creates product_schema, user_schema, order_schema
├── common-module/
│   └── src/main/
│       ├── resources/application-common.yaml # Shared defaults, Resilience4j, + dev and prod profiles
│       └── java/com/quickkart/
│           ├── common/
│           │   ├── config/ (CommonCacheProperties, CommonHttpClientProperties, CommonRedisConfig, CommonTraceProperties)
│           │   ├── errorResponse/ (ErrorResponse, ErrorResponseBuilder)
│           │   ├── exception/ (ApiException, CommonPersistenceExceptionHandler, GlobalExceptionHandler)
│           │   ├── filter/TraceIdFilter.java
│           │   ├── http/ (DownstreamClientFactory, TraceIdClientInterceptor)
│           │   └── service/CommonCacheService.java
│           └── resources/ (HttpCode, HttpStatus, Message)
├── product-service/
│   └── src/main/
│       ├── resources/
│       │   ├── application.yaml
│       │   └── db/migration/V1__init_products_table.sql
│       └── java/com/example/productService/
│           ├── ProductServiceApplication.java
│           ├── config/ProductCacheProperties.java
│           ├── controller/ProductController.java
│           ├── entity/Product.java
│           ├── exception/PersistenceExceptionHandler.java
│           ├── repository/ProductRepository.java
│           ├── request/ProductRequest.java
│           ├── response/ProductResponse.java
│           ├── service/ProductService.java
│           └── serviceImpl/ProductServiceImpl.java
├── user-service/
│   └── src/main/
│       ├── resources/
│       │   ├── application.yaml
│       │   └── db/migration/V1__init_users_table.sql
│       └── java/com/example/UserService/
│           ├── UserServiceApplication.java
│           ├── config/UserCacheProperties.java
│           ├── controller/UserController.java
│           ├── entity/User.java
│           ├── repository/UserRepository.java
│           ├── request/ (UserRequest, UserUpdateRequest)
│           ├── response/UserResponse.java
│           ├── service/UserService.java
│           └── serviceImpl/UserServiceImpl.java
└── order-service/
    └── src/main/
        ├── resources/
        │   ├── application.yaml
        │   └── db/migration/V1__init_orders_table.sql
        └── java/com/example/orderService/
            ├── OrderServiceApplication.java
            ├── client/ (UserClient, ProductClient, DownstreamGateway)
            ├── config/ (OrderCacheProperties, OrderClientProperties, OrderClientsConfig)
            ├── controller/OrderController.java
            ├── entity/ (Order, OrderStatus)
            ├── repository/OrderRepository.java
            ├── request/OrderRequest.java
            ├── response/ (OrderResponse, UserSummaryResponse, ProductSummaryResponse)
            ├── service/OrderService.java
            └── serviceImpl/OrderServiceImpl.java
```

---

## 9. Troubleshooting & Notes

| Issue | Fix |
| :--- | :--- |
| `mvnw.cmd : The term 'mvnw.cmd' is not recognized` | Run from `D:\Project\quickkart` and prefix with `.\` (`.\mvnw.cmd ...`). |
| `Error: Unable to access jarfile app.jar` | Run `docker compose up --build` once to replace the old cached image. |
| New `pom.xml` library not loaded on save | Run `docker compose restart product-service`. |

* **Optional cleanup:** You can delete the old empty `common-module/src/main/java/com/quickkart/common/ filter/` folder and the placeholder files `product-service/src/main/java/com/example/productService/serviceImpl/ProductService.java` and `product-service/src/main/java/com/example/productService/config/RedisConfig.java`.
* **IntelliJ VS Code extension:** Activate **Java and Kotlin by IntelliJ IDEA** via `Ctrl+Shift+P` -> `Java and Kotlin by IntelliJ IDEA: Manage License` and disable conflicting Java extensions.
