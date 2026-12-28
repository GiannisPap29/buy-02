# Jenkins

The Jenkins server for buy-02's CI/CD pipeline: one controller and two build agents in Docker, on this machine,
configured entirely as code. Reasoning:
[ADR-012](../docs/DECISIONS.md#adr-012--jenkins-hosting-agents-and-security).

| Container | Image | Role |
|---|---|---|
| `buy-02-jenkins` | `jenkins/jenkins:2.580.2-lts-jdk21` + plugins + JCasC | Controller: UI on <http://localhost:8090>, **0 executors** |
| `buy-02-jenkins-agent-backend` | `jenkins/ssh-agent:9.2.0-jdk21` + Docker CLI/Compose | Labels `maven docker deploy`: Maven, Testcontainers, image builds, deployment |
| `buy-02-jenkins-agent-frontend` | `jenkins/ssh-agent:9.2.0-jdk21` + Node.js 24.15.0 | Label `node`: Angular tests and build |

The controller starts the agents over SSH, inside the private Docker network. Only the UI is published, and only
on `127.0.0.1`.

## Files

| File | What it is |
|---|---|
| `docker-compose.yml` | The three containers, their volumes and the secret files |
| `controller/Dockerfile` | Controller image: LTS + plugins + `casc.yaml`, no setup wizard |
| `controller/plugins.txt` | Plugins with pinned versions |
| `controller/casc.yaml` | Configuration as Code: users, permissions, agents, credentials (no secret values) |
| `agent-backend/Dockerfile`, `agent-frontend/Dockerfile` | Agent images |
| `setup.sh` | One-time setup: creates `.env` and `secrets/` |
| `.env.example` | Non-secret settings (user names, docker group id, agents' public key) |
| `.env`, `secrets/` | Created by `setup.sh`, **git-ignored** |

## Start

Full fresh-clone setup with every value to fill in: root
[README → Set up everything from a fresh clone](../README.md#set-up-everything-from-a-fresh-clone).

You need Docker with Compose v2, and the application's `.env` at the repo root (see the root
[README](../README.md#run-with-docker-step-by-step)); Jenkins stores it as the `buy-02-env` credential for the
deployment.

```bash
./jenkins/setup.sh                                          # once
# edit jenkins/.env: JENKINS_ADMIN1_ID, JENKINS_ADMIN2_ID
# put the Discord webhook URL in jenkins/secrets/discord_webhook
docker compose -f jenkins/docker-compose.yml up -d --build
```

Open <http://localhost:8090> and sign in. There is no setup wizard and no sign-up page.

```bash
docker compose -f jenkins/docker-compose.yml ps        # health
docker compose -f jenkins/docker-compose.yml down      # stop, keeps Jenkins' data and the agents' SSH host keys (volumes)
docker compose -f jenkins/docker-compose.yml down -v   # also deletes the build history and the host keys
```

After changing `casc.yaml`, `plugins.txt` or a secret file, rebuild/restart:
`docker compose -f jenkins/docker-compose.yml up -d --build`. JCasC applies `casc.yaml` on every start, so changes
made by hand in the UI are overwritten by the file.

## The pipeline job

`casc.yaml` also creates the **multibranch** job `buy-02` (Job DSL): it scans the public GitHub repository
(`GiannisPap29/buy-02`, ADR-019) every 2 minutes without a credential and runs the root [`Jenkinsfile`](../Jenkinsfile) for every branch that has one.
A new commit or branch starts a build at the next scan; **Scan Multibranch Pipeline Now** on the job page scans
immediately.

To look at a build, open it and click **Stages** (Pipeline Graph View plugin): stages that never ran after a failure
are shown as *skipped*. The older *Stage View* on the branch page paints them red, as if they had failed.

## Validate the Jenkinsfile before pushing

Jenkins checks the declarative syntax without running anything (admin user and password as in `jenkins/secrets/`):

```bash
U=<admin-user>; P="$U:$(cat jenkins/secrets/admin1_password)"; J=http://localhost:8090
CRUMB=$(curl -s -u "$P" -c /tmp/jenkins.cookies "$J/crumbIssuer/api/json" | python3 -c "import sys,json;d=json.load(sys.stdin);print(d['crumbRequestField']+':'+d['crumb'])")
curl -s -u "$P" -b /tmp/jenkins.cookies -H "$CRUMB" -X POST -F "jenkinsfile=<Jenkinsfile" "$J/pipeline-model-converter/validate"
# -> "Jenkinsfile successfully validated."
```

## Accounts and permissions

Jenkins' own user database; **sign-up is off** and **anonymous users get nothing** (only the login page).

| Account | Password file | Permissions |
|---|---|---|
| `JENKINS_ADMIN1_ID`, `JENKINS_ADMIN2_ID` (one per team member) | `secrets/admin1_password`, `secrets/admin2_password` | Overall/Administer |
| `developer` (demo) | `secrets/developer_password` | read, build, cancel |
| `viewer` (demo) | `secrets/viewer_password` | read only |
| `github-actions` (technical) | `secrets/github_actions_password` (used once to create the runner's API token) | read + start builds (the GitHub Actions runner, [github-runner/](../github-runner/README.md)) |

`setup.sh` generates random passwords. To change one, write the new password into its file and restart the
controller.

## Secrets

Secrets never appear in the repository, in `casc.yaml` or in an environment variable. They are files in
`jenkins/secrets/`, mounted by Docker Compose in `/run/secrets/` and read by `casc.yaml`, which turns them into
Jenkins credentials:

| Credential ID | Type | Source | Used for |
|---|---|---|---|
| `agent-ssh-key` | SSH private key (system scope) | `secrets/agent_ssh_key` | controller → agents |
| `discord-webhook` | secret text | `secrets/discord_webhook` | notifications to the team's Discord channel |
| `buy-02-env` | secret file | `../.env` (the application's `.env`) | deployment with Docker Compose |
| `sonar-token-buy-02-backend`, `sonar-token-buy-02-frontend` | secret text | `../sonarqube/secrets/token_buy-02-*` | SonarQube analysis of `main` (each token: its own project only) |
| `sonar-token-ci` | secret text | `../sonarqube/secrets/token_jenkins_ci` | SonarQube analysis of other branches (user `jenkins-ci`, per-branch projects) |

The SonarQube tokens are created by `./sonarqube/setup.sh`: run it **before** starting Jenkins. The agents also join
SonarQube's Docker network `buy-02-sonarqube` (http://sonarqube:9000), which must exist when Jenkins starts.

**Git checkout:** the GitHub repository is public, so Jenkins clones it over HTTPS without any credential
(ADR-019).

In a pipeline they are used only through `withCredentials` / `credentials()`, so Jenkins masks them in the logs.

`secrets/` is `700` (only you); the files in it are `644` so the container's `jenkins` user (uid 1000) can read
them. The application's `.env` must also be readable by uid 1000: it is when your own uid is 1000 (usual on a
single-user Linux machine); otherwise run `chmod 644 .env`.

## Security notes

- The controller has **0 executors**: builds only run on the agents.
- Agent → controller access control is on; CSRF protection is on (Jenkins default).
- `agent-backend` mounts the host's Docker socket. That is root-equivalent on this machine; it is needed for
  Testcontainers and the deployment, and accepted for a local school server (ADR-012). `agent-frontend` doesn't
  have it.
- The agents' SSH host keys are trusted on the first connection (private Docker network) and then checked on every
  connection. The keys live in the volumes `agent_backend_ssh` / `agent_frontend_ssh`, so recreating the containers
  keeps them. If an agent stays offline with "The SSH key for this host is not currently trusted" (e.g. its volume
  was deleted), check that it's your own container and click **Trust SSH Host Key** on the agent's page.

## Good to know

- **Start order:** SonarQube → Jenkins → GitHub runner; each joins the previous one's Docker network.
- A container can be healthy about 30 s before the gateway sees it in Eureka. The pipeline therefore waits for
  user-, product- and media-service through the gateway before the smoke test (`waitForApp` in the `Jenkinsfile`).
  order-service can't be checked there, because all its paths need a token: the first cart request of the Postman
  collection waits for it instead. A new service has to be added in one of the two places and in `appImages()`.
- Keep a test branch on GitHub until Jenkins has built it (it scans every 2 minutes), and keep the machine awake during
  a build.
- Jenkins' deployment and a manual `docker compose up` share container names and port 443: run only one of them.
- The warning `User$AllUsers#scanAll … duplicates one seen earlier` at start is harmless.
