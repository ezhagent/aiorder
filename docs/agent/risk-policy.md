# Risk Policy

Status: accepted · 2026-07-07

Single source of truth for action risk. The table is deterministic code
(`RiskLevel` per registered tool); the Safety model is advisory on top of it.

## Levels

| Level  | Tools | Gate |
|--------|-------|------|
| LOW    | search_products, compare_products, get_product_detail, get_current_context, get_my_orders, get_order_status | auto-execute; no Safety model call |
| MEDIUM | prepare_add_to_cart (1–6 products per card; → add_to_cart, remove_from_cart, change_cart_quantity, favorite/unfavorite when added) | Safety review + user confirmation (checkbox selection + one click) + confirm-time re-review |
| HIGH   | prepare_checkout (→ create_order), prepare_pay_order (→ simulate_payment; also auto-chained after a confirmed checkout), cancel_order, confirm_receipt; REPAIR_* audit fixes (admin) | Safety review + strong confirmation (explicit preview + two-step in-chat confirm) + confirm-time re-review |

Core rule (invariant, enforced by there being no other execution path):

```
Agent proposes → Safety reviews proposal → Backend validates → UI asks
  → User adjusts checkbox selection & clicks → Safety re-reviews the FINAL
  selection → Business API re-validates & executes → outcome logged
  (agent_action_log) & fed back into the session context
```

The same shape gates admin repairs of audit alerts
(see audit-recovery-design.md): audit agent proposes a fix → Safety reviews →
admin confirms with a one-time token → deterministic re-verify → transactional
repair.

## Safety Guardian invocation

- **Proposal review** (`PROPOSED_ACTION`, inside the run): called only for
  MEDIUM/HIGH proposals; input = proposed tool + args + user identity context
  + risk level + business invariants; output schema =
  `{decision: ALLOW|REQUIRE_CONFIRMATION|DENY, riskLevel, requiresUserConfirmation, reasonCode, rewrite?}`.
- **Confirmation review** (`CONFIRM_ACTION`, outside the run, at click time):
  re-reviews the FINAL user-adjusted selection (and audit repair payloads).
  The human confirmation has already happened, so the only effective verdict
  is DENY; anything else proceeds to deterministic re-validation.
- The engine takes the **stricter** of (deterministic table, model decision):
  the model can escalate LOW→confirm or deny, it can never downgrade
  MEDIUM/HIGH to auto-execute. `rewrite` suggestions re-enter validation.
- Safety slot unavailable → fail-closed for proposals: MEDIUM/HIGH keep their
  mandatory confirmation (which they have anyway) and any model-flaggable
  extras are skipped; DENY-worthy heuristics (below) still run
  deterministically. At confirmation time unavailability does not block the
  user: the click + full business re-validation remain the authority.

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
