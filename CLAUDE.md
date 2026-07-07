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
- Debian 12, installed toolchain:
  - OpenJDK 17 (headless) — `java` / `javac`
  - Apache Maven 3.8.7 — `mvn`
  - Git 2.39.5
- No GUI/browser available; verify web endpoints with `curl`.
- A RunPod server can be provided by the owner if this VM ever becomes insufficient.

## Build & run
- Stack: Spring Boot 3.3 (Java 17), Maven. Skeleton lives at the repo root.
- Build: `mvn -DskipTests package` → `target/web-order-0.0.1-SNAPSHOT.jar`
- Run: `java -jar target/web-order-0.0.1-SNAPSHOT.jar` (port 8080)
- Smoke check: `curl http://localhost:8080/health` → `{"status":"up"}`

## Decision log
- 2026-07-07: Installed OpenJDK 17 + Maven + Git via apt (LTS versions from Debian
  repos, no manual downloads to manage).
