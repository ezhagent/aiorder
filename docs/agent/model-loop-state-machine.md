# AgentRun State Machine

Status: accepted · 2026-07-07

## Run states

```
CREATED
  └► UNDERSTANDING          (context pack assembly + language resolution)
        └► PLANNING         (orchestrator model call)
              ├► RESPONDING             (no tools needed)
              └► SAFETY_CHECKING        (per proposed tool call)
                    ├► TOOL_EXECUTING   (LOW risk, allowed)
                    ├► CONFIRM_REQUIRED (MEDIUM/HIGH → ACTION_CONFIRM emitted
                    │                    as a tool result; loop continues)
                    └► REFUSED          (policy denies → refusal tool result)
              TOOL_EXECUTING
                    ├► RESULT_VERIFYING (deterministic invariants)
                    │     └► PLANNING   (next orchestrator iteration)
                    └► TOOL_FAILED
                          └► RECOVERING
                                ├► PLANNING / TOOL_EXECUTING (repair path,
                                │   re-enters validation + safety gate)
                                ├► FALLBACK  (deterministic keyword search)
                                └► CLARIFYING (ask the user)
  RESPONDING
        └► HYDRATING        (UiProtocolAssembler re-reads MySQL)
              └► COMPLETED
  any state ──(budget exhausted / unrecoverable)──► FALLBACK ─► COMPLETED
  FALLBACK also failed ────────────────────────────► FAILED
```

Terminal states: `COMPLETED`, `FAILED`. Every run reaches a terminal state:
budgets are finite, recovery attempts are capped, and FALLBACK is model-free.

## SSE event mapping

| State transition        | SSE event            | Public status text key       |
|-------------------------|----------------------|------------------------------|
| CREATED→UNDERSTANDING   | RUN_STARTED          | agent.status.understanding   |
| →PLANNING               | MODEL_THINKING       | agent.status.thinking        |
| tool proposed           | TOOL_PROPOSED        | agent.status.searching       |
| →SAFETY_CHECKING        | SAFETY_CHECKING      | agent.status.checking        |
| →TOOL_EXECUTING         | TOOL_EXECUTING       | agent.status.searching       |
| tool done               | TOOL_RESULT          | agent.status.comparing       |
| →RECOVERING             | RECOVERING           | agent.status.recovering      |
| →RESPONDING             | RESPONSE_GENERATING  | agent.status.preparing       |
| →HYDRATING/COMPLETED    | UI_UPDATE            | —                            |
| terminal                | RUN_COMPLETED / RUN_FAILED | —                      |

Private model reasoning is never emitted; event payloads carry only public
status keys, tool names, and the final hydrated UI protocol.

## Failure / Retry / Fallback / Risk matrices

### Failure matrix (ErrorType classification — deterministic)

| ErrorType             | Typical cause                              | Recovery skill            |
|-----------------------|--------------------------------------------|---------------------------|
| INVALID_TOOL_NAME     | model invented a tool                      | repair_tool_selection     |
| INVALID_TOOL_ARGS     | schema validation failed                   | repair_invalid_argument   |
| TOOL_EXECUTION_ERROR  | BusinessException from service             | reword_and_retry / clarify|
| EMPTY_RESULT          | search returned nothing                    | relax_constraints         |
| MODEL_TIMEOUT         | provider timeout                           | retry_once_then_fallback  |
| MODEL_HTTP_ERROR      | 4xx/5xx from provider                      | retry_once_then_fallback  |
| MODEL_BAD_OUTPUT      | unparseable orchestrator JSON              | reprompt_strict_json      |
| SAFETY_UNAVAILABLE    | safety slot down                           | fail_closed_confirm       |
| BUDGET_EXHAUSTED      | loop/token/wall-clock cap                  | finalize_with_partial     |

### Retry matrix

| Target                | Max retries | Backoff |
|-----------------------|-------------|---------|
| model call (network)  | 1           | none (budgeted) |
| tool call (repaired)  | 1 per step  | —       |
| recoveries per run    | 2 total     | —       |

### Fallback matrix

| Situation                       | Fallback |
|---------------------------------|----------|
| orchestrator unusable           | deterministic keyword search → PRODUCT_GRID |
| search empty after relax        | popular products (sales desc) + clarification question |
| response generation failed      | template message + last tool results |
| safety unavailable, MEDIUM/HIGH | REQUIRE_CONFIRMATION (fail-closed) |

### Risk matrix — see risk-policy.md (single source of truth).
