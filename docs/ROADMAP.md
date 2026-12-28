# Roadmap

The plan for buy-02 and where it stands. **New session? Read this file first**, then [DATA-MODEL.md](DATA-MODEL.md) and
[DECISIONS.md](DECISIONS.md). Requirement IDs: [REQUIREMENTS.md](REQUIREMENTS.md).

Legend: ✅ done · 🟡 in progress · ❌ not started. **Agreed** = decided by the team. **Proposal** = ask before building.

## Where we are (2026-12-27)

- Phase 1 is built, on the branch `error-format` (pull request #1, open). Jenkins was still building its last commit.
- **Next steps, in order:**
  1. Pull request #1: check `jenkins` green, then merge. The deploy of `main` runs the Postman collection against the new
     error format and `category` for the first time.
  2. Turn on the protection of `main` (command in the [README](../README.md#how-changes-reach-main-review-process)).
     `aandrik23` has joined the repository, so there is a second person to approve.
  3. Start phase 2 on a new branch from the updated `main`.

## Phases

| # | Phase | Requirements | Status |
|---|---|---|---|
| 0 | **Clean up:** docs, one name (`buy-02`), CI on the buy-02 GitHub repository | R2-CI | 🟡 only the protection of `main` is left |
| 1 | **Foundations:** data model, error format, product `category` | R2-DB, R2-ERR | 🟡 built, pull request #1 open |
| 2 | **Search** | R2-SRC, R2-FE-01 | ❌ design agreed |
| 3 | **Cart** | R2-CART, R2-FE-02 | ❌ data agreed |
| 4 | **Checkout and orders** | R2-CHK, R2-ORD, R2-SEC, R2-FE-03…05 | ❌ data and rules agreed |
| 5 | **Dashboards** | R2-PRO, R2-FE-06…07 | ❌ |
| 6 | **Final checks and bonus** | R2-TST, R2-CI, R2-BON | ❌ |

Every phase includes its unit and integration tests, Postman requests, docs, and the SonarQube findings of its pull
request.

### Phase 2 — Search

**Agreed (2026-12-27):**

- `GET /api/products` stays public and returns one page instead of a plain array:

  ```json
  { "items": [], "page": 0, "size": 12, "total": 57 }
  ```

- Filters, all optional and combinable: `q` (keyword in name or description), `category`, `minPrice`, `maxPrice`,
  `userId` (one seller's products).
- Sort: newest, price ascending, price descending.
- Everything that reads the list changes in the same step: the product list, the seller pages (*My products*, *My
  images*) and Postman.

**To build:**

- [ ] product-service: query with filters, sort and page; indexes; 400 for invalid values (e.g. `minPrice` > `maxPrice`)
- [ ] Product search page: keyword bar, category filter, price sliders, sort, pagination
- [ ] Product details page (doesn't exist yet; the cart button goes there and on the cards)
- [ ] Seller pages read pages; they must still reach all of a seller's products

**Proposals for details:** `sort` values `newest` (default), `priceAsc`, `priceDesc`; `size` default 12, max 100; "newest"
uses the MongoDB id, which contains the creation time, so no new field is needed; the filters are kept in the page URL.
Open: keyword matching with a MongoDB text index (fast, whole words) or "contains" (finds parts of words, slower).

### Phase 3 — Cart

**Agreed:** the Cart model ([DATA-MODEL.md](DATA-MODEL.md#cart--order-service)); only clients have a cart; prices and stock
are read live from product-service.

**Proposal:** one new `order-service` for cart, orders and statistics (port 8084, own database `mongo-orders`, dev port
27020).

**To build:**

- [ ] `order-service`: Maven module, Dockerfile, security, error handler, health check, like the other services
- [ ] Wire it in: root `pom.xml`, `docker-compose.yml` and `docker-compose.dev.yml`, gateway routes, `.env.example`,
      `Jenkinsfile` (`appImages()` and `waitForApp`)
- [ ] Cart API: read, add, change quantity, remove; checks product and stock
- [ ] Cart page: list, quantity, remove, subtotal and total; cart count in the navigation

### Phase 4 — Checkout and orders

**Agreed:** the Order model and rules ([DATA-MODEL.md](DATA-MODEL.md#order--order-service)): one order per seller at
checkout; items copied into the order; `PENDING` → `CONFIRMED` → `SHIPPED` → `DELIVERED`; cancel only while `PENDING` or
`CONFIRMED`; the seller moves the status forward; remove only hides the order.

**Proposals:**

- Stock is reserved at checkout and returned on cancel. MongoDB runs without a replica set, so there are no
  multi-document transactions: a failed checkout must undo its own steps.
- Redo puts the old order's items back in the cart, with today's prices and stock.

**To build:**

- [ ] Stock reservation in product-service, not reachable from outside through the gateway
- [ ] Checkout API with Pay on Delivery; 409 when stock is short
- [ ] Orders API: list with search (status, date) for clients and sellers, details, status change, cancel, redo, remove;
      ownership checks
- [ ] Checkout wizard: address → review → confirm
- [ ] Order list and details with a status timeline; seller order pages
- [ ] Placeholder image for items whose product was deleted

### Phase 5 — Dashboards

**Agreed:** calculated from orders, not stored; money counts once an order is `DELIVERED`.

- [ ] Client: total spent, most bought products, top categories
- [ ] Seller: revenue, best-selling products, units sold
- [ ] Charts in both. Open: which chart library

### Phase 6 — Final checks and bonus

- [ ] End-to-end tests of the critical flows (proposal: Playwright): browse → cart → checkout → order tracking; seller
      side
- [ ] Accessibility and phone-width check of every new page
- [ ] Document the SonarQube improvements (asked for by the brief)
- [ ] Audit answers and demo script
- [ ] Bonus: wishlist, then a simulated payment method

## Known issues

- **Memory:** on 2026-12-27 a local test run next to a Jenkins build and the deployed app used up all 16 GB; the build was
  killed and the computer restarted. Run one test suite at a time, and none while Jenkins is building.
- **Integration tests on this machine:** `~/.docker/config.json` is not valid JSON, which breaks Testcontainers. Fix it
  with `echo '{}' > ~/.docker/config.json`, or see [DEVELOPMENT.md](DEVELOPMENT.md).
- **Node.js:** the Angular CLI refuses 22.22.0 (the default here). 24.15.0 is installed with nvm: `nvm use 24.15.0`.
- After start-up the gateway can answer 503 for about 30 s, until it sees every service in Eureka.
- `discovery` has no tests; in `gateway` only the error handling is tested.
