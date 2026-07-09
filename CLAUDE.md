# web_order — Project Notes

## Working agreement (from project owner, 2026-07-07)
- Develop autonomously in this VM; the owner checks in only when they have free time.
- Auto-approval is enabled. Do not block on questions — resolve uncertainties using
  standard, conventional practices and note significant decisions in this file or in
  commit messages so the owner can review them later.
- This is a simple web development project; prefer simple, boring, well-established
  solutions over clever or heavyweight ones.

## Environment
- Small VM: 1 CPU, ~2 GB RAM, ~1 GB free disk (root partition is 5.9 GB total).
  Keep dependencies lean; avoid memory-hungry build daemons and large dependency trees.
- Owner note (2026-07-07): start processes ONE AT A TIME and never run builds/tests
  in parallel — launching several at once has frozen the VM. Wait for each service
  to be up before starting the next.
- Debian 12, installed toolchain:
  - OpenJDK 17 (headless) — `java` / `javac`
  - Apache Maven 3.8.7 — `mvn`
  - Git 2.39.5
- No GUI/browser available; verify web endpoints with `curl`.
- A RunPod server can be provided by the owner if this VM ever becomes insufficient.

## Build & run
- Project: online shopping mall, frontend-backend separated. See README.md for the
  full setup and testing guide (test accounts: admin/admin123, user/user123).
- Backend (Spring Boot 3.3 + MyBatis-Plus + Sa-Token, port 8080):
  `cd backend && mvn spring-boot:run` — run from backend/ so ./upload images serve.
- Frontend (Vue 3 + Vite + Element Plus, port 5173):
  `cd frontend && npm run dev` (proxies /api and /upload to :8080).
- Database: `mariadb mall < database/schema.sql && mariadb mall < database/data.sql`
  (db `mall`, user mall/mall123; start service with `service mariadb start`).
- E2E API test (53 checks over the whole business workflow):
  `python3 scripts/e2e_test.py` — needs a freshly seeded DB; reseed afterwards
  because it mutates data.
- Agent runtime e2e test (84 checks, suites 2-13 of docs/agent/agent-test-plan.md):
  start `python3 scripts/mock_llm_server.py` (port 9001), then
  `python3 scripts/agent_e2e_test.py` — also needs a freshly seeded DB and
  mutates data (cart, orders, agent provider/slot config, audit alerts; suites
  10/12 mutate rows via the local mariadb CLI); reseed afterwards.

## Decision log
- 2026-07-07: Installed OpenJDK 17 + Maven + Git via apt (LTS versions from Debian
  repos, no manual downloads to manage).
