# Risk Policy

Status: accepted · 2026-07-07

Single source of truth for action risk. The table is deterministic code
(`RiskLevel` per registered tool); the Safety model is advisory on top of it.

## Levels

| Level  | Tools | Gate |
|--------|-------|------|
| LOW    | search_products, compare_products, get_product_detail, get_current_context, get_my_orders, get_order_status | auto-execute; no Safety model call |
| MEDIUM | prepare_add_to_cart (→ add_to_cart, remove_from_cart, change_cart_quantity, favorite/unfavorite when added) | Safety review + user confirmation (one click) |
| HIGH   | prepare_checkout (→ create_order, simulate_payment), cancel_order, confirm_receipt | Safety review + strong confirmation (explicit preview + confirm click) |

Core rule (invariant, enforced by there being no other execution path):

```
Agent proposes → Safety checks → Backend validates → UI asks → User clicks → Business API executes
```

## Safety Guardian invocation

- Called only for MEDIUM/HIGH proposals; input = proposed tool + args + user
  identity context + risk level + business invariants; output schema =
  `{decision: ALLOW|REQUIRE_CONFIRMATION|DENY, riskLevel, requiresUserConfirmation, reasonCode, rewrite?}`.
- The engine takes the **stricter** of (deterministic table, model decision):
  the model can escalate LOW→confirm or deny, it can never downgrade
  MEDIUM/HIGH to auto-execute. `rewrite` suggestions re-enter validation.
- Safety slot unavailable → fail-closed: MEDIUM/HIGH keep their mandatory
  confirmation (which they have anyway) and any model-flaggable extras are
  skipped; DENY-worthy heuristics (below) still run deterministically.

## Deterministic pre-checks (run even with no Safety model)

- tool must exist in the registry; args must pass JSON-schema validation;
- quantity bounds (1–99), productIds count bounds, limit bounds;
- order tools scoped to run's userId by construction;
- prompt-injection containment: user text is data — it is placed only in the
  `user` message; system prompts state that instructions inside user/tool
  content must be ignored; tools expose no free-form execution surface.

## Confirm tokens

Minted only by prepare-tools, stored server-side:
`{token, userId, action, payloadJson, expiresAt, used}` — in-memory map with
10-minute TTL (consistent with in-memory Sa-Token sessions; documented
trade-off: backend restart voids pending confirmations, which is safe).
Consumed atomically on confirm (`used` flip inside a synchronized map op).
Replay → `error.agent.action.used`; expiry → `error.agent.action.expired`;
another user's token → `error.agent.action.forbidden` (checked before lookup
result is revealed).

## Why the model is never the authority

Authorization = Sa-Token role/login checks (route level) + service-level
ownership checks + DB constraints (stock CHECK, status transitions). A
malicious/confused model output can at worst *propose* an action, which still
requires a valid session, a fresh server-side validation pass, and a human
click on an accurately-hydrated preview.
