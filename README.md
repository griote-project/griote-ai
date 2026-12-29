# Griote AI

L'assistant de recherche académique de [Griote Project](https://griote-project.org), la
plateforme qui publie les travaux de recherche en technologie. Griote AI aidera à trouver,
comprendre et citer ces travaux.

**En développement.** Rien n'est encore branché à Griote Platform.

| Dossier | Contenu | État |
| --- | --- | --- |
| [web/](web/) | Interface (Next.js 16, TypeScript, Tailwind 4) | Aperçu : une réponse unique présente le projet |
| [backend/](backend/) | Service (Java 21, Spring Boot 4, architecture hexagonale) | Socle du MVP : API, flux SSE, pipeline d'orchestration, traces |

Chaque dossier a son README : démarrage, commandes, architecture.

## Principes communs

- **Contrat d'abord.** Griote AI ne lit jamais la base de Griote Platform ; il passera par son API
  versionnée.
- **Fournisseurs interchangeables.** Modèle de langage, embeddings, index : chacun derrière un port,
  remplaçable sans toucher au reste.
- **Gratuit et performant d'abord.** Modèles à poids ouverts sous licence permissive, exécutés
  chez nous, avant toute API payante (voir [backend/docs/decisions.md](backend/docs/decisions.md), D-23).
- **Honnêteté.** L'interface et le service disent ce qui n'est pas encore disponible au lieu de
  l'inventer.

## Licence

Voir [LICENSE](LICENSE).