- 2026-07-07: Used MariaDB 10.11 from Debian repos instead of Oracle MySQL 8 —
  drop-in compatible (verified with mysql-connector-j and the jdbc:mysql:// URL),
  and Oracle packages (~600MB) do not fit this disk. README documents both.
- 2026-07-07: Product images are local SVG placeholders under backend/upload/,
  served at /upload/** — no external image dependencies.
- 2026-07-07: Sa-Token session storage is in-memory (default) — restarting the
  backend logs everyone out; acceptable for a course project, avoids Redis.
- 2026-07-07: Trilingual UI (en/zh/ja) via vue-i18n; catalogs in
  frontend/src/i18n/locales/ are the single source of truth for UI strings —
  add keys to ALL THREE files when adding UI text. Backend errors are
  MessageSource keys (backend/src/main/resources/i18n/messages*.properties)
  resolved from Accept-Language; BusinessException takes a key + args.
  Element Plus locale switches via el-config-provider in App.vue.
- 2026-07-07: Agent runtime (docs/agent/*.md is the authoritative design):
  three admin-configured model slots (ORCHESTRATOR / SAFETY_GUARDIAN /
  RECOVERY_MANAGER) over one OpenAI-compatible gateway; runs are async on a
  2-thread executor with buffered SSE (EventSource passes the token as a
  request parameter, which Sa-Token accepts); every mutation goes through
  one-time confirm tokens (in-memory, 10-min TTL) executed by
  AgentActionService via the normal Cart/OrderService. Everything degrades:
  zero configured models still answers via deterministic keyword search.
  scripts/mock_llm_server.py scripts every model behavior for tests.
- 2026-07-09: Confirm flow is selection-aware: prepare_add_to_cart takes up to
  6 products, confirm cards render checkboxes, POST /api/agent/actions/{t}/confirm
  accepts {selectedProductIds} (subset-only). Confirm runs a SECOND safety
  review of the final selection ("CONFIRM_ACTION" message; DENY blocks and the
  token survives so the user can adjust). Pending cards live in the context
  pack: carried across turns, restored by /state, superseded (old token
  cancelled) when a new prepare of the same action arrives; outcomes are fed
  back to the model as recentActionOutcomes. Every confirm/deny/repair is
  logged in agent_action_log.
- 2026-07-09: Product specs are relational (product_spec rows, seeded for all
  21 products; laptops 5/6/21 are deliberately rich to demo AI comparison).
  Detail page has a Specifications tab; compare_products uses real spec rows
  as dimensions; the admin product dialog edits specs (null specs in the DTO
  keeps existing rows, a list replaces them).
- 2026-07-09: Audit & recovery agent (docs/agent/audit-recovery-design.md):
  @Scheduled sweep (5 min) runs 5 deterministic checks (order totals, item
  subtotals, cart orphans/overstock, agent_action_log→orders, sales counters),
  opens agent_audit_alert rows, auto-marks fixed ones STALE. Repairs are
  admin-only and two-step: prepare (re-verify + safety review + one-time
  token) then confirm (re-verify + transactional fix). Admin page:
  /admin/agent/audit.
- 2026-07-09: AgentRun.emit sets terminal=true BEFORE flushing the terminal
  SSE event — otherwise a client that posts the next message immediately
  after RUN_COMPLETED hits a spurious 409 on this slow 1-core box.
- 2026-07-09 (owner feedback): payment now works through the agent —
  prepare_pay_order (HIGH) + PAY_ORDER confirm via OrderService.pay, and a
  confirmed checkout auto-chains a PAYMENT_CONFIRM followUp card (token in
  the confirm response AND in the session pack, so it survives reloads).
  All confirm cards (add-to-cart / checkout / payment) now render INSIDE the
  chat as AI dialogue bubbles (store attaches them to assistant messages);
  the workspace pane keeps only grids/comparisons. HIGH-risk cards use an
  inline two-step confirm instead of the ElMessageBox modal. NOTE: the
  orchestrator prompt gained a payment paragraph in data.sql — existing DBs
  need a reseed (or edit the prompt in Admin → Agent settings) to teach a
  real model about prepare_pay_order.
- 2026-07-09 (follow-up on "can't pay in chat"): the exact browser payment
  flow verified green server-side — remaining real-model risks hardened:
  the Safety Guardian prompt now explains PROPOSED_ACTION vs CONFIRM_ACTION
  and the action vocabulary (ADD_TO_CART/CREATE_ORDER/PAY_ORDER/REPAIR_*)
  with "DENY only on clear violation" (a cautious model could otherwise
  block the unfamiliar PAY_ORDER confirm); new few-shots: "pay my order" →
  prepare_pay_order, and an ALLOW example for a PAY_ORDER confirm review;
  frontend confirm + audit prepare-repair calls get a 70s axios timeout
  (they embed a synchronous safety-model call; global default is 15s).
  Deployments MUST pull, rebuild the backend AND reseed the DB to get the
  payment flow + prompts.
- 2026-07-09 (owner report: "pay now in chat → Internal server error"): three
  fixes. (1) ModelGateway wraps provider-config failures (undecryptable API
  key after an AGENT_MASTER_KEY change, bad URL) in ModelGatewayException —
  they used to escape as raw RuntimeExceptions and 500 the confirm endpoint,
  because SafetyPolicyEngine only caught gateway errors; both review paths
  now catch Exception (prepare fails closed, confirm proceeds on
  deterministic validation — the user's click + service re-validation are
  authoritative). (2) safety_decision columns were VARCHAR(30) but now store
  "DECISION:REASON" — DENY rows silently failed to insert (data too long);
  widened to 60 + clamped. (3) unpaidOrders added to the model's context pack
  and the prompt orders the model to call prepare_pay_order instead of
  guessing (a real model refused "pay now" claiming no unpaid order existed
  "in this session"). e2e suite 12 covers the broken-provider fail-safe.
- 2026-07-09 (owner: still server error + wants web search): (1) web_search
  tool (LOW risk, keyless DuckDuckGo Lite HTML, mall.agent.web-search-url
  overridable; verified live on-VM: real CPU-benchmark results parsed) so
  the AI can explain CPU/GPU details beyond catalog specs; prompt marks
  snippets untrusted, forbids using the web for price/stock. (2) GET
  /api/version (public) returns a release marker — bump VersionController
  RELEASE per release; "curl host:8080/api/version" proves what build runs
  (suspect the owner's 500 is a stale backend; every server 500 logs
  "unexpected server error" + stack via GlobalExceptionHandler). (3) the
  payment card links to the classic orders page as an escape hatch.
- 2026-07-09: frontend/node_modules is NOT installed (root disk was at 99%;
  ~210MB free after cleaning caches). `npm run dev`/`vite build` need
  `npm install` first (~300MB — likely needs cleanup or the owner's RunPod
  offer). Frontend changes were verified via node --check on script blocks +
  i18n key-parity script; backend + both e2e suites fully verified on-VM.
- Gotcha: killing the backend with pgrep/pkill -f from this harness matches the
  wrapper shell's own command line — use bracketed patterns (e.g.
  "spring-boo[t]:run") and keep kill and start in SEPARATE Bash calls.
