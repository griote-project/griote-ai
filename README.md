# Griote AI

L'assistant de recherche académique de [Griote Project](https://griote-project.org), la
plateforme qui publie les travaux de recherche en technologie. Griote AI aidera à trouver,
comprendre et citer ces travaux.

**En développement.** Le service répond à partir d'un corpus de démonstration ; il sera relié à
Griote Platform dès que celle-ci exposera l'API décrite dans
[backend/docs/platform-api.md](backend/docs/platform-api.md).

| Dossier | Contenu | État |
| --- | --- | --- |
| [web/](web/) | Interface (Next.js 16, TypeScript, Tailwind 4) | Aperçu en ligne ; mode `backend` : sources, reprise, arrêt, avis, connexion |
| [backend/](backend/) | Service (Java 21, Spring Boot 4, Spring AI, architecture hexagonale) | MVP : corpus pgvector, recherche hybride, pipeline vérifié, MCP |
| [deploy/](deploy/) | Déploiement auto-hébergé (Docker Compose, vLLM) | Prêt à essayer, pas encore en production |

Chaque dossier a son README : démarrage, commandes, architecture.

## Principes communs

- **Contrat d'abord.** Griote AI ne lit jamais la base de Griote Platform ; il passera par son API
  versionnée.
- **Fournisseurs interchangeables.** Modèle de langage, embeddings, index : chacun derrière un port,
  remplaçable sans toucher au reste.
- **Gratuit et performant d'abord.** Modèles à poids ouverts sous licence permissive, exécutés
  chez nous, avant toute API payante (voir [backend/docs/decisions.md](backend/docs/decisions.md), D-23).
- **Libre et auto-hébergé.** PostgreSQL, Valkey, Garage, vLLM, Grafana : des images libres, sans
  fournisseur cloud payant.
- **Honnêteté.** L'interface et le service disent ce qui n'est pas encore disponible au lieu de
  l'inventer.

## Licence

Voir [LICENSE](LICENSE).
