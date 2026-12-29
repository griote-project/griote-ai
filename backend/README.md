# Griote AI — backend

Le service qui fera répondre Griote AI : un assistant de recherche académique (technologie)
adossé aux travaux publiés sur [Griote Project](https://griote-project.org). Il suit le
*Dossier d'architecture* de Griote AI : monolithe modulaire Spring Boot, architecture hexagonale,
orchestration agentique fondée sur des travaux publiés (voir [docs/references.md](docs/references.md)).

**État : MVP en développement.** Sans configuration, aucun modèle n'est branché (`offline`) et
aucun corpus n'est indexé : le service le dit au lieu d'inventer. Branché, il répond à partir des
travaux indexés et cite ses sources. Le connecteur de Griote Platform suit un contrat que la
plateforme n'expose pas encore ([docs/platform-api.md](docs/platform-api.md)) ; en attendant, un
dossier local de travaux en Markdown ou en PDF sert de source.

| Livré | Pas encore |
| --- | --- |
| API v1, JWT, conversations, réponse en flux SSE reprenable (`Last-Event-ID`) et arrêtable | API v1 côté plateforme (contrat écrit, à valider) |
| Pipeline agentique : garde, intention en cascade, contexte, recherche, prompt, LLM, validation, réécriture | Évaluateur de pertinence entraîné, modèle juge d'implication |
| Spring AI : `ChatModel` et `EmbeddingModel` compatibles OpenAI, lecteur PDF, serveur MCP | OCR des PDF scannés |
| Corpus `kb` sur pgvector : HNSW, plein texte, fusion RRF, notation CRAG en trois classes | Rafraîchissement du jeton de session |
| Ingestion Markdown et PDF (sommaire et pages), originaux sur Garage (S3) | Langfuse auto-hébergé (les traces OTLP y vont sans adaptateur) |
| Valkey : quota, cache d'accès et de vecteurs, file d'ingestion, reprise SSE | |
| Citations : existence, citations entre guillemets vérifiées, soutien mesuré ; avis 👍/👎 | |
| Webhooks signés de la plateforme, traces OpenTelemetry, coût et retard d'ingestion | |
| Image Docker, déploiement vLLM, test de charge k6 | |

## Démarrer

Prérequis : Java 21, Docker.

```bash
docker compose -f docker-compose.dev.yml up -d --wait      # PostgreSQL 17 (5435), Valkey (6380), Garage (3900)
scripts/garage-init.sh                                     # une fois : clé et bucket de dev
export GRIOTE_JWT_SECRET=$(openssl rand -base64 48)        # au moins 32 octets
./mvnw spring-boot:run                                     # http://localhost:8081
```

Tous les services de dev sont des images libres auto-hébergées, sans compte chez un fournisseur :

| Service | Image | Rôle | Activer |
| --- | --- | --- | --- |
| PostgreSQL 17 + pgvector | `pgvector/pgvector:pg17` | Conversations (`ops`), corpus (`kb`) | toujours |
| Valkey 9 | `valkey/valkey` (BSD) | Quota, caches, file d'ingestion, reprise SSE | `GRIOTE_VALKEY_ENABLED=true` |
| Garage 2 | `dxflrs/garage` (AGPL) | Originaux des travaux, API S3 | `GRIOTE_STORAGE_PROVIDER=s3` + clés de `garage-init.sh` |
| Ollama | `ollama/ollama`, profil `ai` | Modèle et embeddings en local | `--profile ai` |
| Grafana LGTM | `grafana/otel-lgtm`, profil `observability` | Traces, métriques, journaux (Grafana sur :3001) | `--profile observability`, `GRIOTE_TRACING_ENABLED=true` |

Appeler l'API avec un jeton de développement :

```bash
TOKEN=$(scripts/dev-token.sh alice)
CONV=$(curl -s -X POST -H "Authorization: Bearer $TOKEN" localhost:8081/api/v1/conversations | jq -r .id)
curl -N -X POST -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"content":"Quels travaux existent sur la détection de fraude par apprentissage automatique ?"}' \
  localhost:8081/api/v1/conversations/$CONV/messages
```

### Brancher un modèle

Règle du projet : **gratuit et performant d'abord** (décision D-23). On commence par un modèle à
poids ouverts sous licence permissive (Apache 2.0, MIT), exécuté sur notre machine : rien à
payer, et aucune question ni aucun travail ne part chez un tiers. Exemple avec
[Ollama](https://ollama.com), qui expose `/v1/chat/completions` :

```bash
ollama pull qwen3:8b                                   # Apache 2.0, multilingue, ~5 Go
export GRIOTE_LLM_PROVIDER=openai-compatible
export GRIOTE_LLM_BASE_URL=http://localhost:11434/v1
export GRIOTE_LLM_MODEL=qwen3:8b
```

Les embeddings suivent la même règle (`ollama pull qwen3-embedding:0.6b`, puis
`GRIOTE_EMBEDDING_PROVIDER=openai-compatible`, `GRIOTE_EMBEDDING_BASE_URL=http://localhost:11434/v1`,
`GRIOTE_EMBEDDING_MODEL=qwen3-embedding:0.6b`). Pour un corpus de test sans plateforme :
`GRIOTE_SOURCE=local`, `GRIOTE_SOURCE_LOCAL_PATH=corpus-demo`, `GRIOTE_KNOWLEDGE_SYNC_ON_STARTUP=true`.

Le même adaptateur parle à vLLM en production, et à une offre hébergée gratuite (OpenRouter,
Groq) pour un essai rapide. Ces offres-là ne reçoivent que des données de test : certaines
réutilisent ce qu'on leur envoie, et leurs limites changent souvent.

Toutes les variables sont dans [.env.example](.env.example).

## Tests

| Commande | Ce qui tourne |
| --- | --- |
| `./mvnw test` | Tests unitaires, tranches web, règles d'architecture, jeu adversarial (sans Docker) |
| `./mvnw verify` | En plus : `*IT` de bout en bout sur un vrai PostgreSQL (Testcontainers, Docker requis) |

La CI ([.github/workflows/backend.yml](../.github/workflows/backend.yml)) lance `verify` à chaque
changement de `backend/`.

Le jeu adversarial, [security/adversarial-inputs.csv](src/test/resources/security/adversarial-inputs.csv),
contient deux sortes de lignes : les attaques que la garde d'entrée doit arrêter, et les questions
légitimes qu'elle doit laisser passer, souvent celles qui nomment l'attaque qu'elles étudient. Toute
modification de la garde ajoute des lignes des deux côtés.

## API v1

Toutes les routes `/api/**` exigent `Authorization: Bearer <jwt>`. Les erreurs suivent
RFC 9457 (`application/problem+json`) avec un `detail` en français.

| Méthode | Route | Réponse |
| --- | --- | --- |
| `GET` | `/api/v1/conversations?limit=50` | Conversations de l'utilisateur, la plus récente d'abord |
| `POST` | `/api/v1/conversations` | `201`, corps optionnel `{"title": "..."}` |
| `GET` | `/api/v1/conversations/{id}` | La conversation et ses messages |
| `DELETE` | `/api/v1/conversations/{id}` | `204` ; supprime messages et traces |
| `POST` | `/api/v1/conversations/{id}/messages` | Flux `text/event-stream`, corps `{"content": "..."}` ; en-tête `X-Griote-Stream` |
| `GET` | `/api/v1/streams/{stream}` | Reprend un flux coupé après `Last-Event-ID` (Valkey requis) |
| `DELETE` | `/api/v1/streams/{stream}` | `202` : arrête la génération, sur n'importe quelle réplique |
| `PUT` | `/api/v1/conversations/{id}/messages/{message}/feedback` | `204`, corps `{"rating": "UP" \| "DOWN"}` |
| `POST` | `/api/v1/webhooks/platform` | `202` ; signé HMAC, sans jeton ([docs/platform-api.md](docs/platform-api.md)) |
| `POST` | `/mcp` | Serveur MCP (Streamable HTTP), outil `search_griote_corpus`, même jeton |

Une conversation d'un autre utilisateur répond `404`, pas `403` : son existence ne fuit pas.
L'en-tête optionnel `X-Correlation-Id` est repris dans la trace et les journaux.

Au-delà du quota (100 questions par 24 heures glissantes par défaut), `POST …/messages` répond
`429` avec l'en-tête `Retry-After`, avant d'ouvrir le flux.

### Événements du flux

| Événement | Données | Sens |
| --- | --- | --- |
| `notice` | `{code, message}` | Information à afficher : `SOURCES_UNAVAILABLE`, `NO_MATCHING_SOURCES`, `HISTORY_TRUNCATED`, `ANSWER_TRUNCATED` |
| `sources` | `{sources: [{number, sourceId, title, locator, url}]}` | Les sources que la réponse peut citer en `[n]` |
| `delta` | `{text}` | Un morceau de réponse, à concaténer |
| `retract` | `{reason}` | Effacer le texte reçu : une réécriture suit (réponse non conforme) |
| `done` | `{messageId, outcome, sources}` | Fin normale (`ANSWERED`, ou `STOPPED` : arrêt demandé ou, sans Valkey, client parti) |
| `refused` | `{messageId, message}` | Refus motivé, à afficher tel quel |
| `error` | `{code, message}` | `LLM_UNAVAILABLE` ou `INTERNAL` ; la question reste enregistrée |

Chaque flux se termine par exactement un événement parmi `done`, `refused` et `error`. Chaque
événement porte un `id` : avec Valkey, un client coupé reprend avec `Last-Event-ID` sans perdre
ni répéter un morceau (décision D-31).

## Architecture

Monolithe modulaire. Chaque module est un paquet de `com.grioteproject.ai` ; seuls ses types de
premier niveau sont publics pour les autres modules. À l'intérieur : `domain` (Java pur),
`application` (cas d'usage), `port` (interfaces dont le module a besoin), `adapter`
(implémentations : SQL, HTTP, Spring Security), `config` (câblage Spring).

```
api ─────────► research ─────────► orchestration ─────────► intelligence (6 ports)
 │                │                                          intent · context · retrieval
 │                └──► conversation                          prompt · llm · validation
 └──► identity                                                       │
                                            knowledge ◄──────────────┘ (retrieval)
                                               │  corpus kb, ingestion, recherche hybride
                                               └──► integration : Griote Platform, dossier local
                                            infrastructure : horloge, exécuteur, métriques
```

| Module | Rôle |
| --- | --- |
| `api` | HTTP uniquement : contrôleurs, DTO, SSE, erreurs. Aucune règle métier |
| `identity` | Validation des JWT, utilisateur courant, référence locale `ops.user_ref` |
| `conversation` | Agrégat `Conversation` (titre, messages, propriétaire) et sa persistance |
| `research` | Cas d'usage « poser une question » : enregistre, orchestre, trace |
| `orchestration` | Le pipeline agentique. N'importe ni framework, ni SDK, ni client HTTP |
| `intelligence` | Les six capacités derrière des ports, chacune remplaçable seule |
| `knowledge` | Le corpus : ingestion (file, extraction, découpage, embeddings, archive S3), recherche hybride |
| `integration` | `ScientificSourceConnector` : Griote Platform (API v1, accès en cache) ou un dossier local |
| `infrastructure` | Ce qui est transverse : horloge, threads virtuels, métriques |

### Le pipeline

```
question ─► garde d'entrée ─► intention ─► fenêtre de contexte ─► sources ? ─► récupération
        ─► prompt (profil versionné) ─► LLM en flux ─► validation ─┬─ conforme : réponse
                                                                   ├─ non conforme : retract, réécriture guidée (1 fois)
                                                                   └─ encore non conforme : refus motivé
```

Chaque étape est mesurée (`griote.ai.pipeline.step`) et la trace complète (intention, modèle,
profil de prompt, sources, tentatives, violations, jetons, latence) est écrite dans
`ops.ai_trace`, sans le texte de la question.

## Exploitation

| Réglage | Variable | Défaut |
| --- | --- | --- |
| Questions par utilisateur et par fenêtre (0 : sans limite) | `GRIOTE_QUOTA_MAX_QUESTIONS` | `100` |
| Fenêtre glissante du quota | `GRIOTE_QUOTA_WINDOW` | `24h` |
| Jours de conservation d'une conversation inactive (0 : tout garder) | `GRIOTE_CONVERSATION_RETENTION_DAYS` | `0` |
| Heure de la purge quotidienne (cron, UTC) | `GRIOTE_CONVERSATION_PURGE_CRON` | `0 30 3 * * *` |

Les indicateurs IA du dossier (section 12) sont sur `/actuator/prometheus` :

| Indicateur | Série |
| --- | --- |
| Temps au premier token, p95 par modèle | `griote_ai_answer_first_token_seconds` (histogramme, étiquette `model`) |
| Taux de réponses sans sources | `griote_ai_answers_total` par `retrieval` : `UNAVAILABLE` et `NO_MATCH` sur tout sauf `SKIPPED` |
| Taux de rejet à la validation | `griote_ai_validation_violations_total` par `code`, sur `griote_ai_answers_total` |
| Coût | `griote_ai_tokens_total` par `direction` et `model` ; `griote_ai_cost_usd_total` au prix de `GRIOTE_PRICE_*` (0 en auto-hébergé) |
| Part de citations soutenues | `griote_ai_citations_total` par `supported`, et `ops.ai_trace.supported_citations` |
| Retard de la file d'ingestion | `griote_ai_ingestion_queue_pending`, `griote_ai_ingestion_oldest_unfinished_seconds` |
| Avis des utilisateurs | `griote_ai_feedback_total` par `rating`, et `ops.answer_feedback` |
| Durée de chaque étape | `griote_ai_pipeline_step_seconds` par `step` |

Avec `GRIOTE_TRACING_ENABLED=true`, chaque requête est une trace OpenTelemetry (OTLP vers
`GRIOTE_OTLP_TRACES_ENDPOINT`) : étapes du pipeline, SQL, Valkey et les spans `gen_ai` de Spring
AI avec les jetons. Langfuse les reçoit sur son point OTLP. La vue `ops.conversation_usage` donne
le coût par conversation.

### Déployer

[`Dockerfile`](Dockerfile) construit une image en couches, utilisateur non root, ZGC.
[`../deploy/docker-compose.prod.yml`](../deploy/docker-compose.prod.yml) assemble le web, ce
service, PostgreSQL, Valkey, Garage et vLLM (Qwen3-8B et Qwen3-Embedding-0.6B sur GPU) ; ses
secrets sont dans [`../deploy/.env.example`](../deploy/.env.example). Le test de charge :
`k6 run -e TOKEN=... ops/k6/answers.js`.

## Règles

Les règles qui tiennent cette structure sont des tests :
[ArchitectureTest](src/test/java/com/grioteproject/ai/ArchitectureTest.java) et
[ModularityTest](src/test/java/com/grioteproject/ai/ModularityTest.java). Un changement qui les
casse est refusé, il ne se contourne pas.

Pour aller plus loin : [docs/decisions.md](docs/decisions.md) (décisions et leurs raisons),
[docs/references.md](docs/references.md) (les articles et l'endroit du code qui les applique).

## Relier Griote Platform

Le contrat, les formes JSON et la signature des webhooks sont dans
[docs/platform-api.md](docs/platform-api.md). Côté plateforme : un jeton de service, le secret
JWT partagé, les quatre routes `/v1` et les trois webhooks. Côté Griote AI, il suffit alors de
`GRIOTE_SOURCE=platform`, `GRIOTE_PLATFORM_API_URL`, `GRIOTE_PLATFORM_TOKEN` et
`GRIOTE_WEBHOOK_SECRET`.
