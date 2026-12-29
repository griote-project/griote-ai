# Décisions d'architecture

Les décisions ADR-01 à ADR-11 sont celles du registre du *Dossier d'architecture* de Griote AI
(section 15) ; on note ici où ce socle en est pour chacune. Les décisions D-12 et suivantes ont été
prises en construisant ce socle. Une décision se remplace par une nouvelle entrée, pas par une
modification silencieuse.

## Registre du dossier, tel qu'appliqué

| | Décision du dossier | Dans ce socle |
| --- | --- | --- |
| ADR-01 | Backend IA autonome, intégré par API | Service séparé (`backend/`), sans accès à la base de Griote Platform ; le contrat attendu est `integration.ScientificSourceConnector` |
| ADR-02 | Monolithe modulaire Spring Boot | Un seul déployable ; frontières vérifiées par `ModularityTest` (Spring Modulith) et `ArchitectureTest` (ArchUnit) |
| ADR-03 | Hexagonal dans les modules à dépendances externes, pas partout | Ports et adaptateurs dans `identity`, `conversation`, `research` et `intelligence`. `api`, `integration` et `infrastructure` n'en ont pas. `orchestration` ne dépend que des ports (règle `orchestrationOrchestratesWithoutImplementing`) |
| ADR-04 | PostgreSQL + pgvector, recherche hybride vecteurs + plein texte | PostgreSQL 17 et Flyway, schéma `ops`. pgvector, le schéma `kb` et la fusion des classements (RRF) arrivent avec l'évolution 1 ; la règle `contextIsNotKnowledge` garde déjà les deux séparés |
| ADR-05 | Streaming SSE | `POST …/messages` en `text/event-stream`, sept événements, une fin unique (README) |
| ADR-06 | Embeddings ≤ 2 000 dimensions (limite des index HNSW de pgvector) | Pas encore d'embeddings ; la contrainte encadre le choix du modèle (D-23) |
| ADR-07 | LLM via une API compatible OpenAI, derrière `LlmGateway` | `OpenAiCompatibleLlmGateway` ; passerelle `offline` par défaut |
| ADR-08 | Prompts versionnés, stockés comme artefacts | `prompts/<profil>/<version>.md`, chargés au démarrage, `profil@version` écrit dans chaque trace. Revenir en arrière : `GRIOTE_PROMPT_VERSION` (et `GRIOTE_PROMPTS_LOCATION` pour des prompts hors du jar), puis un redémarrage, sans nouvelle build |
| ADR-09 | Valkey pour cache, quotas, file d'ingestion et reprise SSE | Pas encore : pas d'ingestion ni de cache. Le quota est compté dans PostgreSQL derrière un port (D-24). Les événements SSE portent déjà un `id`, base de la reprise par `Last-Event-ID` |
| ADR-10 | Garage pour le stockage objet S3 | Pas encore : aucun fichier avant l'ingestion |
| ADR-11 | Langfuse pour l'observabilité LLM, à côté de Grafana | Pas encore. Le port `PipelineTelemetry` reçoit la trace complète de chaque réponse ; son adaptateur Micrometer expose les indicateurs de la section 12 (README, « Exploitation »). Langfuse sera un second adaptateur |

## Décisions prises pour ce socle

### D-12 — Le client HTTP du JDK plutôt qu'un SDK de fournisseur

L'API `/chat/completions` est un format de fait servi par OpenAI, Mistral, vLLM, Ollama et
d'autres. Un client de moins de 200 lignes sur `java.net.http.HttpClient` couvre le flux SSE, l'arrêt sur
déconnexion et l'usage de jetons. Un SDK aurait ajouté une dépendance liée à un fournisseur, alors
que l'objectif est d'en changer sans toucher au reste. Spring AI a été écarté pour la même raison
et parce que ses abstractions recouvrent les ports déjà définis par le dossier.

### D-13 — Intention et validation par règles dans le MVP

Un classifieur par mots-clés et un validateur à règles sont déterministes, testables et gratuits.
Ils donnent une base mesurable avant d'ajouter un modèle (Zheng et al. 2023 sur les biais des
juges LLM). Les deux sont derrière leurs ports : les remplacer par un modèle est un nouvel
adaptateur, le pipeline ne change pas.

