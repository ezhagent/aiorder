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
- Agent runtime e2e test (41 checks, suites 2-8 of docs/agent/agent-test-plan.md):
  start `python3 scripts/mock_llm_server.py` (port 9001), then
  `python3 scripts/agent_e2e_test.py` — also needs a freshly seeded DB and
  mutates data (cart, orders, agent provider/slot config); reseed afterwards.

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
- Gotcha: killing the backend with pgrep/pkill -f from this harness matches the
  wrapper shell's own command line — use bracketed patterns (e.g.
  "spring-boo[t]:run") and keep kill and start in SEPARATE Bash calls.
