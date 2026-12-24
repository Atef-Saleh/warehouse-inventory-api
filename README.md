# Warehouse Inventory API

[![CI](https://github.com/Atef-Saleh/warehouse-inventory-api/actions/workflows/ci.yml/badge.svg)](https://github.com/Atef-Saleh/warehouse-inventory-api/actions/workflows/ci.yml)

A REST API for managing warehouses, products and stock. Each user manages their own warehouses. Stock changes only through recorded **IN/OUT movements**, so a product's quantity always matches its history, and it can never go below zero, even when many requests arrive at the same moment.

Built with Java 21 and Spring Boot 4 as a backend portfolio project.

## Features

- **Authentication**: register and log in with email and password, get a JWT access token. Passwords are hashed with BCrypt.
- **Warehouses**: create, read, update and delete your own warehouses.
- **Products**: CRUD inside a warehouse, with SKU (unique per warehouse), category, unit price and a minimum stock level.
- **Stock movements**: `IN` adds stock and `OUT` removes it. Every movement is stored with the resulting balance. Removing more than is in stock returns `409 Conflict`.
- **Concurrency-safe stock**: optimistic locking (`@Version`) stops two simultaneous requests from overwriting each other.
- **Search**: filter products by category, low stock, price range and text (name or SKU), with pagination and sorting.
- **Data isolation**: users can only see and change their own data. Another user's resources return `404`, so their existence is not revealed.
- **Consistent errors**: every error is an [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) `ProblemDetail` JSON with the correct HTTP status.
- **API docs**: OpenAPI 3 with Swagger UI.

## Tech stack

| Area | Technology |
|---|---|
| Language / framework | Java 21, Spring Boot 4.2 (Web MVC, Data JPA, Validation, Security) |
| Auth | Spring Security OAuth2 Resource Server (JWT, HS256), BCrypt |
| Database | PostgreSQL 18, Flyway migrations, Hibernate 7 |
| Testing | JUnit 5, Mockito, Spring MockMvc, Testcontainers |
| Docs | springdoc-openapi (Swagger UI) |
| Web UI | Plain HTML, CSS and JavaScript (fetch API) |
| DevOps | Docker (multi-stage build), Docker Compose, GitHub Actions |

## Run with Docker Compose

Requirements: Docker with Docker Compose.

```bash
git clone https://github.com/Atef-Saleh/warehouse-inventory-api.git
cd warehouse-inventory-api
cp .env.example .env
```

Edit `.env`:
- Set `POSTGRES_PASSWORD`, and set `DB_PASSWORD` to the same value.
- Set `JWT_SECRET` to a random key of at least 256 bits:

```bash
openssl rand -base64 32
```

Start the database and the API:

```bash
docker compose up -d --build
```

- Web interface: http://localhost:8080 (see below)
- API: http://localhost:8080/api/...
- Swagger UI: http://localhost:8080/swagger-ui.html (register, log in, click **Authorize**, then paste the token)

Stop with `docker compose down`. The data stays in a Docker volume; add `-v` to delete it too.

To run the app from your IDE instead, start only the database with `docker compose up -d postgres`. Then run `WarehouseInventoryApiApplication` with the variables from `.env` set in your environment.

## Web interface

A basic UI at http://localhost:8080, written in plain HTML, CSS and JavaScript with no framework or build step. The same Spring Boot app serves it from [`src/main/resources/static`](src/main/resources/static), and it only calls the public REST API.

- Register or log in.
- Create, select and delete warehouses.
- Search, filter, sort and page through products; add or delete products.
- Record IN/OUT movements and see the stock history.

API data is inserted into the page with `textContent`, never `innerHTML`, so stored text can't inject scripts (XSS). The token is kept in `sessionStorage` and removed when the tab closes.

## Example requests

```bash
BASE=http://localhost:8080

# Register
curl -X POST $BASE/api/auth/register -H "Content-Type: application/json" \
  -d '{"email":"demo@example.com","password":"Password123!"}'
# 201 {"id":1,"email":"demo@example.com","createdAt":"..."}

# Log in and keep the token
TOKEN=$(curl -s -X POST $BASE/api/auth/login -H "Content-Type: application/json" \
  -d '{"email":"demo@example.com","password":"Password123!"}' | sed -E 's/.*"accessToken":"([^"]+)".*/\1/')

# Create a warehouse
curl -X POST $BASE/api/warehouses -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Main Warehouse","location":"Amman"}'

# Add a product (quantity always starts at 0)
curl -X POST $BASE/api/warehouses/1/products -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"sku":"DRILL-01","name":"Cordless Drill","category":"TOOLS","minQuantity":5,"unitPrice":149.99}'

# Receive stock
curl -X POST $BASE/api/warehouses/1/products/1/movements -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"type":"IN","quantity":20,"note":"Initial delivery"}'
# 201 {"id":1,"productId":1,"type":"IN","quantity":20,"balanceAfter":20,...}

# Try to ship more than is in stock
curl -X POST $BASE/api/warehouses/1/products/1/movements -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"type":"OUT","quantity":50}'
# 409 {"title":"Conflict","status":409,"detail":"Insufficient stock for SKU DRILL-01: requested 50, available 20",...}

# Search: tools that are not low on stock, most expensive first
curl "$BASE/api/warehouses/1/products?category=TOOLS&lowStock=false&sort=unitPrice,desc&page=0&size=20" \
  -H "Authorization: Bearer $TOKEN"

# Stock history, newest first
curl $BASE/api/warehouses/1/products/1/movements -H "Authorization: Bearer $TOKEN"
```

## Endpoints

| Method | Path | Description |
|---|---|---|
| POST | `/api/auth/register` | Create an account |
| POST | `/api/auth/login` | Get an access token |
| GET, POST | `/api/warehouses` | List (paged) / create warehouses |
| GET, PUT, DELETE | `/api/warehouses/{id}` | Read / update / delete a warehouse |
| GET, POST | `/api/warehouses/{wid}/products` | Search (filters below) / create products |
| GET, PUT, DELETE | `/api/warehouses/{wid}/products/{pid}` | Read / update / delete a product |
| GET, POST | `/api/warehouses/{wid}/products/{pid}/movements` | Stock history (paged) / record a movement |

**Product filters** (all optional): `category`, `lowStock` (`true`/`false`), `minPrice`, `maxPrice`, `q` (name or SKU).
**Paging and sorting** on all lists: `page` (0-based), `size` (max 100), `sort=field,asc|desc`. Only documented fields can be used for sorting.

### Error format

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Validation failed",
  "instance": "/api/warehouses/1/products",
  "errors": { "sku": "must not be blank", "unitPrice": "must not be null" }
}
```

| Status | When |
|---|---|
| 400 | Invalid body or query parameters, unknown sort field |
| 401 | Missing, invalid or expired token, or wrong email/password |
| 404 | Resource does not exist **or belongs to another user** |
| 409 | Duplicate email or SKU, insufficient stock, concurrent update (retry) |

## Database

Flyway migrations live in [`src/main/resources/db/migration`](src/main/resources/db/migration). Hibernate only validates the schema and never changes it.

```mermaid
erDiagram
    USERS ||--o{ WAREHOUSES : owns
    WAREHOUSES ||--o{ PRODUCTS : stores
    PRODUCTS ||--o{ STOCK_MOVEMENTS : "history of"

    USERS {
        bigint id PK
        varchar email UK
        varchar password_hash
        timestamptz created_at
    }
    WAREHOUSES {
        bigint id PK
        bigint owner_id FK
        varchar name
        varchar location
        timestamptz created_at
        timestamptz updated_at
    }
    PRODUCTS {
        bigint id PK
        bigint warehouse_id FK
        varchar sku "unique per warehouse"
        varchar name
        text description
        varchar category "ELECTRONICS, FOOD, CLOTHING, TOOLS, OTHER"
        int quantity "CHECK >= 0"
        int min_quantity
        numeric unit_price "NUMERIC(12,2)"
        bigint version "optimistic lock"
        timestamptz created_at
        timestamptz updated_at
    }
    STOCK_MOVEMENTS {
        bigint id PK
        bigint product_id FK
        varchar type "IN or OUT"
        int quantity "CHECK > 0"
        int balance_after
        varchar note
        timestamptz created_at
    }
```

## Running the tests

Tests need Docker running: integration tests start a real PostgreSQL with Testcontainers.

```bash
./mvnw verify          # Linux / macOS / Git Bash
mvnw.cmd verify        # Windows cmd / PowerShell
```

The suite has 79 tests:
- **Unit tests** (Mockito) for the services and the stock rule.
- **Integration tests** (MockMvc, real security, real database) for every endpoint, including:
  - one user cannot read, change or delete another user's warehouses, products or stock;
  - expired, forged and wrong-issuer tokens are rejected;
  - 10 parallel `OUT` requests never oversell stock or lose an update.

CI runs the same tests and a Docker image build on every push.

## Design decisions

- **Layers and DTOs**: controller → service → repository, organised by feature (`auth`, `warehouse`, `product`, `movement`). Entities are never returned from the API; Java `record` DTOs are.
- **Ownership is checked in the query**: for example `findByIdAndOwnerId`. There is no way to load another user's row by its ID alone.
- **Quantity has no setter**: `Product#changeStock` is the only way to change stock. It enforces the "never negative" rule, and a database `CHECK` backs it up.
- **No hand-written JWT filter**: Spring's resource server checks the token signature, expiry and issuer.
- **Secrets only in environment variables**: the app refuses to start if `JWT_SECRET` is missing or shorter than 256 bits.

## Known limitations

These are deliberately left out to keep the scope small:
- No refresh tokens or token revocation: access tokens expire after `JWT_EXPIRATION` (default 60 minutes).
- No rate limiting on login.
- Swagger UI is public. Disable it in production with `SPRINGDOC_API_DOCS_ENABLED=false` and `SPRINGDOC_SWAGGER_UI_ENABLED=false`.
