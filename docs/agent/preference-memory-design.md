# Preference Memory Design

Status: accepted (schema + pipeline) · 2026-07-07 · Implementation phase: P2
(table created now; extraction/projection wired in P2)

## Pipeline

```
Event (view / add-to-context / compare / favorite / cart / purchase / explicit statement / reject)
→ Preference Extraction (rule-based; explicit statements from orchestrator's constraints output)
→ Confidence Update (bounded additive)
→ Weight Decay (exponential, per read)
→ user_preference rows (MySQL)
→ Session Projection (top-N snapshot into new sessions' context pack)
```

## Decisions (§23.6)

- **Page views** create only weak signals (weight +0.05, confidence low);
  they can never dominate explicit statements.
- **Event weights:** view 0.05 · add_to_context 0.2 · compare 0.1 ·
  favorite 0.3 · add_to_cart 0.3 · purchase 0.5 · explicit statement 0.8 ·
  explicit rejection −0.8.
- **Conflict rule:** explicit beats implicit — "I don't like gaming-style"
  (source=EXPLICIT) outweighs clicks (source=IMPLICIT); an implicit signal
  never overwrites an explicit one, it only decays it.
- **Scenario separation:** yes — `context_json.scenario` ∈
  {study, office, travel, gift, general}; projection prefers rows matching the
  session's detected scenario, falls back to general.
- **Decay:** `weight * exp(-decay_rate * days_since_last_seen)`, default
  decay_rate 0.02/day (half-life ≈ 35 days); rows below 0.05 effective weight
  are ignored and eventually purged.
- **User control:** profile page section lists preferences with delete buttons
  (`GET/DELETE /api/user/preferences[/{id}]`) — planned with P2 wiring.
- **Temporary-task guard:** signals only persist to long-term rows when seen in
  ≥2 distinct sessions OR explicitly stated; single-session activity stays in
  the session context pack.
- **Storage:** MySQL `user_preference` table first (schema in §18.10 of the
  main design). A graph DB (Neo4j) is justified only when we have multi-hop
  relation queries (compatible-with / complements chains) and >100k edges —
  not before.
