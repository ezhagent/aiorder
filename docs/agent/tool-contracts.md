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
Impl: batch select by id (ON_SALE only); dimensions are
`price, stock, sales, rating, category` + every `product_spec` row the
products carry (CPU, RAM, Weight, …), in stored order. A `dimensions` arg
keeps only spec rows whose names match (case-insensitive substring).
Returns: `{products:[…], dimensions:[…], cells:{productId:{dim:value}}}`.
Unknown IDs are dropped and listed in `missingIds` (never invented).

### get_product_detail
Args: `productId (required)`.
Returns: full public detail incl. `specs` (name→value from `product_spec`),
rating summary and top reviews (via `ReviewService`), stock, price — all
from DB.

### get_current_context
Args: none. Returns the session's context pack summary: pinned/candidate
product briefs, active constraints, rejected IDs.

### get_my_orders
Args: `status?`, `limit? (1–10, default 5)`.
Impl: `OrderService.page(userId, …)` — scoped to the run's user.

### web_search
Args: `query (2–200 chars, required)`, `limit? (1–5, default 3)`.
Impl: keyless DuckDuckGo Lite HTML endpoint (`mall.agent.web-search-url`,
overridable for tests) with a Bing HTML fallback (redirect links decoded back
to the original site URLs) when DDG throttles (HTTP 202) or finds nothing;
8s timeout per engine. Every engine's output passes a content filter
(adult/gambling blocklist) and a relevance gate (quoted phrases verbatim,
bare tokens on word boundaries) — keyless SERPs attract SEO spam.
Purpose: background technology knowledge (CPU/GPU performance, standards)
for richer explanations — the prompt forbids using it for product
price/stock/order facts and marks snippets as untrusted data. Failures
degrade to a tool error the model answers around; the run never dies on it.
Returns: `{query, results:[{title, snippet, url}], total}`.

### research_product_reviews
Args: `productId (required)`, `question? (≤200)`, `focus? (reviews|videos|articles)`.
Impl: the REVIEW_RESEARCHER sub-agent (fourth model slot). Searches the web
for the quoted product name (+ focus/question shaped queries, ≤8 deduped
sources), then asks the researcher model to distill authentic feedback into
`{summary, findings[{point, sentiment, sourceTitle, sourceUrl}], videos,
confidence}`. Deterministic code drops any finding citing a URL outside the
fetched set — the model cannot invent sources. The distill call is capped at
20s (a slow model degrades to raw sources instead of killing the run); slot
unconfigured/down → raw sources returned with a note. The orchestrator
presents findings with a SOURCE_LIST component whose URLs are validated
against this run's tool results, so every claim links back to the original
site.
Returns: `{product:{id,name}, sources:[…], summary?, findings?, videos?,
confidence?, researchModelUsed}`.

### get_order_status
Args: `orderId | orderNo` (one required).
Impl: `OrderService.detail(userId, id)` — throws if not owned; the tool result
then says "not found" (no existence leak across users).

## Prepare tools (MEDIUM/HIGH → ACTION_CONFIRM only)

### prepare_add_to_cart  (MEDIUM)
Args: `productId? + quantity? (1–99, default 1)` OR `items?[{productId,quantity}]`
(≤6 products — the confirm card renders one checkbox per product).
Validates every product on sale + stock ≥ quantity, then mints one token for
the whole set.
Returns: `{type:ACTION_CONFIRM, action:ADD_TO_CART, token,
items:[{…brief, quantity, selected:true}]}`.

### prepare_checkout  (HIGH)
Args: `items?[{productId,quantity}]` — omitted = selected cart items.
Validates each product, re-reads price/stock, loads default address, computes
total server-side, mints token. Lines are checkbox-selectable like
ACTION_CONFIRM items, and the card carries ALL of the user's addresses
(default first) so shipping can be chosen right on the confirmation screen.
Returns: `{type:CHECKOUT_PREVIEW, action:CREATE_ORDER, token, items:[…],
totalAmount, address, addresses:[…]}`.

### prepare_pay_order  (HIGH)
Args: `orderId?` — omitted = the user's most recent PENDING_PAYMENT order.
Validates ownership + payable status (same "no payable order" message for
foreign and missing ids — no existence leak), then mints a PAY_ORDER token.
Returns: `{type:PAYMENT_CONFIRM, action:PAY_ORDER, token, orderId, orderNo,
totalAmount}`.

## Confirm execution (outside the model loop)

`POST /api/agent/actions/{token}/confirm` — body optional
`{selectedProductIds:[…], addressId?}`: the products the user left ticked and
(checkout only) the shipping address chosen on the card. Selection can
only **narrow** the reviewed payload (ids outside it are rejected; quantities
cannot be changed client-side — adjusting means asking the assistant, which
mints a superseding token); the address must belong to the confirming user
(same not-found message for foreign ids). Order of operations:

1. token validated WITHOUT consuming (exists, unexpired, owner, unused);
2. selection filtered against the minted payload; address ownership checked
   (a bad address keeps the card alive for another try);
3. **second Safety review** of the final selection (`CONFIRM_ACTION` message;
   DENY → refused + DENIED `agent_action_log` row, token kept so the user can
   adjust and retry; model unavailable → proceed, deterministic checks rule);
4. token consumed atomically (concurrent double-click loses here);
5. execution in one transaction through the normal service
   (`CartService.add` per item / cart-routing + `OrderService.create` /
   `OrderService.pay` for PAY_ORDER — its PENDING_PAYMENT→PENDING_SHIPMENT
   transition makes replays fail cleanly);
6. `agent_action_log` row (EXECUTED/FAILED) + session pack updated
   (pending card settled, outcome visible to the next orchestrator turn).

A confirmed CREATE_ORDER additionally chains the payment step: the response
carries a `followUp` PAYMENT_CONFIRM card (fresh PAY_ORDER token, also stored
as a pending action in the session pack), so the chat flows
checkout → confirm → "pay now?" without asking the model again. Its confirm
passes through the exact same gate above.

`…/cancel` discards the token and settles the card as cancelled.

Token properties: UUID; TTL 10 min; single-use (consumed atomically);
bound to `userId` + serialized payload at mint time. Duplicate click → second
confirm returns `error.agent.action.used`. Pending, unexpired cards are
carried across turns (and rebuilt on page reload via the state endpoint);
a new prepare result of the same action supersedes and cancels older tokens.

## Result verification (deterministic, replaces "safety re-check of results")

Before hydration the runtime asserts: every product ID referenced by the model's
UI plan appeared in a tool result of this run; prices/names in the final payload
come from the DB hydration step, not from model text.
