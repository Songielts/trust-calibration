# Trust Calibration Study Platform

[![CI](https://github.com/Songielts/trust-calibration/actions/workflows/ci.yml/badge.svg)](https://github.com/Songielts/trust-calibration/actions/workflows/ci.yml)

*README prose: about 1,250 words (code, commands and file paths not counted).*

A web system for studying whether showing an AI agent's **capability signal** (its accuracy in a topic), alone or with its **step-by-step reasoning**, helps people trust the agent as much as it deserves. Participants answer 16 everyday questions, give their own answer first, then see the agent's advice and make a final decision. The system records reliance and trust, and a researcher dashboard computes trust-calibration measures. It implements the research question from my Assignment 1 review; the design rationale is in the project report.

More detail on the design, measures and API: [`docs/study-design.md`](docs/study-design.md).

## Project status

| Part | Status |
|---|---|
| Participant flow: consent → background questions → 16 two-stage questions → questionnaire → debrief | Implemented |
| 2 × 2 conditions (capability signal × reasoning), balanced assignment, demo links to preview each condition | Implemented |
| Scripted agent (answers written in advance, 12/16 correct, accuracy differs by topic) | Implemented; the agent is **simulated** |
| Capability figures in scripted mode (e.g. "92%", "RetailQA-Bench") | **Simulated** study material; benchmark names are invented |
| LLM agent (DeepSeek): live and pre-generated modes, reply validation, fallbacks | Implemented; tested with the real API on 8 Nov 2026 |
| Evaluation runs that measure the LLM's accuracy per topic and use it as the capability signal | Implemented; two real runs, all frozen answers reviewed by hand |
| Researcher dashboard with reliance and calibration measures; CSV export | Implemented |
| Synthetic participants for previewing the dashboard | Implemented; **simulated** data, never findings |
| Pilot sessions with real participants | Planned |
| Harder, less familiar questions so the LLM makes errors; repeated use over several weeks | Planned |

## Technology

| Layer | Technology | Role |
|---|---|---|
| Backend | Java 17, Spring Boot 3.3, Spring Data JPA, Spring Security (JWT, BCrypt), Resilience4j | REST API, experiment rules, analytics, researcher sign-in with roles, fault-tolerant model calls |
| Database | MySQL 8 (H2 in-memory profile for quick demos) | Participants, trials, questionnaires, logged model calls |
| Frontend | Vue 3, Vite, Vue Router, Element Plus | Participant pages and researcher dashboard |
| AI model in the system | DeepSeek `deepseek-chat` through its OpenAI-compatible API (configurable) | Generates the agent's answer and reasoning in the LLM modes |
| AI tool for development | Claude (Anthropic), claude.ai | See *AI assistance* |
| Tests and deployment | JUnit 5, Docker Compose, nginx, GitHub Actions, Azure VM | 40 tests, run on every push; automatic deployment to the cloud server |

**Not yet decided**
- Which agent mode the main study will use. The scripted agent is the current choice, because the LLM answered all 16 questions correctly (see below).
- The model name: on 8 Nov DeepSeek's API listed `deepseek-flash` and `deepseek-v4-pro`, and still accepted `deepseek-chat`. It can be changed in `application.yml`.

## Run or inspect

**Quickest (Docker Desktop):**
```bash
docker compose up -d --build
```
Study at http://localhost:8081, dashboard at http://localhost:8081/admin (user `admin`, password `admin123`; set `ADMIN_PASSWORD` in `.env` to change it).

**Local development** (JDK 17+, Maven, Node 18+, MySQL 8):
1. Copy `backend/local-secrets.example.yml` to `backend/local-secrets.yml` (git-ignored) and set your MySQL password there, or set the environment variable `DB_PASSWORD`. The database and the 16 tasks are created on first start.
2. Backend: `cd backend` → `mvn spring-boot:run` (check http://localhost:8080/api/health). Without MySQL, add `-Dspring-boot.run.profiles=h2`.
3. Frontend: `cd frontend` → `npm install` → `npm run dev`, then open http://localhost:5173 (dashboard: `/admin`).

**LLM agent (optional).** Without a key, everything runs with the scripted agent. To use DeepSeek, provide **your own** key; never commit it:
- put it in `backend/local-secrets.yml` under `llm.api-key`, or
- set `LLM_API_KEY` (for Docker, in a git-ignored `.env` file next to `docker-compose.yml`).

Then, on the dashboard's **AI agent** tab: send a test call → run an evaluation → freeze it → choose the agent mode.

**Choosing the model.** The AI agent tab has a model list (from `llm.profiles` in `application.yml`): the model set in `.env` (DeepSeek by default) and two local models. Switching takes effect at once, without a restart, and is saved. It is refused while an evaluation is running and while participants get live answers, so the advice always comes from the model whose accuracy they are shown.

**Harder questions.** The original 16 questions turned out to be too easy for language models (DeepSeek 95%, Qwen 2.5 7B 88%), so with a real LLM the capability signal hardly differed between topics. A second set of 16 (same four topics, codes `H-…`) changes one detail of well-known puzzles so that the famous answer is now wrong (Monty Hall with a host who does not know, the bat-and-ball puzzle where the bat costs £1.00, ice melting in salt water), or needs letter counting or several steps. It is chosen on the AI agent tab (scripted agent only, since the LLM modes rely on a run measured on one set). Participants keep the set they started with, results are reported for the active set, and both CSV exports have a `task_set` column. Which questions models actually miss is measured with an evaluation run, not assumed.

**Local model (optional, data stays on your machine).** Install [Ollama](https://ollama.com), run `ollama pull qwen2.5:7b` (or `qwen2.5:3b`), start the system with Docker Desktop and choose the model on the AI agent tab. Local models are not reachable from the cloud server.
Results of comparing local and API models: [`docs/evaluation/model-comparison.md`](docs/evaluation/model-comparison.md).

**Preview a condition:** `/?demo=CAPABILITY_REASONING` (also `CONTROL`, `CAPABILITY`, `REASONING`; `/?demo=off` to stop). Demo sessions are excluded from the analysis.

**Inspect the data:** the dashboard's **Export CSV** menu gives one row per decision, per participant or per model call.

**Tests:** `cd backend` → `mvn test` (40 tests; no MySQL or API key needed). GitHub Actions also runs them on every push, builds the frontend and builds both Docker images ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)).

**Cloud deployment.** The system runs on an Azure virtual machine (Ubuntu 24.04, 2 vCPU, 4 GiB) with Docker Compose and [`docker-compose.prod.yml`](docker-compose.prod.yml), which publishes only the website on port 80 (MySQL and the backend are reachable only inside the Docker network) and refuses to start without `DB_PASSWORD`, `ADMIN_PASSWORD` and `JWT_SECRET` in the server's own `.env`. After every push to `main` that passes CI, a deploy job connects over SSH and runs [`scripts/deploy.sh`](scripts/deploy.sh) (pull, rebuild, restart), then checks that the site answers. Its SSH key can run only that script. Not yet done: HTTPS (needs a domain name).

**Researcher sign-in.** The dashboard uses Spring Security with signed tokens (JWT, HS256, valid for 2 hours). `POST /api/auth/login` checks the username and the BCrypt-hashed password and returns a token; the browser sends it as `Authorization: Bearer …`. Two roles: **ADMIN** (everything) and **VIEWER** (view and export only; created when `VIEWER_PASSWORD` is set). Participants stay anonymous and need no account. Sign-in is limited to 5 attempts per minute per address (Resilience4j rate limiter), so passwords cannot be guessed by brute force.

**Fault-tolerant model calls.** Every model call goes through Resilience4j ([`ResilientChatClient`](backend/src/main/java/com/trustcal/llm/ResilientChatClient.java)): a failure that may be temporary (server unreachable, HTTP 429 or 5xx) is retried once; when half or more of the last 10 calls failed, a circuit breaker pauses model calls for 30 s, so participants get the frozen or scripted answer at once instead of waiting for timeouts. The AI agent tab shows the circuit state.

## LLM evaluation (summary)

Each run sends all 16 tasks to the model three times with the same prompt, and the system checks every reply against the answer key. Every call is in [`docs/evaluation/llm_calls_2026-11-08.csv`](docs/evaluation/llm_calls_2026-11-08.csv).

| Run | Prompt | Valid | Correct | By topic |
|---|---|---|---|---|
| #1 | v1 | 48/48 | 45/48 | Shopping 9/12, others 12/12 |
| #2 | v2 | 48/48 | 48/48 | all 12/12 |

- **Run #1 review.** In SHOP-1 the reasoning concluded that Pack A was cheaper, but the answer was B, in all three calls; every reply had passed the automatic checks. In SHOP-3 the answer was right, but two of three reasoning chains left out the £60 upfront cost, so I replaced the frozen reply with one that gives the same answer with correct reasoning. I did not edit any of the model's answers.
- **Prompt v2** changes only one thing: the reasoning comes before the answer. Both problems disappeared in run #2 (three calls per task, so a small test).

## Development record

v1–v3 were built before the repository was created on 8 Nov, so the first commit imports v3. Later work is in separate commits.

| Stage | Change | Why | Checked | Commit |
|---|---|---|---|---|
| 29 Oct | **v1**: scripted 2 × 2 platform, two-stage trials, trust questionnaire, dashboard | A controlled agent is needed to know when trust *should* be high or low | Full flow and every measure checked against hand-computed values | before git |
| 29 Oct | Compared v1 with a simpler prototype (TrustLens); **v2** added demo links, Docker and tests | To choose a base and show conditions without corrupting data | Kept v1: TrustLens had no trust measures and its capability figure was unrelated to real accuracy | before git |
| 1 Nov | **v3**: real LLM agent alongside the scripted one; measured capability signal; prompt log | Reliability is a property of the system, so the signal should be measured, not claimed | Tests with a fake model; HTTP client checked against a mock server | [901d9a3](https://github.com/Songielts/trust-calibration/commit/901d9a3) |
| 4–8 Nov | Ran the system on Windows; studied it with the debugger and SQL log; added a seeding log line and practice query methods | To run and understand the system myself | Balanced assignment matched counts in MySQL; question skipping is refused by the server; a forced exception rolled back the update | [901d9a3](https://github.com/Songielts/trust-calibration/commit/901d9a3) |
| 8 Nov | First DeepSeek evaluation (run #1), human review, **prompt v2**, run #2 | Confirm the LLM path and measure accuracy per topic | See *LLM evaluation* | [2416650](https://github.com/Songielts/trust-calibration/commit/2416650), [841e6d2](https://github.com/Songielts/trust-calibration/commit/841e6d2) |
| 11 Nov | `AdviceParser` rejects reasoning steps that say "as an AI" | The prompt forbids it, but nothing checked it | Test written first and seen to fail, then passed | [e567ae9](https://github.com/Songielts/trust-calibration/commit/e567ae9) |
| 11 Nov | Progress dots on the question page | Practise Vue components | Same in all four conditions, so the manipulation is unchanged | [85d4c24](https://github.com/Songielts/trust-calibration/commit/85d4c24) |
| 12 Nov | New dashboard measure: confidence shift (final − initial confidence) | Practise a full backend and frontend change | A first version gave 98.9; recomputing from the CSV gave +7.5 and revealed a wrong field, which I fixed | [9e7c10f](https://github.com/Songielts/trust-calibration/commit/9e7c10f) |
| 14 Nov | Admin login request is validated (`@NotBlank` + `@Valid`) | An empty token should be rejected with a clear message before the token check | Empty or blank token now returns 400 "Please enter the admin token" instead of 401; a correct token still logs in | [3f39612](https://github.com/Songielts/trust-calibration/commit/3f39612) |
| 14 Nov | Restored environment-variable defaults for the database password and API key in `application.yml` | Placeholder text had replaced them, so `DB_PASSWORD`, `LLM_API_KEY` and the Docker settings were ignored | Backend still starts locally; searched the history and no real key was ever committed | latest |
| 6 Dec | Local models through Ollama; model comparison (qwen2.5 3B/7B vs deepseek-chat) | Choose an agent model on evidence and keep data on the machine if needed | Same 16 questions, 4 calls each: 66% / 88% / 95% correct; no model's self-reported confidence separated right from wrong | [041ab4a](https://github.com/Songielts/trust-calibration/commit/041ab4a) |
| 7 Dec | Every model call logs the model name and `system_fingerprint` the API returned (`ChatClient` now returns a `Reply` record; two new columns in the model-call CSV) | The requested model name is not proof of which model answered: provenance gap noted in A2 and A3 | New test with a fake provider (26 tests); first real call: a request for `deepseek-chat` was answered by `deepseek-flash` | [de86dbe](https://github.com/Songielts/trust-calibration/commit/de86dbe) |
| 7 Dec | A connection timeout is now reported as "could not connect", not as "the model did not answer within 45 s" | `HttpConnectTimeoutException` is a subclass of `HttpTimeoutException`, so a server that could not be reached at all (e.g. a wrong host in the base-url) looked like a slow model | New unit test of the failure messages (27 tests) | [56e2e3d](https://github.com/Songielts/trust-calibration/commit/56e2e3d) |
| 8 Dec | Continuous integration with GitHub Actions: backend tests, frontend build, Docker image build | Tests were only run by hand before each commit, and `docker compose up --build` skips them | First run on GitHub (see the Actions tab) | [53e96cd](https://github.com/Songielts/trust-calibration/commit/53e96cd) |
| 8 Dec | Researcher dashboard: `translate="no"` on the page and a `row-key` on every table | With the browser's auto-translate on, the dashboard showed the wrong model and date although the database was right: translation replaces text nodes, so Vue could no longer update them | Frontend builds; checked in the browser with translation on | [ed89c1a](https://github.com/Songielts/trust-calibration/commit/ed89c1a) |
| 8 Dec | Deployed to an Azure VM with a production compose override; continuous deployment from GitHub Actions | Make the system reachable for demonstration, and update it without logging in by hand | Site and dashboard open from the public IP; only port 80 is published; the deploy key runs only `scripts/deploy.sh` | [acc2be6](https://github.com/Songielts/trust-calibration/commit/acc2be6) |
| 9 Dec | Researcher sign-in with Spring Security: accounts with BCrypt-hashed passwords, signed JWT (2 h), roles ADMIN and VIEWER; replaces the shared `X-Admin-Token` | One shared token had no expiry, no accounts and no way to give read-only access | 5 new tests through the real filter chain (no token → 401, viewer change → 403, edited token → 401); 32 tests | [a501dd1](https://github.com/Songielts/trust-calibration/commit/a501dd1) |
| 10 Dec | nginx sends `Cache-Control: no-cache` for `index.html` and a one-year cache for the hashed files in `/assets/` | After the sign-in deployment the browser still showed the old sign-in page from its cache, which the new backend rejected | Page updates without a hard refresh after the next deployment | [fc669a9](https://github.com/Songielts/trust-calibration/commit/fc669a9) |
| 10 Dec | Resilience4j: retry and circuit breaker around every model call; sign-in limited to 5 attempts per minute per address; circuit state on the AI agent tab | A slow or failing model made each participant wait for a timeout before the fallback; the sign-in could be tried without limit | 5 new tests (retry recovers, timeout not retried, open circuit refuses without calling the model, 6th sign-in → 429); 37 tests | [f6bec0b](https://github.com/Songielts/trust-calibration/commit/f6bec0b) |
| 10 Dec | Model chosen on the dashboard from a list (`llm.profiles`: the `.env` model plus local Qwen 2.5 7B/3B); takes effect without a restart, saved across restarts; circuit breaker reset on a switch | Comparing models meant editing `.env` and restarting the backend | New test: switch, saved choice, per-model timeout, refused in live mode; 38 tests | [2bbd365](https://github.com/Songielts/trust-calibration/commit/2bbd365) |
| 10 Dec | Second question set (16 harder questions, same topics and scripted design), chosen on the dashboard; participants and evaluation runs record their set; results and CSVs per set | The original questions were too easy for real models, so a measured capability signal could not differ between topics | Both sets checked against the design (12/16, 4/3/2/3 per topic); new participants get only the chosen set; set changes refused in LLM modes; 40 tests | (this commit) |

Full history: [commits on `main`](https://github.com/Songielts/trust-calibration/commits/main).

## AI assistance

**Tool:** Claude (Anthropic, claude.ai).

**What I asked it to do**
- Implement the study from my A1 review with Spring Boot, Vue and MySQL, with English UI text. It generated most of the backend, frontend and tests.
- Compare its version with another prototype and explain the trade-offs. I chose to keep both a scripted and an LLM agent and to use DeepSeek.
- Relate the design to the Weeks 1–4 concepts, act as a tutor while I worked through the code, and draft this README and the report.

**What I checked or changed myself**
- Ran the system locally, completed a full session and tried every condition; checked the stored rows in MySQL.
- Ran two real evaluations and read every frozen answer. I found the SHOP-1 contradiction, worked out its likely cause and tested it with prompt v2.
- Made my own changes (validation rule and test, login validation, progress component, confidence-shift measure) and recomputed reliance and confidence measures from the CSV to check the dashboard. This is how I caught the bug in my own measure.
- Corrected AI-drafted text where it did not match what I actually did, for example dates and the scope of my checks.

## Additional files

- `docs/study-design.md`: experimental design, measures, LLM agent and API.
- `docs/evaluation/llm_calls_2026-11-08.csv`: every model call on 8 Nov (tests and runs #1–#2).
- `database/schema.sql`: MySQL schema (optional; tables are created automatically).
- `backend/local-secrets.example.yml`: template for your own API key and database password.
- No ZIP is needed; everything is in this repository.
