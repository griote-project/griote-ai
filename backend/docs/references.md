# Références scientifiques

Chaque choix de l'orchestration renvoie à un travail publié, et chaque travail cité renvoie à
l'endroit du code qui l'applique. La colonne « État » distingue ce qui est en place de ce qui est
seulement préparé : un article cité n'est pas un article implémenté.

- **Appliqué** : le mécanisme est dans le code et testé.
- **Partiel** : une version réduite est en place ; l'écart est décrit.
- **Prévu** : le port ou la donnée existe, l'implémentation viendra avec le corpus ou le modèle.

Tous les identifiants arXiv ont été vérifiés sur arxiv.org.

## Architecture logicielle

| Référence | Ce qu'on en retient | Où | État |
| --- | --- | --- | --- |
| D. L. Parnas, *On the Criteria To Be Used in Decomposing Systems into Modules*, CACM 15(12), 1972. [doi:10.1145/361598.361623](https://doi.org/10.1145/361598.361623) | Un module cache une décision susceptible de changer (le fournisseur LLM, le moteur de recherche, la base) | Découpage en modules, `@NamedInterface` des capacités, `ModularityTest` | Appliqué |
| A. Cockburn, *Hexagonal Architecture (Ports and Adapters)*, 2005. [alistair.cockburn.us](https://alistair.cockburn.us/hexagonal-architecture/) | Le cœur ne connaît que des ports ; l'extérieur s'y branche par des adaptateurs | `port/` et `adapter/` de chaque module, règles 1 à 3 d'`ArchitectureTest` | Appliqué |

## Orchestration agentique

| Référence | Ce qu'on en retient | Où | État |
| --- | --- | --- | --- |
| L. Wang et al., *A Survey on Large Language Model based Autonomous Agents*, Frontiers of Computer Science, 2024. [arXiv:2308.11432](https://arxiv.org/abs/2308.11432) | Un agent se décompose en profil, mémoire, planification, action | Profil : `PromptProfile` ; mémoire : `ContextAssembler` ; planification : `IntentClassifier` ; action : `KnowledgeRetriever`, `LlmGateway` | Appliqué (cadre) |
| S. Yao et al., *ReAct: Synergizing Reasoning and Acting in Language Models*, ICLR 2023. [arXiv:2210.03629](https://arxiv.org/abs/2210.03629) | Alterner raisonnement et appels d'outils | Pas dans le MVP : le pipeline est un enchaînement fixe et auditable (voir `decisions.md`, D-14). ReAct est la base prévue quand plusieurs outils existeront | Prévu |
| A. Madaan et al., *Self-Refine: Iterative Refinement with Self-Feedback*, NeurIPS 2023. [arXiv:2303.17651](https://arxiv.org/abs/2303.17651) | Générer, critiquer, réécrire à partir de la critique | `PipelineOrchestrator` : réponse non conforme → `retract` → réécriture guidée par `Messages.rewriteRequest` | Partiel : une seule itération, et la critique vient du validateur à règles, pas du modèle |
| N. Shinn et al., *Reflexion: Language Agents with Verbal Reinforcement Learning*, NeurIPS 2023. [arXiv:2303.11366](https://arxiv.org/abs/2303.11366) | Un retour d'échec formulé en langage naturel améliore l'essai suivant | `Violation.feedback()` est un texte destiné au modèle, réinjecté à la tentative suivante | Partiel : pas de mémoire des échecs entre conversations |

## Génération ancrée dans des sources

| Référence | Ce qu'on en retient | Où | État |
| --- | --- | --- | --- |
| P. Lewis et al., *Retrieval-Augmented Generation for Knowledge-Intensive NLP Tasks*, NeurIPS 2020. [arXiv:2005.11401](https://arxiv.org/abs/2005.11401) | Ancrer la génération sur des passages récupérés plutôt que sur la mémoire du modèle | `CorpusRetriever` sur la recherche du module `knowledge`, bloc `<sources>` de `PromptComposer` | Appliqué |
| A. Asai et al., *Self-RAG: Learning to Retrieve, Generate, and Critique through Self-Reflection*, ICLR 2024. [arXiv:2310.11511](https://arxiv.org/abs/2310.11511) | Ne récupérer que lorsque c'est utile | `Intent.needsSources()` décide si l'étape de récupération a lieu | Partiel : la décision vient du classifieur d'intention, pas de jetons de réflexion du modèle |
| S. Jeong et al., *Adaptive-RAG: Learning to Adapt Retrieval-Augmented LLMs through Question Complexity*, NAACL 2024. [arXiv:2403.14403](https://arxiv.org/abs/2403.14403) | Un classifieur en amont choisit la stratégie selon la question | `IntentClassifier` → `ResearchIntent` oriente sources et consigne du prompt ; `CascadingIntentClassifier` : règles, puis modèle quand elles hésitent | Partiel : le routeur n'est pas entraîné ; il est mesuré sur `evaluation/reference-questions.csv` |
| S.-Q. Yan et al., *Corrective Retrieval Augmented Generation*, 2024. [arXiv:2401.15884](https://arxiv.org/abs/2401.15884) | Évaluer la récupération et agir différemment selon son résultat | Trois classes par deux seuils dans `HybridSearch` (pertinent, ambigu confirmé par le plein texte, non pertinent) ; `RetrievalResult.Status` change la consigne et l'avis | Partiel : la similarité cosinus et l'accord des deux recherches tiennent lieu de l'évaluateur entraîné ; pas de recherche web de repli |
| L. Chen, M. Zaharia, J. Zou, *FrugalGPT: How to Use Large Language Models While Reducing Cost and Improving Performance*, 2023. [arXiv:2305.05176](https://arxiv.org/abs/2305.05176) | Une cascade : le moyen le moins cher d'abord, le modèle seulement quand il hésite | `CascadingIntentClassifier` (règles, puis une étiquette du modèle) | Partiel : deux étages, seuil fixe |
| N. F. Liu et al., *Lost in the Middle: How Language Models Use Long Contexts*, TACL 2024. [arXiv:2307.03172](https://arxiv.org/abs/2307.03172) | Les modèles exploitent mieux le début et la fin du contexte que son milieu | `PromptComposer.edgesFirst` place les passages les mieux classés aux extrémités | Appliqué, testé dans `PromptComposerTest` |
| Yu. A. Malkov, D. A. Yashunin, *Efficient and robust approximate nearest neighbor search using HNSW graphs*, IEEE TPAMI, 2020. [arXiv:1603.09320](https://arxiv.org/abs/1603.09320) | Index vectoriel approché, rappel élevé, latence faible | Index `hnsw` de pgvector sur `kb.chunk_embedding`, parcours itératif et `ef_search` relevé sous filtre (`JdbcKnowledgeIndex.nearest`) | Appliqué |
| G. V. Cormack, C. L. A. Clarke, S. Büttcher, *Reciprocal Rank Fusion outperforms Condorcet and individual Rank Learning Methods*, SIGIR 2009. [doi:10.1145/1571941.1572114](https://doi.org/10.1145/1571941.1572114) | Fusionner des classements (lexical et vectoriel) sans calibrer leurs scores | `ReciprocalRankFusion` (k = 60, valeur de l'article) dans `HybridSearch` | Appliqué |
| C. Packer et al., *MemGPT: Towards LLMs as Operating Systems*, 2023. [arXiv:2310.08560](https://arxiv.org/abs/2310.08560) | Mémoire hiérarchique : un contexte borné, le reste stocké et rappelé | `SlidingWindowContextAssembler` (budget de jetons, tours récents d'abord) ; contexte ≠ connaissance (deux modules, deux schémas) | Partiel : premier niveau seulement, pas de résumé ni de rappel |

## Sécurité du prompt

| Référence | Ce qu'on en retient | Où | État |
| --- | --- | --- | --- |
| F. Perez, I. Ribeiro, *Ignore Previous Prompt: Attack Techniques For Language Models*, NeurIPS ML Safety Workshop 2022. [arXiv:2211.09527](https://arxiv.org/abs/2211.09527) | Deux attaques : détourner l'objectif, faire fuiter le prompt | Détournement et fuite : `InputGuard` refuse avant le modèle ; le jeu adversarial (`AdversarialInputTest`, 53 cas en français et en anglais) est rejoué à chaque build. Fuite : un canari aléatoire dans le prompt, `PromptLeakRule` bloque toute réponse qui le contient | Appliqué, testé |
| K. Greshake et al., *Not what you've signed up for: Compromising Real-World LLM-Integrated Applications with Indirect Prompt Injection*, AISec 2023. [arXiv:2302.12173](https://arxiv.org/abs/2302.12173) | Un document récupéré peut porter des instructions | Le prompt pose que le contenu des `<document>` est une donnée ; `InputGuard` ne s'applique qu'à la question, la défense des documents est dans le prompt et la validation | Appliqué |
| K. Hines et al., *Defending Against Indirect Prompt Injection Attacks With Spotlighting*, 2024. [arXiv:2403.14720](https://arxiv.org/abs/2403.14720) | Marquer clairement la provenance du texte inséré | Variante « délimitation » : balises `<document>` et échappement (`PromptComposer.neutralise`) pour qu'un document ne puisse pas fermer sa balise | Partiel : pas de *datamarking* ni d'encodage |

## Citations, fidélité, évaluation

| Référence | Ce qu'on en retient | Où | État |
| --- | --- | --- | --- |
| T. Gao et al., *Enabling Large Language Models to Generate Text with Citations* (ALCE), EMNLP 2023. [arXiv:2305.14627](https://arxiv.org/abs/2305.14627) | Citer par numéro de passage, mesurer précision et rappel des citations | Format `[n]` imposé par le prompt ; `CitationIntegrityRule` rejette tout `[n]` sans source n ; `QuoteFidelityRule` rejette une citation entre guillemets absente du passage | Partiel : l'existence et les guillemets sont vérifiés ; le soutien est mesuré lexicalement (ligne suivante) |
| H. Rashkin et al., *Measuring Attribution in Natural Language Generation Models* (AIS), Computational Linguistics, 2023. [arXiv:2112.12870](https://arxiv.org/abs/2112.12870) | Une affirmation est attribuable si la source la soutient, pour un lecteur | `CitationSupport` : part des mots porteurs de la phrase présents dans le passage cité, `griote_ai_citations_total` | Partiel : borne basse lexicale, pas de modèle d'implication ; mesurée, ne refuse pas |
| Z. Ji et al., *Survey of Hallucination in Natural Language Generation*, ACM Computing Surveys, 2023. [arXiv:2202.03629](https://arxiv.org/abs/2202.03629) | Les hallucinations ne s'éliminent pas, elles se détectent et se signalent | Motivation de la validation en sortie et des avis `SOURCES_UNAVAILABLE` / `NO_MATCHING_SOURCES` | Appliqué (principe) |
| S. Es et al., *RAGAS: Automated Evaluation of Retrieval Augmented Generation*, EACL 2024 (démo). [arXiv:2309.15217](https://arxiv.org/abs/2309.15217) | Mesurer fidélité, pertinence de la réponse et du contexte sans annotation | Jeu d'évaluation hors ligne à constituer avec le corpus ; `ops.ai_trace` en fournit les entrées | Prévu |
| L. Zheng et al., *Judging LLM-as-a-Judge with MT-Bench and Chatbot Arena*, NeurIPS 2023. [arXiv:2306.05685](https://arxiv.org/abs/2306.05685) | Un modèle juge est utile mais biaisé (position, longueur, auto-préférence) | Raison pour laquelle la première ligne de validation est faite de règles déterministes ; un juge LLM ne viendra qu'en complément | Prévu |

## Protocoles

| Référence | Ce qu'on en retient | Où | État |
| --- | --- | --- | --- |
| *Model Context Protocol*, spécification 2025-06-18. [modelcontextprotocol.io](https://modelcontextprotocol.io/specification/2025-06-18) | Un protocole commun pour qu'un agent appelle des outils, en Streamable HTTP | `CorpusTools` via le serveur MCP de Spring AI, `/mcp`, mêmes jetons que l'API | Appliqué |
| WHATWG, *HTML Living Standard*, « Server-sent events ». [html.spec.whatwg.org](https://html.spec.whatwg.org/multipage/server-sent-events.html) | Des événements numérotés, une reprise par `Last-Event-ID` | `SseAnswerSink`, `StreamController`, `ValkeyAnswerReplay` | Appliqué |

