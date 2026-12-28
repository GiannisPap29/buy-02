# buy-02 — E-Commerce Marketplace

A marketplace built as **Spring Boot microservices** with an **Angular** front end. Users register as **CLIENT**
(buy products) or **SELLER** (manage their own products and images).

> **Status:** the base works: accounts, products, images, seller pages, HTTPS, Jenkins pipeline and SonarQube.
> The buy-02 features (search, cart, orders, dashboards) are **not built yet**: see [docs/ROADMAP.md](docs/ROADMAP.md).

## Documentation

| Document | What it covers |
|---|---|
| [buy-02.md](buy-02.md) | The project brief |
| [docs/REQUIREMENTS.md](docs/REQUIREMENTS.md) | The brief as a numbered checklist, with status |
| [docs/ROADMAP.md](docs/ROADMAP.md) | Phases, open decisions, known issues |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Services, containers, communication |
| [docs/DECISIONS.md](docs/DECISIONS.md) | Architecture decisions (ADRs) and why |
| [docs/API.md](docs/API.md) | Endpoints and error codes |
| [docs/DATA-MODEL.md](docs/DATA-MODEL.md) | Database design |
| [docs/DESIGN.md](docs/DESIGN.md) | Frontend design system |
| [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) | Toolchain, build, tests, configuration |
| [postman/](postman/README.md) · [jenkins/](jenkins/README.md) · [sonarqube/](sonarqube/README.md) · [github-runner/](github-runner/README.md) | Setup of each tool |

## Tech stack

Java 21, Spring Boot 3.5.16, Spring Cloud 2025.0.3 (Gateway, Eureka) · MongoDB 8.2, one database per service ·
Kafka 4.0 · Cloudflare R2 for image files · Angular 22 with Angular Material · nginx (HTTPS) · Docker Compose ·
Jenkins and SonarQube.

## Services & ports

In Docker only nginx publishes a port (**443**). The local ports apply when the services run on your machine.

| Service | What it does | Local port |
|---|---|---|
| discovery | Eureka service registry | 8761 |
| gateway | Entry point for `/api/**`: JWT check, routing, CORS | 8080 |
| user-service | Register, login, `GET/PUT /api/me` | 8081 |
| product-service | Product CRUD | 8082 |
| media-service | Image upload, serving, delete | 8083 |
| order-service | The client's cart | 8084 |
| mongo-users / mongo-products / mongo-media / mongo-orders | One MongoDB per service | 27017 / 27018 / 27019 / 27020 * |
| kafka | Events between services | 9092 * |
| nginx | HTTPS, serves the Angular app, forwards `/api/**` to the gateway | – (Docker: **443**) |
| frontend | Angular app | 4200 (`ng serve`) |

\* Published only with `docker-compose.dev.yml`.

## Repository layout

```
buy-02/
├── docker-compose.yml        ← the app: 6 services, 4 MongoDB, Kafka, nginx
├── docker-compose.dev.yml    ← publishes extra ports for local development
├── .env.example              ← template for .env (secrets, git-ignored)
├── ecommerce-platform/       ← backend (Maven modules)
├── frontend/                 ← Angular app
├── nginx/                    ← HTTPS entry point
├── postman/                  ← API collection and environments
├── Jenkinsfile, jenkins/     ← CI/CD pipeline and the Jenkins server
├── sonarqube/                ← code quality server
├── github-runner/, .github/  ← GitHub check, review rules
├── stack.sh                  ← starts SonarQube, Jenkins, the runner and the app in order
└── docs/
```

## Run with Docker (step by step)

You need **git** and **Docker** with Compose v2. Java and Node are not needed. Port 443 must be free.

**1. Clone and create `.env`**

```bash
git clone https://github.com/GiannisPap29/buy-02.git
cd buy-02
cp .env.example .env
```

**2. Fill in `.env`** (git-ignored; never commit it)

| Variable | Value |
|---|---|
| `JWT_SECRET` | `openssl rand -base64 32` |
| `MONGO_ROOT_USERNAME`, `MONGO_ROOT_PASSWORD` | Your choice (letters, digits, `-`, `_`); used when the databases are first created |
| `R2_ENDPOINT`, `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY`, `R2_BUCKET` | Cloudflare R2, step 3 |

The `*_MONGODB_URI` lines are only for running the services without Docker.

**3. Cloudflare R2 values** (ask the team, or use a free account)

