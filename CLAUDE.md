# CLAUDE.md — rules for working on buy-02

buy-02 is a school e-commerce project: Spring Boot microservices (`ecommerce-platform/`) and an Angular front end
(`frontend/`, Angular 22; the CLI needs Node.js ≥ 22.22.3). Read [README.md](README.md) and [docs/](docs/) before changing anything.

## How to work with the user

- **Discuss before changing.** Don't create, move or edit files on your own initiative. Propose, wait for a
  decision, then apply only what was agreed.
- **One topic and one question per message.** Keep explanations short and give a recommendation.
- **Never run `git add`, `git commit` or `git push`.** When asked, give a short one-line commit message only;
  the user commits.
- Report results honestly: say what was tested, what failed and what was skipped.

## Architecture

- Decisions are recorded in [docs/DECISIONS.md](docs/DECISIONS.md) (ADR-001 … ADR-025). Follow them; changing one
  needs the user's agreement first.
- The data model in [docs/DATA-MODEL.md](docs/DATA-MODEL.md) is agreed. buy-02 extends it; every new field or
  collection needs the user's agreement first.
- Requirements: [docs/REQUIREMENTS.md](docs/REQUIREMENTS.md).
- **The plan is [docs/ROADMAP.md](docs/ROADMAP.md): read it first in a new session.** It says what is done, what comes
  next, and what is agreed or still a proposal. Update it when any of that changes.
- API paths start with `/api` and are owned by each service (ADR-007).

## Code

- Java 21, Spring Boot 3.5.16, Spring Cloud 2025.0.3. Match the style of the surrounding code.
- **Formatting:** after changing any `.java` file, run `ecommerce-platform/format.sh`. It applies the shared
  profile `ecommerce-platform/eclipse-formatter.xml`, the same one VS Code uses for `Ctrl+Shift+I`.
- Errors go through each service's global exception handler (JSON body, correct 4xx code, no unhandled 5xx).
- Build and run commands: [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

## Secrets

- Secrets live only in the git-ignored `.env` at the repo root. Never commit it, never print its values.
- Document every new variable in `.env.example` (placeholder value + how to generate it).
- No default values for secrets in `application.properties`.

## Docs

- After a change, update the affected docs, at least [docs/ROADMAP.md](docs/ROADMAP.md) (done / known issues),
  plus API, ARCHITECTURE or README when they are affected.

## CI/CD and code quality

- The main repository is https://github.com/GiannisPap29/buy-02 (public); zone01 receives `main` for submission. A push
  to GitHub `main` is built **and deployed** to https://localhost.
- One name everywhere: `buy-02` (images, Compose projects, Jenkins job, SonarQube projects and gate).
- Decisions: ADR-012 … ADR-022. Setup and pitfalls: [jenkins/README.md](jenkins/README.md),
  [sonarqube/README.md](sonarqube/README.md), [github-runner/README.md](github-runner/README.md).
- Jenkins is configured as code (`jenkins/controller/casc.yaml`), SonarQube by `sonarqube/setup.sh`. Change those files,
  not the UI.
- Pipeline: the root `Jenkinsfile`. Every branch is tested and analysed (a red quality gate fails the build); only
  `main` is deployed. Validate a change with Jenkins' linter first (command in [jenkins/README.md](jenkins/README.md)).
- Secrets are files in the git-ignored `jenkins/`, `sonarqube/` and `github-runner/` `secrets/` folders and `.env`
  files; never print or commit them.
- Start order: SonarQube → Jenkins → GitHub runner.
- Keep `.github/workflows/jenkins.yml` `push`-only with no checkout (self-hosted runner).
- Review process (ADR-021): suggest a branch and a pull request for every change; never suggest a direct push to `main`.

## Local testing notes

- Use `mongo:8.2`: `mongo:8.0` doesn't start on Linux kernel 6.19+ (MongoDB bug SERVER-121912). The root
  `docker-compose.yml` already uses 8.2 and publishes 27017 / 27018 / 27019 / 27020, so throwaway test containers need
  other ports.
