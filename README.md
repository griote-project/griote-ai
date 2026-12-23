# Griote AI

L'assistant de recherche de [Griote Project](https://griote-project.org), la plateforme qui
publie et fait lire les mémoires de master en technologies soutenus en Afrique.

> **Aperçu, frontend uniquement.** Griote AI est en cours de développement. Aucun modèle n'est
> connecté et rien ne quitte le navigateur. Quelle que soit la question, il répond par une
> présentation de Griote Project et de ce que sera Griote AI ; l'interface le dit en permanence.

![Accueil](docs/screenshots/01-accueil-desktop-light.png)

## Ce que fait cet aperçu

- **Une interface de conversation complète** : accueil avec suggestions, zone de saisie,
  réponse diffusée mot à mot, arrêt en cours de réponse, copie, historique groupé par date,
  suppression, thème clair, sombre ou système.
- **Une réponse unique** : ce qu'est Griote Project, son but, où il est hébergé
  (griote-project.org), ce que sera Griote AI et qu'il arrive bientôt, puis trois liens vers la
  plateforme (mémoires, à propos, inscription). La question de l'utilisateur est reprise telle
  quelle.
- **Pensé d'abord pour le téléphone** : zone de saisie ancrée en bas, cibles tactiles de 44 px,
  zones sûres (encoche, barre d'accueil), pas de zoom iOS sur la saisie, Entrée qui va à la
  ligne sur clavier tactile, menu en tiroir, installable comme application (manifeste PWA).
- **Historique local** : les conversations restent sur l'appareil (`localStorage`, 50 au plus).

| Mobile | Réponse |
| --- | --- |
| ![Accueil mobile](docs/screenshots/01-accueil-mobile-light.png) | ![Réponse mobile](docs/screenshots/04-reponse-fin-mobile-light.png) |

## Lancer le projet

Prérequis : Node.js 22 et pnpm (`corepack enable` suffit). Aucun fichier de configuration.

```bash
pnpm install
pnpm dev            # http://localhost:3000
```

| Commande | Effet |
| --- | --- |
| `pnpm dev` | Serveur de développement |
| `pnpm build` puis `pnpm start` | Build et serveur de production |
| `pnpm typecheck` | Types des routes, puis TypeScript strict |
| `pnpm lint` | ESLint |
| `pnpm test` | Tests unitaires (Vitest) du domaine et des adaptateurs |
| `pnpm visual-check <url>` | Parcours dans le Google Chrome installé (Playwright) : captures bureau, tablette, mobile, clair et sombre ; échoue sur une erreur console, un débordement horizontal ou une cible tactile de moins de 44 px sur mobile |

## Architecture

Le code suit une architecture en couches (domaine, adaptateurs, composition, écrans) et les
principes SOLID. Le détail est dans **[docs/architecture.md](docs/architecture.md)** ; l'essentiel :

```
src/
  config/          faits sur Griote : nom, URL, pages, domaines
  core/            domaine pur : conversations, réducteur, ports AssistantGateway et ConversationRepository
  infrastructure/  adaptateurs : passerelle d'annonce, stockage localStorage et mémoire
  services/        racine de composition : le seul endroit qui choisit les adaptateurs
  features/        écrans par fonctionnalité : chat, conversation, history, conversations (état)
  components/      ui (shadcn), brand, layout
  app/             routes Next.js : / et /c/[id]
```

**Brancher le vrai backend** : écrire un adaptateur qui implémente `AssistantGateway` (et, si
l'historique doit suivre l'utilisateur, `ConversationRepository`), puis le choisir dans
`src/services/services.ts`. Les écrans ne changent pas.

## Stack

| Élément | Choix | Raison |
| --- | --- | --- |
| Framework | Next.js 16, App Router, `cacheComponents` | Configuration existante, conservée |
| UI | Tailwind CSS 4, shadcn/ui sur Radix, Lucide | Même socle que le frontend de Griote Project |
| Réponses | react-markdown + remark-gfm | Un modèle répond en Markdown : le rendu est prêt pour le vrai flux |
| Thème | next-themes | Pas de flash de thème au chargement |
| Animations | CSS uniquement | Les rares animations utiles n'ont pas besoin de Motion |
| Tests | Vitest (unitaires), Playwright avec le Chrome du système (navigateur) | Aucun navigateur à télécharger |

## Documentation

- [docs/architecture.md](docs/architecture.md) : couches, ports, SOLID, brancher le backend
- [docs/design-system.md](docs/design-system.md) : couleurs, typographie, mouvement, mobile, composants
- [docs/design-research.md](docs/design-research.md) : étude de SciSpace, Claude, Perplexity,
  NotebookLM, Elicit et de griote-project.org
- [docs/screenshots/](docs/screenshots/) : captures générées par `pnpm visual-check`

## Travailler avec Claude Code

`CLAUDE.md` décrit le projet et ses règles ; `.claude/skills/` contient `griote-ui` (système de
design), `visual-check` (validation dans le navigateur) et `emil-design-eng` (finitions et
animations, repris du dépôt Griote Platform, empreinte dans `skills-lock.json`).
