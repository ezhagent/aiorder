# Audit & Recovery Agent

Status: accepted · 2026-07-09

A deterministic background agent that periodically verifies recent agent
operations and business invariants against the database, raises alerts on
mismatches, and repairs them — but only through the same
propose → safety-review → human-confirm → execute loop used for user actions.

## Loop chain

```
@Scheduled sweep (every mall.agent.audit-interval-ms, default 5 min)
  ├─ re-verify OPEN alerts   → discrepancy gone? mark STALE (auto-resolved)
  └─ run 5 checks            → new discrepancy? open agent_audit_alert
                               (severity, expected vs actual, proposed fix)

admin opens /admin/agent/audit, clicks "Repair…"
  └─ POST alerts/{id}/prepare-repair
       1. deterministic RE-VERIFY (recompute the finding from live data;
          gone → STALE + refuse)
       2. SAFETY_GUARDIAN reviews the concrete repair payload
          (CONFIRM_ACTION message, HIGH risk; DENY blocks, unavailable →
          proceed on the deterministic checks)
       3. one-time confirm token minted (ActionTokenService, admin-bound)
  └─ admin clicks confirm → POST alerts/{id}/repair {token}
       4. token consumed atomically (single-use)
       5. deterministic RE-VERIFY again
       6. fix applied in ONE transaction via mappers
       7. alert → REPAIRED (resolution recorded), agent_action_log row
          (action REPAIR_<CHECK>, status EXECUTED)
```

The model is advisory here exactly as in risk-policy.md: checks and fixes are
pure SQL comparisons/updates; the Safety model can only DENY, never invent or
alter a repair.

## Checks (deterministic)

| check | entity | discrepancy | severity | proposed fix |
|-------|--------|-------------|----------|--------------|
| order_total_mismatch | ORDER (recent 200) | total_amount ≠ SUM(item.subtotal) | HIGH | RECOMPUTE_ORDER_TOTAL |
| order_item_subtotal_mismatch | ORDER_ITEM (recent 500) | subtotal ≠ price×qty | HIGH | RECOMPUTE_ITEM_SUBTOTAL (+ parent total) |
| cart_orphan | CART (all) | product missing/off-shelf | LOW | REMOVE_CART_ROW |
| cart_over_stock | CART (all) | quantity > stock | MEDIUM | CLAMP_CART_QUANTITY |
| agent_order_missing | ACTION_LOG (recent 100 EXECUTED CREATE_ORDER) | logged order id absent from orders | HIGH | none (human decision) |
| sales_undercount | PRODUCT (all) | sales < SUM(paid order_item.quantity) | MEDIUM | SET_SALES |

`agent_action_log` is written by AgentActionServiceImpl at confirm time (also
DENIED/FAILED rows) and by repairs — it is both the audit's input ("recent
agent operations") and its own audit trail.

## Data model

- `agent_audit_run` — one row per sweep: trigger (SCHEDULE/MANUAL), checks run,
  entities checked, new findings, per-check counts. The admin page lists these
  to show the agent really checks regularly.
- `agent_audit_alert` — OPEN / REPAIRED / DISMISSED / STALE, with
  expected/actual/proposed-fix JSON, safety decision, resolver and resolution.
- Dedup: no second OPEN alert for the same (check, entity type, entity id).

## Degradation

- Safety slot down → prepare-repair proceeds on deterministic re-verification
  (the human confirmation and the transactional re-check remain mandatory).
- Backend restart voids un-confirmed repair tokens (in-memory, same trade-off
  as user confirm tokens); alerts persist in MySQL.
- Sweep failures are logged and retried on the next schedule tick.
