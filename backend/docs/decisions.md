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
| ADR-04 | PostgreSQL + pgvector, recherche hybride vecteurs + plein texte | Schémas `ops` et `kb` (Flyway). Index HNSW cosinus avec parcours itératif (pgvector 0.8) et `ef_search` relevé, plein texte français en GIN, fusion RRF (k = 60) dans `HybridSearch` ; `contextIsNotKnowledge` garde les deux schémas séparés |
| ADR-05 | Streaming SSE | `POST …/messages` en `text/event-stream`, une fin unique ; en-tête `X-Griote-Stream` pour reprendre (`GET /api/v1/streams/{id}` avec `Last-Event-ID`) ou arrêter (`DELETE`) sur n'importe quelle réplique (D-31) |
| ADR-06 | Embeddings ≤ 2 000 dimensions (limite des index HNSW de pgvector) | `vector(1024)` : Qwen3-Embedding-0.6B ou BGE-M3 (D-23) ; `SpringAiEmbeddingModel` refuse un vecteur d'une autre taille |
| ADR-07 | LLM via une API compatible OpenAI, derrière `LlmGateway` | `SpringAiLlmGateway` sur le `ChatModel` de Spring AI (D-27) ; passerelle `offline` par défaut |
| ADR-08 | Prompts versionnés, stockés comme artefacts | `prompts/<profil>/<version>.md`, chargés au démarrage, `profil@version` écrit dans chaque trace. Revenir en arrière : `GRIOTE_PROMPT_VERSION` (et `GRIOTE_PROMPTS_LOCATION` pour des prompts hors du jar), puis un redémarrage, sans nouvelle build |
| ADR-09 | Valkey pour cache, quotas, file d'ingestion et reprise SSE | Les cinq usages de la section 9 du dossier, derrière `griote.valkey.enabled` (D-29) : quota, droits d'accès, vecteurs de requête, file d'ingestion (Streams, groupe de consommateurs), reprise SSE. Sans Valkey, quota en PostgreSQL et file en mémoire |
| ADR-10 | Garage pour le stockage objet S3 | `S3DocumentArchive` garde l'original de chaque travail sous `works/<source>/<ref>/<sha-256>` ; Garage en dev (`scripts/garage-init.sh`) et en production |
| ADR-11 | Langfuse pour l'observabilité LLM, à côté de Grafana | Traces OpenTelemetry (OTLP) : étapes du pipeline, JDBC, Valkey et spans `gen_ai` de Spring AI avec l'usage de jetons. Langfuse les reçoit sur son point OTLP, sans adaptateur propre ; Grafana LGTM en dev (D-32) |

## Décisions prises pour ce socle

### D-12 — Le client HTTP du JDK plutôt qu'un SDK de fournisseur (remplacée par D-27)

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

### D-27 — Spring AI derrière les ports, à la place des clients écrits à la main

Remplace D-12. Le modèle (`ChatModel`, `EmbeddingModel`) et le lecteur PDF viennent de Spring AI
2.1 : flux Reactor avec contre-pression, nouvelle tentative avant le premier octet, observations
Micrometer `gen_ai` (jetons, latence) exportées comme le reste, et un écosystème (MCP, lecteurs de
documents) qu'on n'a pas à réécrire. Le risque de D-12, une abstraction qui déborde sur le cœur,
est tenu par les ports du dossier : Spring AI ne vit que dans des adaptateurs
(`SpringAiLlmGateway`, `SpringAiEmbeddingModel`, `PdfTextExtractor`, `CorpusTools`), et
`orchestration` reste sans framework (`ArchitectureTest`). Les beans de modèle sont construits
dans la `config` de chaque module, pas par l'auto-configuration de Spring AI, pour garder le
choix du fournisseur par propriété. La recherche reste la nôtre : `PgVectorStore` ne fait pas de
recherche hybride ni de fusion RRF.

### D-28 — PDF : une partie par page, l'intitulé du sommaire pour situer

Les mémoires sont des PDF. `PdfTextExtractor` lit chaque page avec le lecteur de pages de Spring
AI (PDFBox), puis rattache chaque page à l'entrée du sommaire (signets) qui la couvre : une
citation dit « 2.1 Méthode, p. 12-13 ». Le PDF est analysé une fois pour les deux. Le texte de
mise en page est recollé (lignes, mots coupés, espaces). Un PDF sans couche texte, un scan, est
refusé et noté dans le journal : pas d'OCR pour l'instant. Taille maximale 50 Mo par fichier.

### D-29 — Valkey optionnel, pour l'état partagé des répliques

Avec `griote.valkey.enabled`, chaque usage de la section 9 du dossier passe par Valkey :

