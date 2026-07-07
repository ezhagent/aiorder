# Tool Contracts

Status: accepted · 2026-07-07

Rules that apply to every tool:

- Tools are registered in `ToolRegistry` with a JSON Schema; arguments are
  validated deterministically before anything runs. No `execute_sql`, ever.
- Tools call the existing service layer (`ProductService`, `CartService`,
  `OrderService`, …) — the AI module duplicates no business logic.
- `userId` comes from the run (Sa-Token login at message-post time), never from
  model arguments. Order tools are therefore ownership-scoped by construction.
- Tool results returned to the model are **compact**: IDs, names, prices,
  key specs — no descriptions/HTML. Full objects stay server-side and are
  re-hydrated for the UI from MySQL (`UiProtocolAssembler`).
- MEDIUM/HIGH tools never mutate: they return an `ACTION_CONFIRM` payload with
  a one-time token (see risk-policy.md).

## Read tools (LOW)

### search_products
Args: `keyword?`, `category?` (name or id), `minPrice?`, `maxPrice?`,
`features?[]`, `sort? (RELEVANCE|PRICE_ASC|PRICE_DESC|SALES_DESC)`,
`limit? (1–12, default 6)`.
Impl: `LambdaQueryWrapper` over `product` (status=ON_SALE), keyword+features
matched against name/subtitle/description; price bounds; category resolved by
exact/like name match against the `category` table.
Returns: `{products:[{id,name,subtitle,price,stock,sales,categoryName}], total}`.

### compare_products
Args: `productIds (2–6, required)`, `dimensions?[]`.
Impl: batch select by id (ON_SALE only); dimensions default to
`price, stock, sales, rating, category` + spec lines parsed from `subtitle`.
Returns: `{products:[…], dimensions:[…], cells:{productId:{dim:value}}}`.
Unknown IDs are dropped and listed in `missingIds` (never invented).

### get_product_detail
Args: `productId (required)`.
Returns: full public detail incl. rating summary and top reviews (via
`ReviewService`), stock, price — all from DB.

### get_current_context
Args: none. Returns the session's context pack summary: pinned/candidate
product briefs, active constraints, rejected IDs.

### get_my_orders
Args: `status?`, `limit? (1–10, default 5)`.
Impl: `OrderService.page(userId, …)` — scoped to the run's user.

### get_order_status
Args: `orderId | orderNo` (one required).
Impl: `OrderService.detail(userId, id)` — throws if not owned; the tool result
then says "not found" (no existence leak across users).

## Prepare tools (MEDIUM/HIGH → ACTION_CONFIRM only)

### prepare_add_to_cart  (MEDIUM)
Args: `productId (required)`, `quantity? (1–99, default 1)`.
Validates product on sale + stock ≥ quantity, then mints token.
Returns: `{type:ACTION_CONFIRM, action:ADD_TO_CART, token, product:{…}, quantity}`.

### prepare_checkout  (HIGH)
Args: `items?[{productId,quantity}]` — omitted = selected cart items.
Validates each product, re-reads price/stock, loads default address, computes
total server-side, mints token.
Returns: `{type:CHECKOUT_PREVIEW, token, items:[…], totalAmount, address}`.

## Confirm execution (outside the model loop)

`POST /api/agent/actions/{token}/confirm` — validates token (exists, unexpired,
bound to the logged-in user, unused), **re-validates** the business operation
and executes it through the normal service (`CartService.add`,
`OrderService.create`, `OrderService.pay`, …). `…/cancel` discards the token.

Token properties: UUID; TTL 10 min; single-use (consumed atomically);
bound to `userId` + serialized payload at mint time (client cannot alter
quantity/product post-review). Duplicate click → second confirm returns
`error.agent.action.used`. Payment idempotency: `OrderService.pay` enforces the
PENDING_PAYMENT→PENDING_SHIPMENT transition, so replays fail cleanly.

## Result verification (deterministic, replaces "safety re-check of results")

Before hydration the runtime asserts: every product ID referenced by the model's
UI plan appeared in a tool result of this run; prices/names in the final payload
come from the DB hydration step, not from model text.
