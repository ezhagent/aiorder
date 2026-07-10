# Agent Runtime Design

Status: accepted · 2026-07-07
Scope: current phase — remote OpenAI-compatible APIs only (no local models, no SGLang).

## 1. Overview

One user message = one **AgentRun**. A run is executed asynchronously on a small
worker pool; the HTTP call that posts the message returns a `runId` immediately,
and the client watches `GET /api/agent/runs/{runId}/events` (SSE) for progress
and the final structured response.

```
POST /api/agent/sessions/{id}/messages  ──►  runId
GET  /api/agent/runs/{runId}/events     ──►  RUN_STARTED … UI_UPDATE … RUN_COMPLETED
```

Components (all plain Spring beans, no new frameworks):

| Component            | Responsibility |
|----------------------|----------------|
| `AgentSessionService`| session CRUD, message persistence, context products |
| `LanguageResolver`   | pick the response language (see priority below) |
| `ContextManager`     | assemble the Context Pack within a token budget |
| `PromptManager`      | load prompt template + few-shots for a slot |
| `ModelGateway`       | OpenAI-compatible `/chat/completions` HTTP client |
| `ToolRegistry`       | schema-validated business tools (no SQL access) |
| `SafetyPolicyEngine` | deterministic risk table + optional Safety model |
| `RecoveryManager`    | deterministic skills + optional Recovery model |
| `ResearchProductReviewsTool` | the REVIEW_RESEARCHER sub-agent (fourth slot): web sources → cited findings (tool-contracts.md) |
| `AgentOrchestrator`  | the run loop (below) |
| `ActionTokenService` | one-time, user-bound confirm tokens |
| `AgentActionService` | confirm/cancel of prepared actions: selection filter, confirm-time safety re-review, execution, `agent_action_log` |
| `AgentAuditService`  | scheduled audit sweeps + gated repairs (audit-recovery-design.md) |
| `TraceService`       | writes `agent_trace` rows per step |
| `UiProtocolAssembler`| hydrates component product IDs from MySQL |

Pending confirmations are part of the session: unexpired ACTION_CONFIRM /
CHECKOUT_PREVIEW / PAYMENT_CONFIRM cards are stored in the context pack,
re-emitted with every turn (and by the state endpoint after a reload),
summarized for the orchestrator as `pendingConfirmations`, and superseded
(old token cancelled) when a new prepare result of the same action arrives.
Settled outcomes appear as `recentActionOutcomes`, so the model never has to
guess whether the user actually confirmed. The frontend renders these cards
inside the conversation as assistant dialogue boxes (the workspace pane shows
only grids and comparisons); a confirmed checkout chains its PAYMENT_CONFIRM
card without another model call.

The workspace is STICKY with toggle semantics: the last PRODUCT_GRID and
COMPARISON_TABLE persist in `lastUiPlan` across turns until the model plans a
new component of the same type or sets `intentShift` (which clears them), so
asking for a comparison keeps the product grid on screen and the model never
has to re-emit components just to keep them visible. SOURCE_LIST and
SUGGESTED_QUESTIONS remain per-turn.

## 2. The three-model call sequence (§23.1 Q1–Q8)

```
user message
  └► ORCHESTRATOR (model A)
        ├─ no tool calls → final answer → hydrate → respond
        └─ tool calls[]
             for each call:
               1. deterministic schema validation (ToolRegistry)
               2. deterministic risk classification (risk-policy.md)
               3. LOW           → allow (no model B call)
                  MEDIUM/HIGH   → SAFETY_GUARDIAN (model B) advisory review
               4. LOW           → execute via business service
                  MEDIUM/HIGH   → never executed inside the run; the tool
                                  returns an ACTION_CONFIRM payload instead
             tool results appended as role=tool messages
        └► ORCHESTRATOR again (next iteration) … until final answer
failure at any step
  └► error classified (deterministic ErrorType)
        └► RECOVERY_MANAGER (model C if configured, else rule table)
              → repaired call re-enters step 1 (validation + safety) — recovery
                can modify arguments or pick a different tool, but can NEVER
                bypass validation or the safety gate (§23.1 Q8: no)
```

Answers to §23.1:

1. Sequence: A proposes → deterministic validate → B reviews (MEDIUM/HIGH only)
   → execute or confirm-gate → results back to A. C is invoked only on failures.
2. B inspects only MEDIUM/HIGH proposals. LOW read-only tools are classified
   deterministically and skip B — cheaper and B adds nothing for read-only search.
