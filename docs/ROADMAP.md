# Roadmap

The plan for buy-02 and where it stands. **New session? Read this file first**, then [DATA-MODEL.md](DATA-MODEL.md) and
[DECISIONS.md](DECISIONS.md). Requirement IDs: [REQUIREMENTS.md](REQUIREMENTS.md).

Legend: ✅ done · 🟡 in progress · ❌ not started. **Agreed** = decided by the team. **Proposal** = ask before building.

## Where we are (2026-12-28)

- Phase 1 is built, on the branch `error-format` (pull request #1, open). Jenkins passed its code (`9526d0c`); the build
  of the docs commit after it was aborted by a computer shutdown.
- `main` is protected: a pull request needs a green `jenkins` check and the approval of the other team member.
- **Next steps, in order:**
  1. `aandrik23` accepts the GitHub invitation (sent 2026-12-27, still pending on 2026-12-28). Until then nobody can
     approve, so nothing can be merged. Check: `gh api repos/GiannisPap29/buy-02/invitations`.
  2. Pull request #1: green check on the last commit, approval by `aandrik23`, merge. The deploy of `main` then runs the
     Postman collection against the new error format and `category` for the first time.
  3. Phase 2 is on the branch `product-search`, which starts from `error-format` (Jenkins green): open its pull request
     after #1 is merged.
  4. Phase 3 is built on top of `product-search`: commit it on its own branch, pull request after phase 2 is merged.
  5. Start phase 4 (checkout and orders): settle its proposals first.

## Phases

| # | Phase | Requirements | Status |
|---|---|---|---|
| 0 | **Clean up:** docs, one name (`buy-02`), CI on the buy-02 GitHub repository | R2-CI | ✅ |
| 1 | **Foundations:** data model, error format, product `category` | R2-DB, R2-ERR | 🟡 built, pull request #1 open |
| 2 | **Search** | R2-SRC, R2-FE-01 | 🟡 built on `product-search`, not merged |
| 3 | **Cart** | R2-CART, R2-FE-02 | 🟡 built, not merged |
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

**Built (2026-12-28), branch `product-search`:**

- [x] product-service: filters, sort, pages, indexes; 400 for invalid values. Keywords match parts of words (agreed
      2026-12-28)
- [x] Product search page; the filters are kept in the page URL
- [x] Product details page `/products/:id`; the cart button goes there and on the cards in phase 3
- [x] Seller pages read all pages of the seller's products

The price slider ends at €1000, which means "no upper limit".

### Phase 3 — Cart

**Agreed:** the Cart model ([DATA-MODEL.md](DATA-MODEL.md#cart--order-service)); only clients have a cart; prices and stock
are read live from product-service.

**Agreed (2026-12-28):** one new `order-service` for cart, orders and statistics
([ADR-025](DECISIONS.md#adr-025--one-order-service)).

**Built (2026-12-28):**

- [x] `order-service`: Maven module, Dockerfile, security, error handler, health check, like the other services
- [x] Wired in: root `pom.xml`, Dockerfiles, both Compose files, gateway route, `.env.example`, `Jenkinsfile`
- [x] Cart API: read, add, change quantity, remove; checks product and stock ([API.md](API.md))
- [x] Cart page: list, quantity, remove, subtotal and total; cart count in the navigation
- [x] *Add to cart* on the product cards and the product page; visitors sign in first, sellers don't see it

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
- Shutting the computer down (or putting it to sleep) during a Jenkins build aborts the build and turns the GitHub check
  red. Push a new commit to get a fresh build.
- After start-up the gateway can answer 503 for about 30 s, until it sees every service in Eureka.
- `discovery` has no tests; in `gateway` only the error handling is tested.
- The first deploy of `order-service` has no `:stable` image to roll back to: if that deploy fails, the rollback builds
  order-service from the new code. From the second deploy on, rollback works as usual.
- **SonarQube, to decide before phase 3 reaches `main`:** `order-service` repeats the security and error classes of the
  other services (by design, ADR-004). The gate allows 3 % duplication in new code, so the build of `main` can go red.
  Proposal: leave exactly those classes out of the duplication check (`sonar.cpd.exclusions`).
