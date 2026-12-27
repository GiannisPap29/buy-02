# Roadmap

Legend: ✅ done · 🟡 in progress · ❌ not started. Requirement IDs: [REQUIREMENTS.md](REQUIREMENTS.md).

## Phases

| # | Phase | Requirements | Status |
|---|---|---|---|
| 0 | **Clean up:** docs, one name (`buy-02`), CI pointed at the buy-02 GitHub repository | R2-CI | 🟡 files done; first push, `./stack.sh setup` and branch protection left |
| 1 | **Foundations:** agree the data model, new error format, product `category` | R2-DB, R2-ERR | 🟡 error format done |
| 2 | **Search:** filters, sort and pagination in product-service; search page; product details page | R2-SRC | ❌ |
| 3 | **Cart:** new `order-service` with its own MongoDB; cart page | R2-CART | ❌ |
| 4 | **Checkout and orders:** checkout wizard; order list, details, cancel, redo, remove; seller orders | R2-CHK, R2-ORD | ❌ |
| 5 | **Dashboards:** client spending, seller revenue, charts | R2-PRO | ❌ |
| 6 | **Final checks:** end-to-end tests, SonarQube findings, audit answers; then the bonus | R2-TST, R2-CI, R2-BON | ❌ |

Tests, Postman requests and docs are part of every phase, not left for the end.

## Decisions to make

These are **proposals**. Each becomes an ADR in [DECISIONS.md](DECISIONS.md) once agreed.

| Topic | Proposal | Needed for |
|---|---|---|
| Product category | a new `category` field on Product | phase 1 |
| Product list response | a page (`items`, `total`, …) instead of a plain array; changes every page that lists products | phase 2 |
| Services | one `order-service` for cart, orders and statistics | phase 3 |
| Orders | one order per seller at checkout; product name and price are copied into the order | phase 4 |
| Stock | reserved at checkout, returned on cancel. MongoDB runs without a replica set, so no multi-document transactions: a failed checkout must undo its own steps | phase 4 |
| Remove an order | hides it from the list; the statistics still count it | phase 4 |

## Known issues

- **To check:** `aandrik23` has not accepted the GitHub invitation yet (2026-12-27). Turn on the branch protection of
  `main` only after that, or nobody can approve a pull request.
- The pipeline has not run on the new repository yet.
- The Angular CLI refuses Node.js 22.22.0; it needs ≥ 22.22.3 or ≥ 24.15.
- After start-up the gateway can answer 503 for about 30 s, until it sees every service in Eureka.
- Deleting a product deletes its images, so old orders will need a placeholder image.
- `gateway` and `discovery` have no tests.
- SonarQube, Jenkins and the app together need most of a 16 GB machine; stop unrelated containers.
