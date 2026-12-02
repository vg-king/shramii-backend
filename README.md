# Shramii Backend (Track C: Java 17 + Spring Boot 3)

Delivery app backend: customers place orders and pay, admins assign them to agents, agents stream live location over WebSocket, customers watch it.

**Stack:** Spring Boot 3.3, Spring Security + JWT (jjwt) + BCrypt, JPA + PostgreSQL, MongoDB (location pings, TTL index), STOMP WebSocket, Razorpay (test mode), Swagger/OpenAPI, JUnit 5 + Mockito + H2 for tests, Docker Compose.

## Run it

Requirements: Docker (Maven and JDK are optional).

```bash
cp .env.example .env              # fill in values (never commit .env)
docker compose up -d postgres mongo
docker compose up --build -d app  # app on http://localhost:8081
```

- Swagger UI: http://localhost:8081/swagger-ui.html (click **Authorize**, paste the JWT)
- WebSocket tester page: http://localhost:8081/ws-test.html
- If you run with `mvn spring-boot:run` instead of Docker, the app is on port 8080.
- Host ports used: app 8081, Postgres 5432, MongoDB 27018 (changed from defaults to avoid conflicts on my machine).

**Demo video:** <https://drive.google.com/file/d/1n_ow1ZQk04AEghjzJEQDUKp4NqYcwKwO/view?usp=sharing >
(Note: the audio is slightly out of sync with the screen near the end of the recording.)

### Run the tests (no Maven needed, H2 database, Mongo is mocked)

```bash
docker run --rm -v "${PWD}:/app" -v "$HOME/.m2:/root/.m2" -w /app maven:3.9-eclipse-temurin-17 mvn test
```
Result on my machine: `Tests run: 20, Failures: 0, Errors: 0`.

### Seeded user ids
Seeded in this order: admin = 1, agent = 2, customer = 3 (use `agentId: 2` when assigning).

### Mock payments
Leave `RAZORPAY_KEY_ID` empty and the app creates a mock order ID (`order_mock_...`).
The payment signature is an HMAC-SHA256 hash of `razorpayOrderId|razorpayPaymentId`, generated using `RAZORPAY_KEY_SECRET`.
Each payment ID can be used only once because of a unique database constraint. Use a new payment ID (for example, `pay_x001`) for every order.
With real Razorpay test keys configured, the application calls Razorpay's Orders API.

## Test logins (created when `SEED_DEMO_USERS=true`)

| Role | Email | Password |
|---|---|---|
| ADMIN | admin@shramii.com | Admin@123 |
| AGENT | agent@shramii.com | Agent@123 |
| CUSTOMER | customer@shramii.com | Customer@123 |

Signup (`POST /api/auth/signup`) only allows CUSTOMER or AGENT. Admins can't self-register.

## API summary

| Method + path | Who | What |
|---|---|---|
| POST `/api/auth/signup`, `/api/auth/login` | public | returns JWT (login is rate limited) |
| POST `/api/orders` | CUSTOMER | create order (status CREATED) |
| GET `/api/orders?page=0&size=20` | any | admin: all, agent: assigned, customer: own (paginated) |
| GET `/api/orders/{id}` | owner / assigned agent / admin | 403 for anyone else |
| PATCH `/api/orders/{id}/assign` | ADMIN | PAID -> ASSIGNED |
| PATCH `/api/orders/{id}/status` | AGENT | ASSIGNED -> DELIVERED |
| POST `/api/payments/create-order` | CUSTOMER | creates Razorpay test order |
| POST `/api/payments/verify` | CUSTOMER | verifies signature, order -> PAID |
| POST `/api/payments/webhook` | Razorpay | signature-verified, idempotent |
| GET `/api/orders/{id}/location` | owner / agent / admin | last known location |
| WS `/ws` (STOMP) | JWT in `Authorization` header on CONNECT | agent SEND `/app/location`, others SUBSCRIBE `/topic/order/{id}` |

### Demo flow (what to show in the video)
1. Login customer -> create order -> `create-order` -> pay -> `verify` (status PAID).
2. Login admin -> assign to agent (ASSIGNED).
3. Open `/ws-test.html` in two tabs: customer subscribes to the order, agent sends locations.
4. Agent marks DELIVERED. Customer calling an admin API shows 403.


## Done
- JWT auth with BCrypt, role-based access control (`@PreAuthorize` + ownership checks), 401/403 JSON errors.
- Order APIs: create, paginated list, get, assign (ADMIN), mark delivered (AGENT), with `@Valid` and clean error JSON.
- Order status flow CREATED -> PAID -> ASSIGNED -> DELIVERED, enforced in one place (`OrderStatus.canMoveTo`).
- STOMP WebSocket: JWT checked on CONNECT, ownership checked on SUBSCRIBE, only AGENT can SEND. Location pings are saved in MongoDB with a TTL index configured to expire documents after 24 hours.
- Razorpay (test mode / mock): order creation, signature verification, signed webhook, duplicate payments handled without double-processing.
- Tests: 20 tests (JUnit 5 + Mockito unit tests, Spring Boot integration tests on H2).
- Swagger/OpenAPI, Docker Compose, login rate limiting (bonus).

## Not done / limitations
- No frontend (Track C backend only). The WebSocket flow is demonstrated with `ws-test.html`.
- I tested payments with the built-in mock gateway and a self-computed signature. I did not run a real Razorpay test checkout or a real webhook from Razorpay.
- The webhook only handles `payment.captured` (no refunds or failures).
- Rate limiter and WebSocket broker are in-memory, so they work for one instance only (Redis or an external broker would be needed to scale).
- No AWS deployment (plan is in CONCEPTS.md, answer 8).
- Location pings are saved one by one (I skip pings when the agent moved less than 5 m, but I did not implement batch inserts).

## AI usage
I used Claude (chat) for this assignment.

**What AI generated:** the initial project structure and most boilerplate (entities, DTOs, security config, WebSocket config, payment service, tests, Dockerfile/Compose, first drafts of the docs).

**What I did myself:**
- Ran the whole project and tests (Maven was not installed, so I ran tests through a Maven Docker container) and fixed environment problems: port conflicts (MongoDB 27017 -> 27018, app 8080 -> 8081), `.env` setup.
- Measured the N+1 problem myself: removed `@EntityGraph` and got 21 SQL statements, put it back and got 1 (see OPTIMIZATION.md).
- Tested the full flow by hand in Swagger and `ws-test.html`: login for all roles, order -> payment -> assign -> live location -> delivered, plus the 401/403 cases.
- While testing I found that reusing the same payment id gave a 500 error (database unique constraint). I traced it in the logs and added a handler that returns 409 instead.
- Verified the MongoDB TTL index and compound index with `getIndexes()`.
- Reviewed the project concepts and studied the implementation to prepare for the review call.

**One piece of AI code I changed:** While testing in Swagger, reusing the same payment id on a second order returned a 500 error. I read the logs and found it was a unique-constraint violation on `razorpay_payment_id` (a safety net against processing the same payment twice). The AI code let that exception fall through to the generic 500 handler, so I added a `DataIntegrityViolationException` handler in `GlobalExceptionHandler` that returns 409 Conflict with a clear message.