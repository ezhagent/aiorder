# Recovery Skills

Status: accepted · 2026-07-07

Recovery is layered: deterministic classification → skill selection (Recovery
model if configured, else rule table) → skill execution → re-validation →
re-safety-check → retry/fallback/clarify. Budgets: ≤1 retry per failed step,
≤2 recoveries per run.

## Skill catalog (seeded into `agent_recovery_skill`)

| skill_name              | trigger_error_type   | behaviour |
|-------------------------|----------------------|-----------|
| repair_invalid_argument | INVALID_TOOL_ARGS    | coerce types (string→number), clamp ranges, drop unknown fields; if still invalid → reprompt orchestrator with the validator message |
| repair_tool_selection   | INVALID_TOOL_NAME    | map to nearest registered tool by name similarity; no match → reprompt with tool list |
| relax_constraints       | EMPTY_RESULT         | drop `features`, then widen price bounds ±30%, then category-only; each relaxation is disclosed in the final answer |
| reword_and_retry        | TOOL_EXECUTION_ERROR | feed the BusinessException message key back to the orchestrator as a tool error result for one corrected attempt |
| reprompt_strict_json    | MODEL_BAD_OUTPUT     | re-ask with "output ONLY the JSON object" + the parse error; second failure → fallback |
| retry_once_then_fallback| MODEL_TIMEOUT / MODEL_HTTP_ERROR | one immediate retry; then deterministic fallback |
| fail_closed_confirm     | SAFETY_UNAVAILABLE   | convert action to REQUIRE_CONFIRMATION |
| finalize_with_partial   | BUDGET_EXHAUSTED     | assemble answer from successful tool results only |
| safe_keyword_search     | (terminal fallback)  | regex keyword+price extraction from raw user text → ProductService.storePage → PRODUCT_GRID + static suggestions |
| ask_clarification       | (last resort)        | localized clarification question, keeps session usable |

## Recovery Manager (model C)

Input: original goal, failed step, ErrorType, observation (validator/exception
message), available skills, remaining retry budget, forbidden actions.
Output schema:

```json
{ "recoveryAction": "REPAIR_TOOL_ARGUMENTS|RETRY|FALLBACK|CLARIFY",
  "skill": "repair_invalid_argument", "retryTarget": "ORCHESTRATOR|TOOL",
  "maxRetry": 1, "repairHint": "maxPrice must be numeric",
  "fallback": "SAFE_KEYWORD_SEARCH" }
```

Constraints enforced by the runtime regardless of model output: chosen skill
must exist and match the ErrorType's allowed set; retry budget is the
runtime's counter, not the model's `maxRetry`; repaired calls re-enter
validation + safety. If the Recovery slot is disabled or errors, the rule
table above picks the skill directly — recovery is fully functional with zero
models available.

## Loop prevention

A recovery may not recover itself: if a skill's retry fails, the next hop is
forced down the ladder (fallback → clarify), never sideways. The global
model-call and wall-clock budgets bound everything else.
