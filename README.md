# QuickKart

Multi-module **Spring Boot 3.3** (`Java 17`) e-commerce backend with **PostgreSQL**, **Redis JSON caching**, **trace-ID logging**, and **live-reload Docker development**.

* **Product API:** `http://localhost:8001/api/products`
* **Swagger UI:** `http://localhost:8001/swagger-ui.html`
* **OpenAPI Spec:** `http://localhost:8001/v3/api-docs`

---

## Quick Start (3 Steps)

Create your local `.env` file in `D:\Project\quickkart\.env` (gitignored), then start Docker:

```powershell
cd D:\Project\quickkart
docker compose up --build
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
| **Product CRUD** | Create, Read All, Read By ID, Update, Delete on `/api/products` | Active |
| **PostgreSQL + JPA** | Persists products in `products` table via `ProductRepository` | Active |
| **Redis Caching** | Caches `ProductService:product::{id}` and `ProductService:products::all` via common YAML config | Active |
| **Validation** | Validates request JSON (`@Valid`) and path ID (`@Positive`) | Active |
| **Error Handling** | Unified JSON `ErrorResponse` for 400, 404, 405, 409, 500, and 503 errors | Active |
| **Trace Logging** | Adds `X-Trace-Id` header and MDC `traceId` to every log line | Active |
| **Live Docker Dev** | Volume mount + polling compiler + `spring-boot-devtools` | Active |
| **User Service** | Boot skeleton wired to `user-db` (`quickkart_users` on `5433`) | Skeleton |

---

## 2. High-Level Architecture (HLD)

```mermaid
flowchart LR
    C["Client / Swagger UI"] -->|":8001"| PS["product-service"]
    C -.->|"Future"| US["user-service"]

    PS --> CM["common-module"]
    US --> CM

    PS -->|"Cache (10m TTL)"| R[("Redis :6379")]
    PS -->|"JPA"| PDB[("product-db :5434")]
    US -.->|"JPA"| UDB[("user-db :5433")]
```

* **`common-module`:** Shared exception handling, `TraceIdFilter`, `ErrorResponse`, and constants.
* **`product-service`:** Active REST service with PostgreSQL persistence and Redis cache-aside pattern.
* **`user-service`:** Ready skeleton with `user-db` configured in Docker Compose.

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
| **Check rows in Postgres** | `docker exec -it product-db psql -U quickkart_product -d quickkart_products -c "SELECT * FROM products;"` |
| **Run only DB + Redis for local IDE run** | `docker compose up -d product-db redis` |
| **Run `product-service` locally (Windows)** | `.\mvnw.cmd -pl common-module -am install -DskipTests` then `.\mvnw.cmd -pl product-service spring-boot:run` |
| **Build production JAR + Docker image** | `.\mvnw.cmd clean package -DskipTests` then `docker build -f product-service/Dockerfile -t quickkart-product-service:prod ./product-service` |

> [!WARNING]
> Do not run `docker compose down -v` unless you want to delete your PostgreSQL data, Redis cache, and Maven `.m2` volume.

---

## 8. Project Layout

```text
quickkart/
├── pom.xml                                  # Parent POM (Spring Boot 3.3.0, Java 17)
├── docker-compose.yml                       # Dev stack (product-service, product-db, user-db, redis)
├── common-module/
│   └── src/main/
│       ├── resources/application-common.yaml
│       └── java/com/quickkart/
│           ├── common/
│           │   ├── config/ (CommonCacheProperties, CommonRedisConfig, CommonTraceProperties)
│           │   ├── errorResponse/ (ErrorResponse, ErrorResponseBuilder)
│           │   ├── exception/ (ApiException, CommonPersistenceExceptionHandler, GlobalExceptionHandler)
│           │   ├── filter/TraceIdFilter.java
│           │   └── service/CommonCacheService.java
│           └── resources/ (HttpCode, HttpStatus, Message)
├── product-service/
│   ├── Dockerfile                           # Production fat-JAR image
│   ├── Dockerfile.dev                       # Dev live-reload image
│   ├── dev-entrypoint.sh                    # Polling compiler + spring-boot:run
│   └── src/main/java/com/example/productService/
│       ├── ProductServiceApplication.java
│       ├── config/ProductCacheProperties.java
│       ├── controller/ProductController.java
│       ├── entity/Product.java
│       ├── exception/PersistenceExceptionHandler.java
│       ├── repository/ProductRepository.java
│       ├── request/ProductRequest.java
│       ├── response/ProductResponse.java
│       ├── service/ProductService.java
│       └── serviceImpl/ProductServiceImpl.java
└── user-service/
    └── src/main/java/com/example/UserService/UserServiceApplication.java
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
