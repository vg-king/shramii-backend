# Shramii Backend (Track C: Java 17 + Spring Boot 3)

Delivery app backend: customers place orders and pay, admins assign them to agents, agents stream live location over WebSocket, customers watch it.

**Stack:** Spring Boot 3.3, Spring Security + JWT (jjwt) + BCrypt, JPA + PostgreSQL, MongoDB (location pings, TTL index), STOMP WebSocket, Razorpay (test mode), Swagger/OpenAPI, JUnit 5 + Mockito + H2 for tests, Docker Compose.

## Run it

```bash
cp .env.example .env          # fill in values (never commit .env)
docker compose up -d postgres mongo
mvn spring-boot:run           # app on http://localhost:8080
```
Or everything in Docker: `docker compose up --build`.

- Swagger UI: http://localhost:8080/swagger-ui.html (click **Authorize**, paste the JWT)
- WebSocket tester page: http://localhost:8080/ws-test.html
- Tests: `mvn test` (uses H2, no Docker needed)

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

**Payments without Razorpay keys:** leave `RAZORPAY_KEY_ID` empty and a mock order id is generated. Compute the signature yourself:
`echo -n "order_xxx|pay_123" | openssl dgst -sha256 -hmac "<RAZORPAY_KEY_SECRET>"`.
With real **test** keys the same code calls Razorpay's Orders API.

## Done / Not done

**Done:** JWT auth + BCrypt, RBAC (`@PreAuthorize` + ownership checks), order APIs (paginated, validated, JSON errors), STOMP WebSocket with JWT on connect + per-topic authorization, MongoDB pings with TTL index, Razorpay order + signature verify + idempotent webhook, 4+ test classes, Swagger, Docker Compose, login rate limiting.

**Not done / limitations (edit this honestly):**
- No frontend (Track C).
- Webhook handles only `payment.captured`; refunds/failures are ignored.
- Rate limiter is in-memory (one instance only; Redis would be needed for many instances).
- WebSocket broker is the in-memory simple broker (single instance).
- Not deployed to AWS (plan is in CONCEPTS.md Q8).

## AI usage (edit this to be true for YOU)
I used Claude to generate the initial project skeleton and boilerplate (entities, DTOs, config, test scaffolding).
After that I: reviewed every file, <WRITE what you changed / fixed / simplified>, ran the tests, and measured the query count before/after the N+1 fix (see OPTIMIZATION.md).
I can explain every class in the review call.
