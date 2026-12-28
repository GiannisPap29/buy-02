# Requirements

From the [buy-02 brief](../buy-02.md). Legend: ✅ done · 🟡 partial · ❌ not started.

## 1. buy-02

### Data and API

| ID | Requirement | Status |
|---|---|---|
| R2-DB-01 | Data model extended for carts, orders and profiles (MongoDB) | 🟡 agreed ([DATA-MODEL.md](DATA-MODEL.md)); product `category` built |
| R2-SRC-01 | Search products by keyword (public, read-only) | ✅ |
| R2-SRC-02 | Filters: category and price range; sort; pagination; efficient queries (indexes) | ✅ |
| R2-CART-01 | Add products to the cart, change quantity, remove | ✅ |
| R2-CHK-01 | Create an order from the cart with **Pay on Delivery** | ❌ |
| R2-ORD-01 | Clients and sellers list their orders, with search | ❌ |
| R2-ORD-02 | Order details and status tracking | ❌ |
| R2-ORD-03 | Cancel, redo and remove orders | ❌ |
| R2-PRO-01 | Client profile: best and most bought products, total spent | ❌ |
| R2-PRO-02 | Seller profile: best-selling products, total gained | ❌ |

### Angular pages

| ID | Requirement | Status |
|---|---|---|
| R2-FE-01 | Product search: keyword bar, category and price sliders, sort, pagination | ✅ |
| R2-FE-02 | Cart: list, edit quantity, remove, subtotal and total | ✅ |
| R2-FE-03 | Checkout wizard: address → review → confirm "Pay on Delivery" | ❌ |
| R2-FE-04 | Order list with search by status and date | ❌ |
| R2-FE-05 | Order details with status timeline and totals | ❌ |
| R2-FE-06 | Client dashboard: total spent, most bought, top categories (charts) | ❌ |
| R2-FE-07 | Seller dashboard: revenue, best sellers, units sold (charts) | ❌ |
| R2-FE-08 | Guards, interceptors, Reactive Forms, responsive layout | 🟡 done for the existing pages |
| R2-FE-09 | Inline form errors, snackbars for API failures, optimistic UI where safe; accessible | 🟡 done for the existing pages, no optimistic UI |

### Errors and security

| ID | Requirement | Status |
|---|---|---|
| R2-ERR-01 | One error format everywhere: `{ code, message, details }` | ✅ services, gateway and nginx (ADR-023) |
| R2-ERR-02 | 400, 401/403, 404, 409; no unhandled 5xx | 🟡 done for the existing services |
| R2-SEC-01 | Every change needs sign-in; public endpoints only read | 🟡 done for the existing services |
| R2-SEC-02 | Server-side checks: client or seller, order ownership, allowed status changes | ❌ |
| R2-SEC-03 | No secrets in responses; personal data (addresses) masked where needed | 🟡 no secrets returned; addresses don't exist yet |
| R2-SEC-04 | HTTPS, CORS at the gateway | ✅ |

### Tests and process

| ID | Requirement | Status |
|---|---|---|
| R2-TST-01 | Unit and integration tests for the new features | ❌ |
| R2-TST-02 | End-to-end tests for the critical flows | ❌ |
| R2-CI-01 | Jenkins: build → test → quality gate → package → deploy | 🟡 pipeline points at the buy-02 repository, first run left |
| R2-CI-02 | Feature branches, a pull request for every change, code reviews | 🟡 rules written, to apply on the buy-02 repository |
| R2-CI-03 | `main` protected: approved review and green pipeline | 🟡 same |
| R2-CI-04 | SonarQube issues fixed in the pull requests; improvements documented | ❌ |

### Bonus

| ID | Requirement | Status |
|---|---|---|
| R2-BON-01 | Wishlist | ❌ |
| R2-BON-02 | More payment methods (simulated gateway) | ❌ |

## 2. Existing platform

Already built; it must **keep working**. Code comments refer to these IDs.

| IDs | What must stay true |
|---|---|
| R-ARC-01…09 | Separate microservices behind a gateway, Eureka, `/actuator/health`, MongoDB, images outside the database, Kafka events, Docker Compose, README |
| R-USR-01…04 | Register with a role, login with a JWT, `GET/PUT /api/me`, seller avatar |
| R-PRD-01…06 | Public product reads; create, edit and delete for the owning seller; `imageUrls` |
| R-MED-01…05 | Seller-only image upload (JPEG, PNG, GIF, WEBP; ≤ 2 MB), cached serving, owner-only delete |
| R-AUTH-01…04 | JWT checked at the gateway and in every service; CLIENT and SELLER roles; ownership checks |
| R-ERR-01…05 | Correct 4xx codes, no unhandled 5xx |
| R-SEC-01…07 | HTTPS, BCrypt, file validation, ownership, CORS, rate limits (R-SEC-06), secrets only in `.env` |
| R-FE-01…15 | Sign-in/up, profile, seller product and image pages, guards, interceptor, forms, responsive layout |
| R-CQ-01…02 | Clean service boundaries, correct use of Spring and MongoDB annotations |
| R-CI-01…13 | Jenkins as code, build on push, tests stop a bad build, deploy with rollback, notifications, permissions |
| R-SQ-01…12 | SonarQube in Docker, analysis on every push, quality gate fails the build, nightly analysis (R-SQ-06), reviews, access control |
