# Architecture

This document separates **what exists in code today** (section 1) from the **agreed target architecture**
(section 2). The reasoning behind each choice is in [DECISIONS.md](DECISIONS.md).

---

## 1. Current state (code today)

```mermaid
flowchart LR
    Client["HTTP client"]
    DS["discovery<br/>Eureka :8761"]
    GW["gateway<br/>:8080 (JWT check)"]
    US["user-service<br/>:8081"]
    PS["product-service<br/>:8082"]
    MS["media-service<br/>:8083"]
    OS["order-service<br/>:8084"]
    MU[("mongo-users<br/>:27017")]
    MP[("mongo-products<br/>:27018")]
    MM[("mongo-media<br/>:27019")]
    MO[("mongo-orders<br/>:27020")]
    K{{"Kafka :9092<br/>(optional locally)"}}
    R2[("Cloudflare R2")]
    Client --> GW
    GW --> US & PS & MS & OS
    US --> MU
    PS --> MP
    MS --> MM
    OS --> MO
    MS --> R2
    MS -- "owner check" --> PS
    OS -- "price and stock" --> PS
    US -- "avatar ownership: forwarded JWT" --> MS
    PS -- "PRODUCT_CREATED / PRODUCT_DELETED" --> K
    MS -- "IMAGE_UPLOADED / IMAGE_DELETED" --> K
    K --> MS & PS
    US & PS & MS & OS & GW -. registers .-> DS
```

| Module | What it does today | Known issues |
|---|---|---|
| `discovery` | Eureka server on port 8761 | – |
| `gateway` | Port 8080. Validates JWTs (Spring OAuth2 resource server, HS256, secret from `JWT_SECRET`); public `/api/auth/**` and `/actuator/health`; routes `/api/auth/**`, `/api/me` → `lb://user-service` `/api/products/**` (public `GET`) → `lb://product-service` and `/api/media/**` (public `GET` of images) → `lb://media-service`, `/api/cart/**` → `lb://order-service`; CORS for the Angular dev server (`CORS_ALLOWED_ORIGINS`); JSON 401/403; Eureka from `EUREKA_URL` | – |
| `user-service` | Port 8081. `POST /api/auth/register`, `POST /api/auth/login`, `GET/PUT /api/me`; BCrypt hashing; unique email index; `JwtService` creates tokens (`sub` = userId, claims `email` and `role`, 24 h); validates JWTs; JSON errors, including 401/403 from the security filters | – |
| `product-service` | Port 8082. Product CRUD (public reads, SELLER writes, owner-only update/delete); publishes `PRODUCT_CREATED` and `PRODUCT_DELETED`; keeps `imageUrls` from `IMAGE_UPLOADED` / `IMAGE_DELETED` | – |
| `media-service` | Port 8083. Image upload/serve/delete, ADR-011 validation, files in Cloudflare R2; publishes `IMAGE_UPLOADED` / `IMAGE_DELETED`; consumes `PRODUCT_DELETED` and `PRODUCT_CREATED` (audit) | – |
| `order-service` | Port 8084. The client's cart (CLIENT only); reads names, prices and stock live from product-service | – |
| `docker-compose.yml` (root) | The 6 services, `mongo-users`, `mongo-products`, `mongo-media`, `mongo-orders` (`mongo:8.2`), `kafka` (KRaft), `nginx` (HTTPS :443, the only published port, serves the Angular build; `docker-compose.dev.yml` publishes more for local runs) | gateway may return 503 for ~30 s after start-up (Eureka caches) |
| `ecommerce-platform/pom.xml` | Parent + aggregator (ADR-002) | Defines all versions once; `mvn package` builds every module |

---

## 2. Target architecture (agreed)

### 2.1 Overview

