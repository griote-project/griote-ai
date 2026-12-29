# Griote AI — backend

The service that will answer Griote AI's questions: an academic research assistant (technology
only) grounded in works published on Griote Project (parent platform: `../../griote-Platform`).
It implements the *Griote AI architecture dossier*: a Spring Boot modular monolith, hexagonal,
with an agentic pipeline whose every mechanism cites a published paper.

Today: MVP. No model by default (`offline` gateway streams an honest notice); the corpus (`kb`,
pgvector) is filled from a local folder (`corpus-demo/`) until Griote Platform exposes the API of
`docs/platform-api.md`. Valkey, Garage (S3) and tracing are optional, each behind a property.

Java 21, Spring Boot 4.2 (Jackson 3: `tools.jackson.*`), Spring Modulith 2.2, Spring AI 2.1
(`ChatModel`, `EmbeddingModel`, PDF reader, MCP server; only in adapters, D-27), PostgreSQL 17 +
pgvector, Flyway, `JdbcClient` (no JPA), Valkey via Lettuce, AWS SDK v2 for S3, ArchUnit,
Testcontainers 2. Maven Wrapper only.

## Commands

| Command | What |
| --- | --- |
| `docker compose -f docker-compose.dev.yml up -d --wait` | Dev PostgreSQL :5435, Valkey :6380, Garage :3900 (`--profile ai` Ollama, `--profile observability` LGTM) |
| `scripts/garage-init.sh` | Once: Garage layout, dev key and bucket |
| `GRIOTE_JWT_SECRET=... ./mvnw spring-boot:run` | API on :8081 |
| `scripts/dev-token.sh <subject>` | HS256 dev token signed with `GRIOTE_JWT_SECRET` |
| `./mvnw test` | Unit, web slice and architecture tests (no Docker) |
| `./mvnw verify` | Plus `*IT` against real PostgreSQL; must pass before a change is done |

## Architecture

Modules are the top-level packages of `com.grioteproject.ai`: `api`, `identity`,
`conversation`, `research`, `orchestration`, `intelligence`, `knowledge`, `integration`,
`infrastructure`.
Only a module's top-level types are its public API; `intelligence` exposes one named interface
per capability (`intent`, `context`, `retrieval`, `prompt`, `llm`, `validation`).

Inside a module: `domain` (plain Java), `application` (use cases), `port` (what the module
needs), `adapter` (SQL, HTTP, Spring Security), `config` (Spring wiring, and the only place
`@ConfigurationProperties` are enabled for that module).

Read `README.md` for the API and stream events, `docs/decisions.md` before changing a boundary,
`docs/references.md` before changing the pipeline.

## Rules

- `ArchitectureTest` and `ModularityTest` are the architecture. Never weaken, skip or exclude a
  rule to make a change pass; change the design instead, or write a decision in `decisions.md`
- `orchestration` imports no framework, SDK, HTTP client or SQL. It only knows the six ports
- A new provider (model, retriever, validator) is a new adapter behind an existing port, selected
  in that module's `config`. Callers never change
- A new pipeline mechanism cites its paper in `docs/references.md` with an honest state
  (applied, partial, planned) and the class that applies it. Never cite what is not implemented
  as if it were
- Models and APIs: free and capable first (`docs/decisions.md`, D-23). Default to an open-weight
  model under Apache 2.0 or MIT, self-hosted (Ollama in dev, vLLM in prod). A paid API, or a
  free hosted tier that may reuse inputs, is never a default and never receives corpus content
- A change to `InputGuard` adds lines to `security/adversarial-inputs.csv` on both sides: the
  attack it now stops and the legitimate question that looks like it (decision D-26)
- Never pretend a model or corpus is connected. User-facing text is French and says what is not
  available
- Schema changes are new Flyway files `V{n}__{what}.sql`; never edit a shipped migration
- `ops` is conversational context, `kb` is the corpus: no table or class crosses the two
- Shared state across replicas (quota, caches, queues, stream replay) goes to Valkey behind a
  port with a single-node fallback; a Valkey failure may cost a cache, never an answer
- Only open-source, self-hostable services (Valkey, Garage, Ollama, vLLM, Grafana LGTM); no paid
  cloud provider as a dependency
- `docs/platform-api.md` is the contract with Griote Platform: change it with the connector
- Logs carry the correlation id, never a question, an answer, a token or a key
- Secrets come from the environment (`.env.example` lists them); never commit `.env` or a key
- Code, identifiers and comments in English; comments say why. Each new behaviour comes with a
  test: unit for `domain`/`application`, `@WebMvcTest` for `api`, `*IT` for SQL and the full flow

## Git

- Monorepo: the git root is `griote-ai/`; this service is `backend/`, the frontend `web/`
- Branch from `main`, never commit on it. Small commits, `type(scope): description`, e.g.
  `feat(backend/orchestration): ...`
- Never mention Claude, AI or a generation tool in a commit message, trailer, PR title or body
- Never `git push --force` on `main`
