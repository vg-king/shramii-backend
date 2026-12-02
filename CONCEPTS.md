**1. Authentication vs authorization**
Authentication = proving who you are (login with email+password -> JWT). Authorization = what you're allowed to do. Authentication happens in `AuthService.login` and `JwtAuthFilter` (token check). Authorization happens in `@PreAuthorize("hasRole('ADMIN')")` on controllers and ownership checks in `OrderService.get` / `PaymentService.verify`.

**2. How a JWT works / where to store it**
A JWT is `header.payload.signature`. The server signs header+payload with a secret; on each request it re-computes the signature, so a tampered token is rejected, and it checks `exp`. The payload is only encoded, not encrypted, so never put secrets in it. In a browser: `localStorage` is easy but any XSS can steal it; an `HttpOnly` cookie can't be read by JS but then needs CSRF protection. On mobile use secure storage (Keychain/Keystore).

**3. WebSocket vs polling REST**
Polling every few seconds opens a new HTTP request each time (headers, auth, DB lookup) even when nothing changed. A WebSocket is one long-lived connection, so the server pushes each location the moment it arrives: lower latency, less overhead.

**4. Why SQL for orders and Mongo for pings / when SQLite**
Users, orders and payments are relational and need transactions and constraints (unique payment id, foreign keys). Location pings are high-volume, append-only, never updated, and expire after 24h: Mongo's TTL index fits that. SQLite/H2 is for tests or tiny local apps because it needs no server.

**5. How do I know a payment is real?**

I don't trust the payment success message sent by the frontend because a client can send fake data.
For payment verification, the backend checks the HMAC-SHA256 signature using the Razorpay order ID, payment ID and secret key.
For webhooks, the backend verifies the signature using the original request body and the webhook secret.
I also use idempotency checks and a unique payment ID constraint to prevent the same payment from being processed twice.

**6. Three security risks and prevention**
- Broken access control: `@PreAuthorize` role checks plus ownership checks (customer sees only own orders; WebSocket subscribe checks the order belongs to you).
- SQL injection: only Spring Data / JPA parameterised queries, no string-built SQL.
- Weak credentials / secrets leak: BCrypt hashes, JWT secret and keys only in `.env` (git-ignored), login rate limit, same error for wrong email or password.

**7. Microservice**
A small, independently deployable service owning one business area (e.g. Auth service, Order/Tracking service). Advantage: scale and deploy parts independently. Disadvantage: network calls, distributed debugging and data consistency are harder than in one monolith. I kept a monolith because it's simpler for a 48h project.

**8. Three AWS services**
EC2 or ECS (runs the Spring Boot container), RDS PostgreSQL (managed SQL database), Secrets Manager (stores JWT/Razorpay secrets instead of env files). Also possible: S3 for files, DocumentDB/Atlas for Mongo, ALB in front for HTTPS + WebSocket.

**9. Unit vs integration test**
Unit test: one class in isolation with mocks, e.g. `PaymentServiceTest` (forged signature rejected). Integration test: several real layers together, e.g. `AccessControlTest` (real Spring Security filter chain + JPA on H2 returns 403 for a customer calling the admin API).

**10. N+1 query problem**
Loading a list of orders runs 1 query, then each order's lazy `customer` and `agent` trigger one more query each: 1 + N (+N). I fixed it with `@EntityGraph(attributePaths = {"customer","agent"})` on the repository methods so it's one JOIN query. `OrderQueryCountTest` measures it.

**11. AI-generated code I changed**
While testing, reusing the same payment id returned a 500 error. The logs showed a unique-constraint violation on `razorpay_payment_id`. That constraint is intentional (a payment must be processed only once), but the AI code let the exception become a generic 500. I added a handler that returns 409 Conflict instead, so the API gives a clear error for duplicate data.