```mermaid
flowchart LR
    Browser["Browser / Postman"]
    subgraph Docker["Docker network (private)"]
        NG["frontend<br/>nginx + Angular<br/>HTTPS :443"]
        GW["gateway"]
        DS["discovery<br/>(Eureka)"]
        US["user-service"]
        PS["product-service"]
        MS["media-service"]
        OS["order-service"]
        MU[("mongo-users")]
        MP[("mongo-products")]
        MM[("mongo-media")]
        MO[("mongo-orders")]
        K{{"kafka"}}
    end
    R2[("Cloudflare R2<br/>image files")]

    Browser == "HTTPS (only published port)" ==> NG
    NG -- "/api/**" --> GW
    GW --> US & PS & MS & OS
    US --> MU
    PS --> MP
    MS --> MM
    OS --> MO
    MS --> R2
    MS -- "REST: who owns product X?" --> PS
    OS -- "REST: price and stock" --> PS
    US -- "REST: validate avatar with seller JWT" --> MS
    PS -- "PRODUCT_CREATED / PRODUCT_DELETED" --> K
    K -- "PRODUCT_CREATED / PRODUCT_DELETED" --> MS
    MS -- "IMAGE_UPLOADED / IMAGE_DELETED" --> K
    K -- "IMAGE_UPLOADED / IMAGE_DELETED" --> PS
    GW & US & PS & MS & OS -. register / lookup .-> DS
```

### 2.2 Services

| Service | Responsibility | Database | Decision |
|---|---|---|---|
| `discovery` | Eureka registry: services register and find each other by name | – | – |
| `gateway` | The only backend entry point: routing, CORS, JWT validation | – | ADR-003, ADR-007 |
| `user-service` | Register, login (issues the JWT), `GET/PUT /api/me` (avatar URL) | `mongo-users` | ADR-003 |
| `product-service` | Product CRUD; seller-only writes, owner-only update and delete; publishes `PRODUCT_CREATED` / `PRODUCT_DELETED`; `imageUrls` from image events | `mongo-products` | ADR-006 |
| `media-service` | Image upload, serving and delete (product images and avatars); validation; files in R2 | `mongo-media` | ADR-005, ADR-011 |
| `order-service` | Cart; later orders and statistics | `mongo-orders` | ADR-025 |