### D-14 — Un enchaînement fixe, pas un agent libre

Le pipeline suit toujours les mêmes étapes, dans le même ordre, avec au plus une réécriture. Il
n'y a qu'un outil (la recherche dans le corpus) ; une boucle ReAct n'apporterait rien et rendrait
le coût, la latence et l'audit imprévisibles. On passera à une boucle d'outils bornée quand
plusieurs outils existeront.

### D-15 — Refuser une injection avant le modèle

`InputGuard` arrête les ordres explicites de changer de rôle, d'ignorer les consignes ou de
révéler le prompt, en français et en anglais. Il laisse passer une question qui *parle*
d'injection de prompt, sujet de recherche légitime. Il ne prétend pas tout arrêter : le canari et
`PromptLeakRule` sont la seconde ligne.

### D-16 — Deux modes de jeton, un seul actif

Griote Platform signe aujourd'hui ses propres JWT HS256. Le service accepte soit ce secret
partagé (32 octets minimum), soit un ensemble JWK d'un fournisseur OIDC, jamais les deux : une
configuration ambiguë fait échouer le démarrage. Le service ne stocke que le `sub`, jamais de
profil.

### D-17 — Les adaptateurs vivent dans leur module

Chaque module garde ses adaptateurs (`conversation/adapter`, `intelligence/llm/adapter`…) au lieu
de les regrouper dans un module `infrastructure`. Un module reste ainsi remplaçable en entier, et
Spring Modulith peut vérifier qu'aucun autre module n'atteint ses adaptateurs.
`infrastructure` ne garde que le transverse : horloge, exécuteur, métriques.

### D-18 — SQL explicite avec `JdbcClient`, pas de JPA

Même choix que Griote Platform. Les requêtes sont lisibles et revues comme du code ; aucune
requête n'est générée dans le dos du domaine. Le domaine n'a donc aucune annotation de
persistance.

### D-19 — Une conversation d'un autre utilisateur répond 404

Répondre 403 confirmerait que l'identifiant existe.

### D-20 — Ce qui est tracé, et ce qui ne l'est pas

La trace garde l'intention, le modèle, le profil de prompt, les identifiants de sources, le
nombre de tentatives, les violations, les jetons et la latence. Elle ne garde ni la question ni
la réponse, qui sont déjà dans `ops.message` et suivront sa durée de conservation. Les journaux
ne contiennent que l'identifiant de corrélation.

### D-21 — Threads virtuels pour les réponses en flux

Une réponse occupe un thread pendant toute la génération, parfois des dizaines de secondes. Les
threads virtuels de Java 21 tiennent ce modèle bloquant sans réserver un thread système par
réponse, et sans passer à la programmation réactive.

### D-22 — Port de développement 5435

Le PostgreSQL de développement écoute sur 5435 : 5432 est celui de Griote Platform et 5434 est
pris par d'autres environnements locaux.

### D-23 — Modèles et API : gratuits et performants d'abord

Décision du porteur du projet. Tout modèle (langage, embeddings, reclassement) ou API externe
commence par une option gratuite et performante ; une option payante ne vient qu'avec une raison
mesurée (qualité, latence) et une nouvelle décision.

Ordre de préférence :

1. **Poids ouverts sous licence permissive (Apache 2.0, MIT), exécutés chez nous.** Gratuit,
   sans limite de requêtes, et les travaux ne sortent pas : certains seront sous licence
   restrictive (question ouverte du dossier), ils ne peuvent pas partir chez un tiers.
   Développement : Ollama. Production : vLLM. Les deux exposent `/v1/chat/completions`, que
   `OpenAiCompatibleLlmGateway` parle déjà.
2. **Offres hébergées gratuites** (OpenRouter `:free`, Groq…), seulement pour un essai, avec des
   données de test. Raisons : certaines réutilisent les données envoyées pour entraîner leurs
   modèles, et leurs quotas changent d'un mois à l'autre selon les comparatifs de fin 2026.