1. **R2 Object Storage** → **Create bucket** → its name is `R2_BUCKET`.
2. R2 overview → **Account ID** → `R2_ENDPOINT=https://<account-id>.r2.cloudflarestorage.com` (no bucket name).
3. **Manage API tokens** → **Create Account API token**, *Object Read & Write* for that bucket →
   `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY`.

With wrong values the app starts, but image uploads return 503.

**4. Start**

```bash
docker compose up -d --build --wait
```

It returns when every container is healthy. The API can answer 503 for about 30 s more, until the gateway sees all
services.

**5. Use it:** <https://localhost>. The certificate is self-signed: accept the browser warning once, or use
`curl -k https://localhost/api/products`.

**6. Stop**

```bash
docker compose down        # keeps the data
docker compose down -v     # also deletes the databases and the certificate
```

## Run locally (development)

Needs JDK 21, Docker and Node.js **≥ 22.22.3** or **≥ 24.15**. In `.env`, the `*_MONGODB_URI` lines must use the
`MONGO_ROOT_*` credentials.

```bash
# databases and Kafka
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d mongo-users mongo-products mongo-media mongo-orders kafka

# services, each in its own terminal, discovery first
cd ecommerce-platform
./mvnw -f discovery/pom.xml spring-boot:run      # then user-service, product-service, media-service, order-service, gateway

# frontend: http://localhost:4200, /api goes to the gateway on :8080
cd frontend && npm ci && npm start
```

## Tests

| What | Command | Needs |
|---|---|---|
| Backend unit | `cd ecommerce-platform && ./mvnw test -Dtest='!*IntegrationTest' -Dsurefire.failIfNoSpecifiedTests=false` | JDK 21 |
| Backend unit + integration | `cd ecommerce-platform && ./mvnw test` | JDK 21, Docker |
| Frontend unit | `cd frontend && npm test -- --watch=false` | Node.js |
| API flows | [Postman / Newman](postman/README.md) | the app running |

## Set up everything from a fresh clone

The app plus SonarQube, Jenkins and the GitHub runner. Jenkins builds <https://github.com/GiannisPap29/buy-02>, so `main`
must be pushed there first.

You also need `openssl`, `ssh-keygen`, `curl`, `python3`, the GitHub CLI signed in with admin rights on the repository
(`gh auth login`), a Discord webhook, `vm.max_map_count` ≥ 524288 (`sudo sysctl -w vm.max_map_count=524288`) and free
ports 443, 8090 and 9000.

1. Clone the repository.
2. Create and fill in `.env` ([above](#run-with-docker-step-by-step), steps 2 and 3).
3. Run `./stack.sh setup`. It creates the settings files, then stops and lists the values you must set.
4. Set `SONAR_ADMIN1_ID` / `SONAR_ADMIN2_ID` in `sonarqube/.env` and `JENKINS_ADMIN1_ID` / `JENKINS_ADMIN2_ID` in
   `jenkins/.env`, and write the webhook URL to `jenkins/secrets/discord_webhook`.
5. Run `./stack.sh setup` again. It starts SonarQube, Jenkins and the runner; Jenkins then deploys `main`.

| Part | Where | Passwords |
|---|---|---|
| App | <https://localhost> | – |
| Jenkins | <http://localhost:8090> | `jenkins/secrets/` |
| SonarQube | <http://localhost:9000> | `sonarqube/secrets/` |

Daily use: `./stack.sh start`, `./stack.sh stop`, `./stack.sh status`. Don't also run the app by hand: both use
port 443.

## CI/CD pipeline

```
every branch:  build + unit tests (backend ∥ frontend) → integration tests → SonarQube quality gate
main only:     Docker images → deploy → smoke test (Newman) → mark as :stable
on failure:    redeploy the last :stable images
always:        one Discord message; main is also analysed every night, without a deploy
```

## How changes reach `main` (review process)

1. Work on a branch and open a pull request.
2. The check `jenkins` must be green (tests and SonarQube gate).
3. The other team member reviews and approves ([CODEOWNERS](.github/CODEOWNERS)).
4. Merge.

The matching GitHub rules are in [.github/branch-protection.json](.github/branch-protection.json) and have to be
applied once to the GitHub repository:

```bash
gh api -X PUT repos/GiannisPap29/buy-02/branches/main/protection --input .github/branch-protection.json
```