Data model: [DATA-MODEL.md](DATA-MODEL.md). API paths: [ADR-007](DECISIONS.md#adr-007--api-path-convention).

### 2.3 Containers

`docker compose up` (with `docker-compose.yml` at the repo root, per ADR-001) starts:

| # | Container | Role | Published port |
|---|---|---|---|
| 1 | `discovery` | Eureka service registry | – |
| 2 | `gateway` | API gateway | – |
| 3 | `user-service` | users, auth, profile | – |
| 4 | `product-service` | products | – |
| 5 | `media-service` | images (files stored in Cloudflare R2, outside Docker) | – |
| 6 | `order-service` | cart | – |
| 7 | `mongo-users` | database of user-service ([ADR-004](DECISIONS.md#adr-004--database-per-service)) | – |
| 8 | `mongo-products` | database of product-service | – |
| 9 | `mongo-media` | database of media-service | – |
| 10 | `mongo-orders` | database of order-service | – |
| 11 | `kafka` | single broker, KRaft mode ([ADR-006](DECISIONS.md#adr-006--asynchronous-events-kafka)) | – |
| 12 | `frontend` | nginx: serves Angular and forwards `/api/**` to the gateway; HTTPS ([ADR-008](DECISIONS.md#adr-008--https)) | **443** |

### 2.4 Communication

| Type | Where | Example |
|---|---|---|
| HTTPS | Browser → nginx | every page and API call |
| HTTP (private network) | nginx → gateway → services | `/api/products` → product-service |
| REST (via Eureka) | media-service → product-service | ownership check before uploading or deleting a product image |
| REST (via Eureka) | order-service → product-service | names, prices and stock for the cart; 503 when product-service is down |
| REST (via Eureka) | user-service → media-service | validate avatar existence, type and uploader before profile update; forwards the seller's JWT; fails closed with 404/503 |
| Kafka event | product-service → media-service | `PRODUCT_DELETED` → delete that product's images; `PRODUCT_CREATED` → audit log |
| Kafka event | media-service → product-service | `IMAGE_UPLOADED` / `IMAGE_DELETED` → add / remove the URL in `Product.imageUrls` |
| S3 API | media-service → Cloudflare R2 | store, read and delete image files |

### 2.5 Security

| Concern | How | Decision |
|---|---|---|
| Login | user-service checks the password (BCrypt) and issues a JWT (`sub` = userId, `email`, `role`, 24 h) | ADR-003 |
| Token validation | gateway **and** each service validate the JWT with Spring's OAuth2 resource server (HS256, shared `JWT_SECRET`) | ADR-003 |
| Roles and ownership | each service: SELLER required for writes; `product.userId == token.sub` | ADR-003 |
| Exposure | only nginx publishes a port; everything else is private | ADR-003, ADR-008 |
| HTTPS | self-signed certificate at nginx; plain HTTP inside the private network | ADR-008 |
| Uploads | JPEG/PNG/GIF/WEBP only, ≤ 2 MB, magic-byte check, generated file names | ADR-011 |
| Secrets | JWT secret, R2 keys and DB credentials come from a git-ignored `.env` | ADR-005 |
| CORS | configured at the gateway | brief |

### 2.6 Other requirements (from the brief)

- Every service exposes `/actuator/health`.
- Status codes: 400 for invalid input, file type or size; 401/403; 404. No unhandled 5xx (global exception handlers).
- MongoDB for data; image files **not** in the database (Cloudflare R2).

---

## 3. Decision summary

| ADR | Decision |
|---|---|
| [001](DECISIONS.md#adr-001--monorepo-layout) | Keep `ecommerce-platform/`, add `frontend/`, put `docker-compose.yml` at the repo root |
| [002](DECISIONS.md#adr-002--maven-build-structure) | The root pom becomes the parent: versions defined once, one build command |
| [003](DECISIONS.md#adr-003--authentication--token-propagation) | JWT validated at the gateway **and** in every service; `sub` = userId |
| [004](DECISIONS.md#adr-004--database-per-service) | One MongoDB container per service |
| [005](DECISIONS.md#adr-005--image-storage) | Image files in Cloudflare R2 |
| [006](DECISIONS.md#adr-006--asynchronous-events-kafka) | REST + Kafka; events `PRODUCT_DELETED`, `PRODUCT_CREATED`, `IMAGE_UPLOADED`, `IMAGE_DELETED` |
| [007](DECISIONS.md#adr-007--api-path-convention) | `/api/...` paths, owned by each service |
| [008](DECISIONS.md#adr-008--https) | HTTPS at nginx (self-signed); the only published port |
| [009](DECISIONS.md#adr-009--angular-app-structure) | Angular standalone components + Angular Material |
| [010](DECISIONS.md#adr-010--java-version) | Java 21 |
| [011](DECISIONS.md#adr-011--image-upload-validation) | Images: JPEG/PNG/GIF/WEBP only, ≤ 2 MB, magic-byte check |

---

## 4. CI/CD pipeline

Built and verified on 2026-11-13/14 (ADR-012 … ADR-017; ADR-016 withdrawn). Details: [jenkins/README.md](../jenkins/README.md).

```mermaid
flowchart LR
    Push["git push<br/>(GitHub)"] --> Trig["GitHub Actions runner /<br/>branch scan every 2 min"]
    Trig --> CO["Checkout"]
    CO --> BE["Backend build +<br/>unit tests"] & FE["Frontend tests +<br/>build (Vitest)"]
    BE & FE --> IT["Integration tests<br/>(Testcontainers)"]
    IT --> IMG["Docker images<br/>:BUILD_NUMBER"]
    IMG --> DEP["Deploy<br/>compose up --wait"]
    DEP --> SM["Smoke test<br/>(Newman)"]
    SM -- pass --> ST["Tag :stable"]
    DEP -- fail --> RB["Rollback to :stable"]
    SM -- fail --> RB
    ST & RB --> N["Discord webhook"]
```

| Component | Role | Decision |
|---|---|---|
| Jenkins controller (Docker, port 8090) | Schedules builds, stores reports and credentials; 0 executors | ADR-012 |
| `agent-backend` (SSH agent) | JDK 21, Docker CLI + host socket: Maven, Testcontainers, image build, deploy | ADR-012 |
| `agent-frontend` (SSH agent) | Node 24.15.0: `npm ci`, `ng test`, `ng build` | ADR-012, ADR-017 |
| Deployment target | This machine, Docker Compose project `buy-02-production` | ADR-015 |
| Source / trigger | GitHub (`GiannisPap29/buy-02`); started by the GitHub Actions runner on every push, plus a branch scan every 2 minutes; all branches tested, only `main` deployed | ADR-013, ADR-019 |
| Notifications | Discord channel webhook (secret text credential) | ADR-014 |
