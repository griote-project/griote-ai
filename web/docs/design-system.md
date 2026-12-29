# Griote AI — Système de design

Le système vit dans [`src/app/globals.css`](../src/app/globals.css). Ce document explique les
choix ; en cas de désaccord, le CSS fait foi.

## Principe directeur

**Papier, encre, et la terre cuite de Griote.** Griote AI est un lieu de lecture et de réflexion :
l'interface s'efface derrière le texte. L'identité tient à trois choses seulement :

1. la **typographie** (une serif pour la voix, une sans-serif pour l'interface) ;
2. l'**accent terre cuite**, rare, hérité de Griote Project ;
3. le **G en barres verticales**, qui s'anime quand Griote AI travaille.

L'africanité se lit dans les contenus — les exemples, les établissements, les problématiques —
jamais dans des motifs décoratifs.

## Couleurs

Toutes les valeurs sont des variables CSS, déclinées en clair et en sombre. Les noms shadcn
(`background`, `primary`, `muted`…) sont conservés pour que les primitives générées suivent.

| Rôle | Variable | Clair | Sombre | Usage |
| --- | --- | --- | --- | --- |
| Fond | `--background` | `#fbfaf7` | `#141518` | Page, colonne de lecture |
| Surface | `--surface` | `#f3f1ec` | `#1a1b1f` | Barre latérale, en-têtes de tableau, appui sur les cartes |
| Carte | `--card` | `#ffffff` | `#1e1f24` | Zone de saisie, cartes de source |
| Encre | `--foreground` | `#15171c` | `#ecebe6` | Texte principal, bouton principal |
| Secondaire | `--muted-foreground` | `#5e6169` | `#9fa0a6` | Métadonnées, aide |
| Tertiaire | `--subtle-foreground` | `#6f7179` | `#85868d` | Libellés de section, placeholders |
| Bordure | `--border` / `--border-strong` | `#e6e2da` / `#d6d1c7` | `#2a2b31` / `#383940` | Filets, contours |
| Marque | `--brand` | `#d9552b` | `#e8683e` | Logo, statut « en développement », filet de citation (jamais du texte sur fond clair) |
| Marque, texte | `--brand-ink` | `#b4411c` | `#ec7a52` | Texte et icônes en accent |
| Marque, fond | `--brand-soft` | `#fcece5` | `#2a1e19` | Badge « en développement », pastilles des liens vers Griote |
| Succès | `--success` | `#1c7a4f` | `#4fb985` | « Copié » |
| Danger | `--destructive` | `#c42b2b` | `#e5625e` | Suppression, erreurs |

**Contrastes vérifiés (WCAG)** sur `#fbfaf7` : encre 17,2:1 · secondaire 5,9:1 · tertiaire
4,6:1 · `brand-ink` 5,4:1. La terre cuite vive `#d9552b` (3,8:1) est réservée aux éléments non
textuels. En sombre : secondaire 7,0:1, `brand-ink` 6,5:1.

**Règle de l'accent** : la terre cuite signale (1) la marque, (2) le statut de l'aperçu, (3) ce
qui mène à griote-project.org. Le reste est encre et neutres. Quand les réponses citeront les
mémoires de Griote, ces citations seront teintées et celles d'articles resteront neutres : la
valorisation des travaux africains sera visible sans être criarde.

## Typographie

| Famille | Police | Rôle |
| --- | --- | --- |
| `font-sans` | Geist | Interface, intertitres des réponses, messages de l'utilisateur. C'est la police de Griote Project |
| `font-serif` | Newsreader (axe optique) | Accroche d'accueil, corps des réponses, suggestions |
| `font-mono` | Geist Mono | Réservée (code, DOI) |

Échelle utilisée :

| Usage | Taille / interligne | Graisse |
| --- | --- | --- |
| Accroche d'accueil | `clamp(2rem → 2.75rem)` / 1.08 | 400, serif, `-0.022em` |
| Titre d'état (conversation introuvable) | 1.5rem / 1.33 | 400, serif |
| Corps de réponse | 17px / 1.72 | serif |
| Intertitre de réponse | 18px (h2), 16px (h3) / 1.3 | 600, sans |
| Interface, messages | 15px / 1.6 | 400–500, sans |
| Métadonnées | 12–13px | 400–500, sans |
| Libellés de section | 12px, capitales, `tracking-wide` | 500, sans |

La colonne de réponse mesure au plus **46rem** (≈ 70 caractères en serif 17px), mesure de
confort pour un texte scientifique long. Les styles de réponse sont dans la classe `.answer`.

## Espacements, rayons, ombres

- **Grille de 4 px** (échelle Tailwind). Rythme vertical : 28px entre un message et la réponse,
  +24px entre deux échanges.
- **Rayons** : 6px (pastilles), 8–10px (boutons, liens de navigation), 12px (cartes de liens,
  lignes de l'historique), 22px (zone de saisie), plein (badge, bouton d'envoi).
- **Ombres** : deux seulement. `shadow-composer` pour la zone de saisie, `shadow-popover` pour
  les aperçus et panneaux flottants. Le reste est séparé par des filets, pas par des ombres.

## Mouvement

On n'anime que ce qui informe.

| Élément | Animation | Durée / courbe |
| --- | --- | --- |
| Apparition d'un message, des liens | fondu + 6px vers le haut | 320ms, `ease-out-quart` |
| Rédaction de la réponse | barres du G en onde, décalées de 50ms | 1,1s en boucle |
| Tiroir de navigation (mobile) | glissement depuis la gauche | 200ms |
| Barre latérale (bureau) | marge négative | 300ms, `ease-out-expo` |
| Survol, focus | couleur, bordure | 150–200ms |
| Appui sur un bouton rond | `scale(0.95)` | instantané |

Aucune animation sur la navigation ni sur les raccourcis. Avec `prefers-reduced-motion`, tout est
coupé ; le libellé « rédige sa réponse… » et l'état `aria-busy` suffisent à dire ce qui se passe.

## États interactifs

- **Focus clavier** : contour 2px `--ring` (terre cuite foncée), décalé de 2px, sur tout élément
  focusable.
- **Survol** (pointeurs précis seulement) : fond `muted` ou `surface`, jamais de changement de
  taille.
- **Appui** (tactile) : fond `surface` sur les cartes et lignes, `scale(0.95)` sur les boutons
  ronds. Pas de sélection de texte sur les boutons.
- **Désactivé** : fond `muted`, icône tertiaire.
- **Actif** : `aria-current` dans l'historique, fond `sidebar-accent`.

## Composants

| Domaine | Composants | Dossier |
| --- | --- | --- |
| Marque | `GrioteMark` (option `speaking`), `GrioteLogo` | `components/brand` |
| Structure | `AppShell`, `Sidebar`, `TopBar`, `ThemeMenu` | `components/layout` |
| Accueil et saisie | `WelcomeView`, `Composer`, `SuggestionList`, `DemoNotice` | `features/chat` |
| Conversation | `ConversationView`, `ConversationHeader`, `UserMessage`, `AssistantMessage`, `Markdown`, `RelatedLinks`, `MessageActions` | `features/conversation` |
| Historique | `HistoryList` (groupé par `groupByRecency`) | `features/history` |
| Primitives | `Button`, `Tooltip`, `DropdownMenu`, `Sheet`, `Dialog` (shadcn/ui, base Radix) | `components/ui` |

## Mode sombre

Proposé parce qu'il sert un vrai usage : la lecture longue le soir, sur des écrans de portable.
Le sombre est **chaud** (encre bleutée, pas de noir pur), la terre cuite est éclaircie pour
garder son contraste. Le thème suit le système par défaut ; le choix se fait depuis le bouton
soleil, en bas de la barre latérale.

## Mobile

Le téléphone est le premier écran de Griote AI, comme pour la plateforme. Les règles :

- **Le pouce d'abord.** Zone de saisie ancrée en bas de l'écran, y compris sur l'accueil ;
  bouton « nouvelle conversation » en haut à droite, menu en haut à gauche.
- **44 px minimum** pour tout ce qui se touche sous `md` (`size-11`, `h-11`), ramené à
  32–36 px sur bureau. `pnpm visual-check` échoue en dessous.
- **Zones sûres.** `viewport-fit=cover` ; les barres collées aux bords utilisent `pt-safe`,
  `pb-safe` ou `pb-safe-3`. Les hauteurs sont en `dvh`. Le clavier virtuel redimensionne la page
  (`interactive-widget=resizes-content`), la zone de saisie reste visible au-dessus.
- **Saisie confortable.** Texte de 16 px dans la zone de saisie (pas de zoom iOS), Entrée qui va
  à la ligne sur clavier tactile (l'envoi est le rôle du bouton), pas de focus automatique qui
  ouvrirait le clavier. Ce qui est tapé avant le chargement complet de la page est conservé.
- **Pas de rebond parasite** (`overscroll-behavior: none`), pas de sélection de texte sur les
  boutons.
- **Installable** : manifeste PWA, icônes de Griote, affichage `standalone`.

## Responsive

| Largeur | Barre latérale | Zone de saisie |
| --- | --- | --- |
| < 768px (mobile) | Tiroir (`Sheet`) ouvert par le bouton menu | Ancrée en bas, accueil compris |
| ≥ 768px (tablette, bureau) | Fixe, repliable | Sous le titre sur l'accueil, en bas dans une conversation |

## Ce qu'on s'interdit

Dégradés, glassmorphism, orbes lumineux, avatar de robot, bulles des deux côtés, cartes pour des
éléments qui sont des lignes, motifs « ethniques » décoratifs, couleurs d'accent multiples.
