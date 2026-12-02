# Optimizations

1. **N+1 fix with `@EntityGraph`** (`OrderRepository`): customer + agent are fetched in the same query as the orders.
2. **Indexes**: `orders(customer_id)`, `orders(agent_id)`, `orders(status)` in SQL; compound index `(orderId, createdAt desc)` and a TTL index on `createdAt` in MongoDB.
3. **Pagination everywhere**: `GET /api/orders` is always paged, page size capped at 50, sort field fixed (no sort injection).
4. **Skip useless location pings**: if the agent moved < 5 m since the last accepted ping, no Mongo write and no broadcast (`TrackingService`).
5. **No entity loading per ping:** role and user ID come from JWT claims; ping authorization uses a lightweight existsBy... query instead of loading complete entities.
## Before / after measurement (N+1)
Test: `OrderQueryCountTest` lists 10 orders, each with a different customer and agent.

| | SQL statements |
|---|---|
| Before (`@EntityGraph` removed) | 21 (1 for orders + 10 customers + 10 agents) |
| After | 1 |

How to reproduce: `mvn test -Dtest=OrderQueryCountTest`, read the printed line `SQL statements for listing orders: N`.
Remove the `@EntityGraph` on `findAll(Pageable)` in `OrderRepository` to get the "before" number, then put it back.

## Verification
MongoDB indexes on `location_pings` (checked with `db.location_pings.getIndexes()`):
- `order_time_idx` on `{orderId: 1, createdAt: -1}`
- TTL index on `createdAt` with `expireAfterSeconds: 86400`