3. Tool *results* are not re-inspected by B. Results come from our own business
   services (trusted); a deterministic verifier checks result/shape invariants
   (e.g. product IDs exist, prices from DB) before hydration.
4. C never calls A's model itself; it returns a Repair Plan and the orchestrator
   loop re-invokes A or re-executes the repaired tool call.
5. A never calls C; the runtime invokes C when a step fails.
6. C may modify tool arguments (`REPAIR_TOOL_ARGUMENTS`).
7. C may select a different tool (`FALLBACK_TOOL`), from the same registry only.
8. C cannot bypass B: repaired calls re-enter the same gate. Enforced in code —
   there is exactly one execution path (`executeGated`) and it always classifies
   risk first.

## 3. Budgets and loop protection (§23.1 Q9–Q11)

Hard limits per run, enforced by counters in `AgentRun`:

| Budget                    | Limit |
|---------------------------|-------|
| orchestrator iterations   | 4 |
| tool executions           | 8 |
| total model calls (A+B+C) | 10 |
| recovery attempts         | 2 (max 1 retry per failed step) |
| wall clock                | 90 s (real providers + the research sub-agent need headroom; the REVIEW_RESEARCHER distill call is additionally capped at 20 s inside its tool) |
| context pack size         | ~6 000 tokens (chars/4 estimate) |

When any budget is exhausted the run finalizes with the best available data:
last successful tool results → plain product grid + apology message; never an
infinite loop, never a silent hang. Models cannot call each other directly —
only the orchestrator loop invokes models, so cycles are structurally impossible.

Loop breaker: an identical (tool, arguments) call is executed at most twice per
run; further repeats receive an explicit error result telling the model to use
the data it already has — a stuck model degrades in one iteration instead of
draining the whole budget.

## 4. Degradation ladder (§23.1 Q12–Q15)

| Failure                         | Behaviour |
|---------------------------------|-----------|
| Safety model down/unconfigured  | **fail-closed** for MEDIUM/HIGH (action becomes REQUIRE_CONFIRMATION or is refused); LOW proceeds on the deterministic classification (fail-open is safe: read-only) |
| Recovery model down             | deterministic recovery table (`agent_recovery_skill` rows map ErrorType → skill); no model needed |
| Orchestrator model down         | **deterministic fallback**: naive keyword + price extraction from the raw message → `ProductService.storePage` → PRODUCT_GRID + static suggested questions + an honest "assistant is degraded" note |
| Everything down                 | the classic mall (browse/search/cart/checkout) is untouched and fully functional; the AI home shows the fallback path |

The user always receives a terminal SSE event (`RUN_COMPLETED` or `RUN_FAILED`
with a friendly, localized message). `RUN_FAILED` is reserved for internal
errors *after* fallback also failed — expected to be rare.

## 5. Authority model

Models are advisory. Deterministic code is authoritative:

- identity: Sa-Token login id, taken from the HTTP session that created the run
  — never from model output;
- ownership: existing services already scope queries by `userId`;
- stock/price/status: existing service validation;
- writes: **no tool writes to the DB.** MEDIUM/HIGH tools only mint an
  ACTION_CONFIRM token; the actual mutation happens when the user confirms and
  the normal business API (CartService/OrderService) executes with full checks.

## 6. Concurrency & resources (1-CPU VM)

- Run executor: fixed pool of 2 threads, queue 16; posting a message while the
  session has an active run returns 409 (`error.agent.run.active`).
- SSE: `SseEmitter` (servlet, no WebFlux). Events are also buffered in the run
  object so a late/reconnecting subscriber replays the full event list.
- Model HTTP calls: JDK `java.net.http.HttpClient`, per-provider timeout.
- Runs are held in an in-memory registry for 10 minutes after completion; the
  durable record is `agent_message` + `agent_trace`.

## 7. What happens when… (§23.2 tail cases)

- **Tool succeeds, response generation fails** → recovery invokes A once more;
  if that fails, the runtime auto-assembles a response from the tool results
  (template message + PRODUCT_GRID) — the tool work is never wasted.
- **Model output ok, SSE dropped** → run keeps executing server-side; events
  are buffered; the client reconnects to `/runs/{id}/events` and replays. The
  final message is persisted in `agent_message`, so a full page reload rebuilds
  state from `GET /sessions/{id}` + `GET /sessions/{id}/state`.
- **UI state rebuild** → `state_json` on the session stores the last UI plan
  (component list with product IDs); the state endpoint re-hydrates products
  fresh from MySQL.