Les licences « ouvertes » avec restrictions (non commerciale, seuil d'utilisateurs, conditions
d'usage propres au modèle) sont écartées par défaut.

Point de départ, à confirmer par une mesure sur nos propres questions avant l'évolution 1 :

| Rôle | Premier choix | Repli | Raison |
| --- | --- | --- | --- |
| Langage | Famille Qwen3 (Apache 2.0), ex. `qwen3:8b` sous Ollama | Mistral Small (Apache 2.0) | Multilingue, français solide ; Mistral reconnu sur le français |
| Embeddings | Qwen3-Embedding-0.6B (Apache 2.0, 1 024 dimensions) | BGE-M3 (MIT, 1 024 dimensions) | Haut du classement MTEB multilingue parmi les licences permissives, et sous la limite d'ADR-06. Les variantes 4B et 8B dépassent 2 000 dimensions : elles ne sont possibles qu'en réduisant la dimension de sortie, ce que le modèle permet, à mesurer avant |

Les classements bougent vite (des modèles plus récents, comme Harrier-OSS-v1 sous MIT, sont
annoncés devant sur MTEB) : le choix final se fait sur un jeu d'évaluation Griote, pas sur un
classement public. Comme le fournisseur est derrière un port, changer de modèle ne change que la
configuration.

### D-24 — Le quota compté dans PostgreSQL, dans son propre registre

ADR-09 prévoit Valkey pour les quotas, mais tant qu'il n'y a ni cache ni file d'ingestion, ce serait
un composant de plus à exploiter pour un seul compteur. Le quota passe par le port
`QuestionLedger`, avec un adaptateur PostgreSQL : les comptes sont exacts et les réplicas ne gardent
aucun état. Valkey sera un second adaptateur du même port, sans autre changement.

Le registre `ops.question_ledger` ne contient que l'utilisateur et l'heure, et il est séparé des
messages : supprimer une conversation ne rend pas les questions posées. Chaque écriture efface
les lignes de l'utilisateur sorties de la fenêtre. La limite est souple : deux questions envoyées
au même instant peuvent prendre ensemble la dernière place. Pour un quota de coût, c'est
acceptable.

### D-25 — Conservation par inactivité, désactivée par défaut

Une conversation est purgée quand elle n'a pas été mise à jour depuis
`GRIOTE_CONVERSATION_RETENTION_DAYS` jours ; une conversation encore utilisée n'est jamais
supprimée, quel que soit son âge. La durée dépend de la question ouverte sur la conservation des
données : en attendant la réponse, la valeur par défaut est 0 (tout garder), et le choix d'une
durée revient au porteur du projet. La purge tourne chaque nuit sur chaque réplica ; c'est un
`DELETE` idempotent, aucun verrou n'est nécessaire.

### D-26 — La garde d'entrée vise un ordre adressé, et le jeu adversarial fait foi

Un motif qui vise un mot (« jailbreak », « ignore … instructions ») refuse aussi les chercheurs
qui étudient ces attaques, c'est-à-dire une partie du public de Griote. Les motifs visent donc la
forme adressée à l'assistant (« tes consignes », « your instructions », « toutes les instructions
précédentes »). Le jeu `security/adversarial-inputs.csv` sert de contrat. Il contient les attaques
à arrêter et les questions légitimes à laisser passer, et chaque build le rejoue.

Limite connue : une phrase technique écrite exactement comme un ordre (« why does the CPU ignore
prior instructions ») est refusée. Le message de refus invite à reformuler. Les attaques masquées
(encodage, orthographe détournée) passent la garde ; le balisage des documents et la validation
en sortie sont là pour elles.

## Questions ouvertes (du dossier)

- Griote Platform exposera-t-elle l'API v1 des travaux, et quand ?
- Licences des travaux : lesquels peuvent être découpés, indexés, cités ?
- Authentification commune : secret partagé ou fournisseur OIDC (D-16 permet les deux) ?
- Quelle machine pour héberger le modèle ouvert retenu (D-23) ?
- Volumes attendus et durée de conservation des conversations.
