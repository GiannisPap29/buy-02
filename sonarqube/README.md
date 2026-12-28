# sonarqube/ — SonarQube for buy-02 (ADR-018)

SonarQube **Community Build** `26.11.0.134175` with **PostgreSQL 18.7** in Docker, configured by `setup.sh` through
the Web API. Reasoning:
[ADR-018](../docs/DECISIONS.md#adr-018--sonarqube-hosting-and-security).

| File | What it is |
|---|---|
| `docker-compose.yml` | Compose project `buy-02-sonarqube`: `sonarqube` (UI on `127.0.0.1:9000`) and `db` (not published); named volumes; network `buy-02-sonarqube` (the Jenkins agents join it) |
| `setup.sh` | Creates the secrets, starts the stack, configures SonarQube. Safe to run again: it only adds what is missing |
| `.env.example` | Template for the git-ignored `sonarqube/.env`: the two team admin user names (not secret) |
| `secrets/` | Git-ignored, created by `setup.sh`, mode 600 (see below) |

## Start

You need Docker with Compose v2, `openssl`, `python3`, and `vm.max_map_count ≥ 524288` on the host
(`sysctl vm.max_map_count`; if lower: `sudo sysctl -w vm.max_map_count=524288`). SonarQube uses about 2 GB of RAM.

```bash
./sonarqube/setup.sh          # first run: creates sonarqube/.env and stops
# edit sonarqube/.env: SONAR_ADMIN1_ID, SONAR_ADMIN2_ID (one per team member)
./sonarqube/setup.sh          # creates the secrets, starts SonarQube (~1 min), configures it
```

Open <http://localhost:9000> and sign in with your user name and the password from
`sonarqube/secrets/admin1_password` (or `admin2_password`).

```bash
docker compose -f sonarqube/docker-compose.yml ps        # health
docker compose -f sonarqube/docker-compose.yml down      # stop; keeps all data (volumes)
docker compose -f sonarqube/docker-compose.yml up -d --wait
docker compose -f sonarqube/docker-compose.yml down -v   # also deletes users, projects and analyses
```

After `down -v` run `./sonarqube/setup.sh` again, and delete `secrets/token_*` first so new tokens are created; then
restart Jenkins so it reads them (`docker compose -f jenkins/docker-compose.yml up -d --force-recreate jenkins`).

Start SonarQube **before Jenkins**: Jenkins' agents join the network `buy-02-sonarqube`.

## What `setup.sh` configures

| Setting | Value | Why |
|---|---|---|
| Built-in `admin` | default `admin`/`admin` replaced by `secrets/admin_password` | the default password is public; used by `setup.sh` only |
| Sign-in | *Force user authentication* on | anonymous visitors see only the login page (API: 401) |
| New projects | **private** | only users with *Browse* see them |
| Global permissions of `sonar-users` (every signed-in user) | `scan` and `provisioning` **removed** (SonarQube grants them by default) | a signed-in user can't upload analyses or create projects |
| Default permission template | `sonar-users`: *Browse*, *See source code* only; `issueadmin` and `securityhotspotadmin` moved to `sonar-administrators` | changing an issue's status or marking a hotspot safe changes the results: admins only |
| Users | the two team admins (group `sonar-administrators`) and the demo `viewer` (read only) | one account per person, like Jenkins |
| Projects | `buy-02-backend`, `buy-02-frontend` (main branch `main`), *Execute Analysis* for `sonar-administrators` | backend (Maven scanner) and frontend (CLI scanner) are analysed separately |
| Tokens | one **project analysis token** per project, owned by `admin` | a token can only analyse its own project (Jenkins, `main` builds) |
| Quality gate | **`buy-02`**, the default: all code — no reliability or security issue, all hotspots reviewed; new code — the Sonar way conditions | the pipeline fails when SonarQube finds a bug or vulnerability |
| `jenkins-ci` | technical user: global *Execute Analysis* + *Create Projects* only; the permission template makes a project's creator its admin | Jenkins analyses other branches into `…-branch-<name>` projects and deletes them when the branch is gone |

## Secrets (`sonarqube/secrets/`, git-ignored)

| File | Used for |
|---|---|
| `db_password` | PostgreSQL user `sonar`; read by both containers from `/run/secrets` (never in an environment variable of the compose file) |
| `admin_password` | built-in `admin` (setup only) |
| `admin1_password`, `admin2_password` | the team admins |
| `viewer_password` | the demo `viewer` |
| `token_buy-02-backend`, `token_buy-02-frontend` | analysis tokens: Jenkins credentials `sonar-token-buy-02-*` (`main`) |
| `jenkins_ci_password`, `token_jenkins_ci` | technical user `jenkins-ci` (the password is never used to sign in); Jenkins credential `sonar-token-ci` (branches) |

`setup.sh` passes logins to `curl` on stdin, so no password appears in the process list or the output.

## Reviewed findings

The first analysis (2026-12-02) was cleaned up to 0 issues. These findings were kept on purpose:

| Finding | Why it stays |
|---|---|
| `java:S4502`, CSRF protection disabled (each service's `SecurityConfig`) | The APIs are stateless and accept only a JWT in the `Authorization` header, never a cookie. A forged cross-site request carries no credentials. The exception is in the root `pom.xml`, for `**/config/SecurityConfig.java` only |
| About 12 % duplicated backend code | Services share no code by design (ADR-003, ADR-004), so classes such as `ErrorResponse` repeat. The gate still limits duplication in **new** code to 3 % |
| Duplication in `SecurityConfig`, `JsonAuthErrorHandler` and `GlobalExceptionHandler` is not counted (agreed 2026-12-28) | Every service needs its own copy, so each new service would turn the gate red. The exception is `sonar.cpd.exclusions` in the root `pom.xml`, for these three classes only; all other rules still check them |

Community Build analyses one branch per project, so other branches get their own `…-branch-<name>` project. Gateway and
discovery have no tests and count as uncovered.
