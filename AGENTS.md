# AGENTS.md

Instructions for AI coding agents (Claude Code, Codex, Cursor, Copilot…) working in this repository.
Humans: start with [CONTRIBUTING.md](CONTRIBUTING.md), which covers the same ground in more detail.

## What this is

MhorPorn Queue System (หมอพรออนไลน์): a hospital queue server. Patients book from home (web page or the Android app
[MhorPorn-Queue-App](https://github.com/Joeboontoub/MhorPorn-Queue-App)), nurses triage, doctors call patients in,
and a TV display shows the queue. Live updates over WebSocket (STOMP), push alerts via Firebase Cloud Messaging.
Stack: Java 21, Spring Boot 4 (Web, Data JPA, Security, WebSocket), Thymeleaf, MySQL 8, Firebase Admin SDK, Maven.

## Commands

| Task                         | Command                            |
| ---------------------------- | ---------------------------------- |
| Build (what CI runs)         | `./mvnw -B verify`                 |
| Run locally (needs MySQL)    | `./mvnw spring-boot:run`           |
| Bilingual docs check         | `node scripts/check-bilingual.mjs` |

Requirements: JDK 21, MySQL 8, Node.js 24 (docs check only). There are no automated tests yet; CI compiles and
packages the server and checks the docs. For behaviour changes, run the server and try the flow by hand.

## Where things live

- `src/main/java/com/example/MhorPorn/`: `config/` (security, WebSocket), `controller/` (web pages and
  `AppBookingApiController` for `/api/v1`), `service/`, `entity/`, `repository/`.
- `src/main/resources/templates/`: Thymeleaf pages. `application.properties`: non-secret settings.
- `application-local.properties.example`: template for local secrets (copy to `application-local.properties`).
- `docs/`: README screenshots.

## Rules (and why)

1. **Never commit secrets or real patient data.** The DB password comes from `DB_PASSWORD` or
   `application-local.properties`; the Firebase key is `firebase-service-account.json`. Both are git-ignored.
   Use made-up test data in issues, screenshots and fixtures. Why: the repository is public; a DB password once
   leaked here and had to be changed, and patient data is protected by law (PDPA).
2. **The public API (`/api/v1`) must never return personal data**, and queue status is looked up only by its random
   UUID token, never by a sequential ID. Why: the API has no login.
3. **Keep the API compatible with the Android app.** Changing a path or JSON field in `/api/v1` needs a matching change
   in MhorPorn-Queue-App. Why: installed apps keep calling the old shape.
4. **Send WebSocket updates and push alerts only after the transaction commits** (`QueueEventPublisher`). Why:
   otherwise screens read data that is not saved yet.
5. **Everything on GitHub is bilingual: Thai first, then English.**
   - README.md, CONTRIBUTING.md, SECURITY.md: one file each, English under `<a id="english"></a>`, same headings in
     both languages (`scripts/check-bilingual.mjs` enforces this in CI).
   - PR and issue bodies: Thai, `---`, English. PR/issue templates and label descriptions are bilingual.
   - PR titles and commit subjects: `English / ไทย`, imperative, under ~72 characters. If both do not fit, English
     subject and Thai as the first body line. Commit bodies: Thai, then English. PRs are squash-merged.
   - English only: branch names, label names, CI job names, code comments and this file.
     Dependabot PR titles are English only too; write bilingual comments on them.
   Why: teammates who are not strong in English must be able to follow every change; separate translations drift.
6. **Do not weaken the repository protection.** Keep CI least-privilege (`permissions: contents: read`), without
   secrets or deploy steps, keep actions pinned to full commit SHAs, and do not remove the `check-build` job,
   which the `main` ruleset requires. Why: the repository is public.
7. **Ask the maintainer before anything hard to undo or visible to others**: dropping or changing a database
   (including `mhorporn_db` with `ddl-auto=update`), deploying, pushing, force-pushing, deleting files or branches,
   and merging pull requests. Back up a database before running a new version against it.
   Explain what will happen and wait for a yes; approval for one action does not cover the next.
   Why: patient data cannot be recovered once it is changed or deleted, and a force push or a deleted branch can
   lose work that no new commit brings back.

## Workflow

- Never commit to `main` (a ruleset enforces it). Branch as `feature/…`, `fix/…`, `docs/…` or `chore/…`, then open
  a pull request. PRs are squash-merged; branches are deleted after merge.
- One topic per PR. Fill in the PR template (Thai, then English).
- Known limitations (demo accounts, CSRF off, HTTP only) are listed in SECURITY.md; fixing one is its own PR.
