# Griote AI — backend

Le service qui fera répondre Griote AI : un assistant de recherche académique (technologie)
adossé aux travaux publiés sur [Griote Project](https://griote-project.org). Il suit le
*Dossier d'architecture* de Griote AI : monolithe modulaire Spring Boot, architecture hexagonale,
orchestration agentique fondée sur des travaux publiés (voir [docs/references.md](docs/references.md)).

**État : socle du MVP.** Aucun modèle de langage n'est branché par défaut (`offline`) et le
corpus Griote n'est pas encore consultable : le service le dit à l'utilisateur au lieu de
l'inventer. Il n'est pas encore relié à Griote Platform.

| Livré | Pas encore |
| --- | --- |
| API v1, authentification JWT, conversations, réponse en flux SSE | Ingestion et recherche dans le corpus (`knowledge`, évolution 1) |
| Pipeline d'orchestration complet (garde, intention, contexte, prompt, LLM, validation, réécriture) | Connecteur réel vers l'API de Griote Platform (le contrat est posé) |
| Passerelle LLM compatible OpenAI (n'importe quel `/chat/completions`) | Classifieur d'intention et validateur appuyés sur un modèle |
| Trace de chaque réponse (`ops.ai_trace`), indicateurs IA sur Prometheus | Langfuse, Valkey, stockage S3 |
| Quota de questions par utilisateur, conservation configurable des conversations | Déploiement |
| Règles d'architecture et jeu adversarial vérifiés à chaque build, en CI | |

## Démarrer

Prérequis : Java 21, Docker.

```bash
docker compose -f docker-compose.dev.yml up -d --wait      # PostgreSQL 17 sur le port 5435
export GRIOTE_JWT_SECRET=$(openssl rand -base64 48)        # au moins 32 octets
./mvnw spring-boot:run                                     # http://localhost:8081
```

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
| `POST` | `/api/v1/conversations/{id}/messages` | Flux `text/event-stream`, corps `{"content": "..."}` |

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
| `done` | `{messageId, outcome, sources}` | Fin normale (`ANSWERED`, ou `STOPPED` si le client s'est déconnecté) |
| `refused` | `{messageId, message}` | Refus motivé, à afficher tel quel |
| `error` | `{code, message}` | `LLM_UNAVAILABLE` ou `INTERNAL` ; la question reste enregistrée |

Chaque flux se termine par exactement un événement parmi `done`, `refused` et `error`.

## Architecture

Monolithe modulaire. Chaque module est un paquet de `com.grioteproject.ai` ; seuls ses types de
premier niveau sont publics pour les autres modules. À l'intérieur : `domain` (Java pur),
`application` (cas d'usage), `port` (interfaces dont le module a besoin), `adapter`
(implémentations : SQL, HTTP, Spring Security), `config` (câblage Spring).

```
api ─────────► research ─────────► orchestration ─────────► intelligence (6 ports)
 │                │                                          intent · context · retrieval
 │                └──► conversation                          prompt · llm · validation
 └──► identity                              integration : contrat Griote Platform (sans adaptateur)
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
| `integration` | `ScientificSourceConnector` : le contrat attendu de l'API v1 de la plateforme |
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
| Coût | `griote_ai_tokens_total` par `direction` (`in`, `out`) et `model` |
| Durée de chaque étape | `griote_ai_pipeline_step_seconds` par `step` |

« Part de citations vérifiées » et « retard de la file d'ingestion » arriveront avec le corpus.

## Règles

Les règles qui tiennent cette structure sont des tests :
[ArchitectureTest](src/test/java/com/grioteproject/ai/ArchitectureTest.java) et
[ModularityTest](src/test/java/com/grioteproject/ai/ModularityTest.java). Un changement qui les
casse est refusé, il ne se contourne pas.

Pour aller plus loin : [docs/decisions.md](docs/decisions.md) (décisions et leurs raisons),
[docs/references.md](docs/references.md) (les articles et l'endroit du code qui les applique).

## Relier Griote Platform

Ce qu'il reste à faire côté plateforme, d'après le dossier d'architecture :

1. **Jetons.** Soit la plateforme partage son secret HS256 (`GRIOTE_JWT_SECRET`), soit les deux
   services passent par un fournisseur OIDC (`GRIOTE_JWK_SET_URI`). Le `sub` du jeton devient
   `ops.user_ref.external_subject`.
2. **API v1 des travaux.** `GET /v1/works?updatedSince=&cursor=`, `GET /v1/works/{id}`,
   `GET /v1/works/{id}/files/{fileId}`, `POST /v1/access/check`, webhooks `work.updated`,
   `work.deleted`, `work.access_changed`. Griote AI n'accède jamais à la base de la plateforme.
3. Côté Griote AI : un adaptateur de `ScientificSourceConnector`, puis le module `knowledge`
   (schéma `kb`, pgvector) qui remplacera `NoCorpusRetriever`. Rien d'autre ne change.