| Usage | Structure | Durée |
| --- | --- | --- |
| Quota | un ensemble trié par utilisateur, la fenêtre glisse exactement | la fenêtre |
| Droits d'accès | `griote:acl:<sujet>:<travail>:<génération>` ; le webhook incrémente la génération du travail, ce qui périme d'un coup toutes les décisions sur lui | 60 s |
| Vecteurs de requête | clé = empreinte du modèle et du texte | 7 jours |
| File d'ingestion | un stream, un groupe de consommateurs ; un changement appliqué est acquitté et supprimé, la longueur du stream est le retard ; un changement abandonné est repris après 10 min | jusqu'à l'acquittement |
| Reprise SSE | un stream par réponse | 10 min |

Une panne de Valkey coûte un cache ou une reprise, jamais une réponse. Le quota du dossier est un
compteur `INCR` à fenêtre fixe ; on garde la fenêtre glissante de D-24, qui empêche de poser deux
fois le quota de part et d'autre d'une limite.

### D-30 — Le contrat de Griote Platform est écrit ici, à faire valider

`GriotePlatformConnector` suit les quatre opérations et les trois webhooks du dossier, avec les
formes JSON de `docs/platform-api.md`. Le contrôle d'accès est groupé (une requête pour tous les
travaux d'une réponse) et mis en cache. Les webhooks sont signés HMAC-SHA256 sur
`horodatage.corps`, avec 5 min de tolérance contre le rejeu. Un `work.access_changed` périme le
cache avant même d'entrer dans la file. Tant que la plateforme n'expose pas cette API, le
connecteur `local` lit un dossier de travaux Markdown ou PDF.

### D-31 — Une déconnexion n'arrête plus la réponse quand elle peut être reprise

Sans Valkey, un client qui part arrête la génération : personne ne lirait la suite. Avec Valkey,
seule une demande d'arrêt explicite (`DELETE /api/v1/streams/{id}`, vérifiée au plus une fois par
seconde) l'arrête. Un client coupé par le réseau reprend avec `Last-Event-ID` sur n'importe quelle
réplique. Le web le fait seul, deux fois au plus.

### D-32 — Classement d'intention en cascade, mesuré sur un jeu de référence

Les règles répondent quand elles sont sûres. Sinon, avec `griote.intent.router=cascade`, le modèle
répond par une étiquette, à température nulle et en quelques jetons. C'est la cascade de FrugalGPT
et le routeur d'Adaptive-RAG. `ReferenceSetTest` garde le plancher des règles à chaque build
(42 questions, français et anglais). `ModelEvaluationTest` compare les modèles sur le même jeu,
contre un vrai fournisseur, hors CI, et écrit son rapport dans `target/evaluation/`.

### D-33 — Pertinence en trois classes et soutien des citations

La recherche classe chaque passage comme dans CRAG, avec deux seuils de similarité :

- au-dessus de 0,6, il est pertinent ;
- sous 0,45, il ne l'est pas ;
- entre les deux, il est ambigu et n'est gardé que si le plein texte l'a aussi trouvé.

En sortie, deux contrôles :

- `QuoteFidelityRule` refuse une citation entre guillemets absente, mot pour mot, du passage cité ;
- `CitationSupport` mesure la part des citations dont le passage contient les mots porteurs de la
  phrase. C'est une borne basse, lexicale, de l'attribution de Rashkin et al. Elle est mesurée
  (`griote_ai_citations_total`, `ops.ai_trace`) mais ne fait pas refuser une réponse.

### D-34 — Connexion par le compte Griote Project, jeton en cookie httpOnly

La plateforme émet des jetons HS256 (`JWT_SECRET`, `sub` = identifiant du compte, 1 h). Griote AI
partage ce secret (`GRIOTE_JWT_SECRET`). Le web relaie l'identifiant et le mot de passe à la
connexion de la plateforme depuis son serveur, et ne garde que le jeton, dans un cookie httpOnly,
`SameSite=Lax`, qui expire avec lui. Son relais `/api/griote` ajoute ce jeton aux appels au
backend : les scripts de la page ne le voient jamais. Hors production, sans session, un jeton de
développement le remplace. À l'expiration, l'utilisateur se reconnecte : pas encore de
rafraîchissement.

### D-35 — Le corpus comme serveur MCP

Le serveur MCP de Spring AI (Streamable HTTP, `/mcp`) expose un outil, `search_griote_corpus`.
Il passe par la même recherche, la même notation de pertinence et le même contrôle d'accès que
les réponses, au nom de l'utilisateur du jeton. Il renvoie des passages, jamais du texte généré.
Un autre agent cite ainsi Griote Project sans que le corpus sorte de ses droits.

## Questions ouvertes (du dossier)

- Griote Platform exposera-t-elle l'API v1 des travaux, et quand ?
- Licences des travaux : lesquels peuvent être découpés, indexés, cités ?
- Authentification commune : secret partagé ou fournisseur OIDC (D-16 permet les deux) ?
- Quelle machine pour héberger le modèle ouvert retenu (D-23) ?
- Volumes attendus et durée de conservation des conversations.
