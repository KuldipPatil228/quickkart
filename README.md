# QuickKart Developer Guide

Multi-module Spring Boot (`3.3.0`, Java `17`) microservices project with a live-reloading Docker development setup.

---

## 1. Project Structure

| Module / File | Role | Status |
| :--- | :--- | :--- |
| [pom.xml](pom.xml) | Parent Maven POM (`quickkart-parent`, Spring Boot `3.3.0`, Java `17`) | Active |
| [common-module](common-module/pom.xml) | Shared exceptions, `GlobalExceptionHandler`, `ErrorResponse`, status/message constants | Active |
| [product-service](product-service/pom.xml) | Product REST API (`port 8001`), Swagger UI, in-memory store, `spring-boot-devtools` | Active |
| [user-service](user-service/pom.xml) | User service skeleton configured for PostgreSQL (`localhost:5433`), `spring-boot-devtools` | Skeleton |
| [docker-compose.yml](docker-compose.yml) | Dev Docker Compose config with live code and Maven cache volumes | Active |
| [product-service/Dockerfile.dev](product-service/Dockerfile.dev) | Dev image (`maven:3.9-eclipse-temurin-17`) that runs code from mounted volumes | Active (Dev) |
| [product-service/dev-entrypoint.sh](product-service/dev-entrypoint.sh) | Startup installer, source watcher, incremental compiler, and `spring-boot:run` launcher | Active (Dev) |
| [product-service/Dockerfile](product-service/Dockerfile) | Production runtime image (`eclipse-temurin:17-jre-alpine`) using packaged `app.jar` | Production only |

---

## 2. How Live Development Works (Flow)

Instead of baking code into a JAR image on every edit, your local folder is mounted into the container (`Volumes`) and compiled incrementally inside Docker.

```mermaid
flowchart LR
    A["Edit & Save Code on Laptop (Ctrl+S)"] --> B["Bind Mount (.:/app) updates inside Docker"]
    B --> C["dev-entrypoint.sh polling loop detects change"]
    C --> D{"Which module changed?"}
    D -->|"product-service/src"| E["mvn -o -pl product-service compile"]
    D -->|"common-module/src"| F["mvn -o -pl product-service -am compile"]
    E --> G["target/classes updated"]
    F --> G
    G --> H["spring-boot-devtools restarts app in same container (:8001)"]
```

### Why this works on Windows

* **Polling watcher instead of `inotify`:** [dev-entrypoint.sh](product-service/dev-entrypoint.sh) checks source timestamps every second because Linux `inotify` inside Docker Desktop (WSL2) can miss Windows host file saves.

* **Persistent Maven cache:** `maven-repo:/root/.m2` in [docker-compose.yml](docker-compose.yml) keeps downloaded dependencies across container restarts.

* **Multi-module classpath:** `product-service` and `user-service` configure `<additionalClasspathElements>` for `../common-module/target/classes`, and Compose sets `SPRING_DEVTOOLS_RESTART_ADDITIONAL_PATHS=/app/common-module/target/classes`.

---

## 3. Prerequisites

* **Docker Desktop** (with Docker Compose v2)

* **Java 17** (required only if running Maven commands directly on your laptop)

