# Few-Shot Format

Status: accepted · 2026-07-07

Stored in `agent_fewshot_example`, editable in the admin UI, linked to a prompt
template. Injected as literal `user` → `assistant` message pairs after the
system prompt (models imitate message-shaped examples far better than
descriptions of examples).

## Record structure

```yaml
scenario: "budget laptop search"          # human label
user_input: "I need a laptop under 5000 for programming"
context_json: {"activeConstraints": {}}   # optional context pack excerpt
expected_tool_calls_json:                 # what the assistant turn shows
  [{"tool":"search_products","arguments":{"category":"Computers & Office",
    "maxPrice":5000,"features":["programming","memory"],"limit":6}}]
expected_output_json:                     # final-answer example (alternative to tool calls)
  {"message":"…","uiPlan":{…}}
tags: "PRODUCT_SEARCH,MULTILINGUAL"       # comma-separated, drives selection
priority: 10                              # higher wins within a tag
enabled: true
```

An example provides either `expected_tool_calls_json` (rendered as an assistant
tool-call turn) or `expected_output_json` (rendered as an assistant JSON reply),
or both (two assistant turns). Negative examples are supported by convention:
tag `NEGATIVE`, `user_input` holds the bad request, `expected_output_json`
holds the correct refusal/clarification — they teach what *not* to do while
still being a valid example pair.

## Selection strategy (§23.3 decisions)

- **How many:** 2–5 per request, trimmed to the token budget (examples are the
  first thing dropped when the context pack is large).
- **Selection:** rule-based tag matching in v1 — the resolved intent bucket
  (keyword heuristics + previous turn intent) maps to tags:
  `PRODUCT_SEARCH → search examples`, `PRODUCT_COMPARE → compare`,
  `ORDER_QUERY → orders`, `CART/CHECKOUT → prepare`, plus always-on
  `UNSAFE_PAYMENT` + `INVALID_TOOL_CALL` negatives for the safety slot.
  Embedding retrieval (Example RAG) is a later phase.
- **Multilingual:** examples carry no language column; the system prompt sets
  the response language and one MULTILINGUAL example demonstrates a zh question
  answered in zh. Tool-call JSON is language-neutral.
- **Invalidation on schema change:** examples reference tool names/args; the
  admin test console validates every enabled example against the current
  registry schemas and flags mismatches (`invalid` badge); flagged examples are
  skipped at assembly time.
- **Versioning:** examples belong to a prompt template; templates carry
  `version`. Editing in admin bumps `updated_at`; disabled rows are kept for
  history rather than deleted.
- **Effectiveness evaluation:** `agent_trace` records tool-call validity per
  run; the admin trace view aggregates tool-call success rate, which is the
  metric to watch when editing the few-shot set (documented manual process for
  this phase).