* **IDE Setup (VS Code / Antigravity):**
  * If using **Java and Kotlin by IntelliJ IDEA** (`JetBrains.intellij-server`), activate it via Status Bar or `Ctrl+Shift+P` -> `Java and Kotlin by IntelliJ IDEA: Manage License` (30-day Anonymous Trial or JetBrains Account).
  * Disable other Java language extensions (such as Microsoft's Extension Pack for Java) to avoid conflicts.

---

## 4. Running in Docker (Recommended Dev Workflow)

Always run Docker and Maven commands from the **root folder** (`D:\Project\quickkart`).

### First-time setup (or after editing `Dockerfile.dev` / `dev-entrypoint.sh`)

```powershell
cd D:\Project\quickkart
docker compose up --build
```

* `--build` replaces any old cached image with [Dockerfile.dev](product-service/Dockerfile.dev). It does **not** bake your Java code into the image.

* The first boot downloads Maven dependencies into the `maven-repo` Docker volume.

### Daily development commands

| Task | Command |
| :--- | :--- |
| **Start in foreground (see live logs)** | `docker compose up` |
| **Start in background** | `docker compose up -d` |
| **Follow logs in background mode** | `docker compose logs -f product-service` |
| **Edit Java or YAML code** | Just save (`Ctrl+S`). Container auto-compiles and hot-reloads. |
| **After adding a dependency in `pom.xml`** | `docker compose restart` |
| **Stop containers (keep Maven cache)** | `docker compose down` |

> **Important:** Do not run `docker compose down -v` unless you want to delete the cached `maven-repo` volume and re-download Maven dependencies.

---

## 5. Running Locally Without Docker (Alternative)

If you want to run Spring Boot directly on your laptop with `mvnw.cmd`:

1. Go to the root folder (PowerShell requires `.\` before `mvnw.cmd`):

```powershell
cd D:\Project\quickkart
```

2. Install parent and `common-module` into your local `.m2` repo:

```powershell
.\mvnw.cmd -pl common-module -am install -DskipTests
```

3. Run `product-service`:

```powershell
.\mvnw.cmd -pl product-service spring-boot:run
```

4. To compile both services locally without running them:

```powershell
.\mvnw.cmd -pl product-service,user-service -am test-compile
```

---

## 6. Service Details & API Endpoints

### `product-service` (Port `8001`)

* **Base URL:** `http://localhost:8001`

* **Swagger UI:** `http://localhost:8001/swagger-ui.html`

* **OpenAPI JSON:** `http://localhost:8001/v3/api-docs`

* **Storage:** Currently in-memory (`ArrayList` + `AtomicLong` in `ProductService`). Database and Redis dependencies are commented out in [product-service/pom.xml](product-service/pom.xml) and [product-service/src/main/resources/application.yaml](product-service/src/main/resources/application.yaml).

| Method | Endpoint | Description | Notes |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/products` | Create a product (`201 Created`) | Validates `name` (`@NotBlank`), `price` (`@Positive`), `stock` (`@Min(0)`) |
| `GET` | `/api/products` | List all products | Returns JSON list |
| `GET` | `/api/products/{id}` | Get one product by ID | Throws `ApiException` (`404`) via `GlobalExceptionHandler` if missing |
| `PUT` | `/api/products/{id}` | Update a product by ID | Validates request body |
| `DELETE` | `/api/products/{id}` | Delete a product (`204 No Content`) | Removes matching ID from memory |

### `user-service`

* **Config:** Expects PostgreSQL at `${USER_DB_URL:jdbc:postgresql://localhost:5433/quickkart_users}` (see [user-service/src/main/resources/application.yaml](user-service/src/main/resources/application.yaml)).

* **Status:** Currently contains only `UserServiceApplication` (no controllers or Docker service wired yet).

---

## 7. Production Build Process

When building a deployable JAR image (not for live development):

1. Package the JAR from the root folder:

```powershell
.\mvnw.cmd clean package -DskipTests
```

2. Build the production image using [product-service/Dockerfile](product-service/Dockerfile):

```powershell
docker build -f product-service/Dockerfile -t quickkart-product-service:prod ./product-service
```

3. Run the production container:

```powershell
docker run --rm -p 8001:8001 quickkart-product-service:prod
```

---

## 8. Troubleshooting & Known Repo Notes

### Common errors

| Error | Cause | Fix |
| :--- | :--- | :--- |
| `mvnw.cmd : The term 'mvnw.cmd' is not recognized` | Running from a subfolder (like `user-service`) or missing `.\` in PowerShell | `cd D:\Project\quickkart` and run `.\mvnw.cmd ...` |
| `Error: Unable to access jarfile app.jar` | Docker reused an old cached production image | Run `docker compose up --build` once |
| Hot reload does not trigger after editing `pom.xml` | DevTools cannot load new JAR dependencies dynamically | Run `docker compose restart` |

### Repo notes to keep in mind

* **Commented DB/Redis in `docker-compose.yml`:** If you uncomment `user-db`, `product-db`, `redis`, and their volume names (`user-db-data`, `product-db-data`, `redis-data`), place the services under `services:` (2-space indent) and the volume names under `volumes:` (2-space indent).

* **`user-service` exception scanning:** [UserServiceApplication.java](user-service/src/main/java/com/example/UserService/UserServiceApplication.java) does not yet include `scanBasePackages = {"com.example", "com.quickkart"}`, which is needed to pick up `GlobalExceptionHandler` from `common-module`.

* **`TraceIdFilter.java`:** Currently empty and inside `common-module/src/main/java/com/quickkart/common/ filter/` (folder name starts with a space).
