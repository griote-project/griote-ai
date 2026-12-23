# Griote AI — Recherche UI/UX

Observations faites le 20 décembre 2026, dans un navigateur, sur les produits eux-mêmes (pages
publiques et, pour Perplexity, une vraie question posée en français). Les captures ne sont pas
reproduites ici : on retient ce qui sert la conception de Griote AI.

## 1. Le point de départ : Griote Project

[griote-project.org](https://griote-project.org) est la plateforme mère. Ce qu'on y voit fixe
le cadre de Griote AI :

- **Voix éditoriale directe, à la première personne du pluriel** : « Valorisons la recherche tech
  africaine. », « Déposez. Nous vérifions. », « Votre recherche mérite d'être valorisée. ».
  Phrases courtes, verbes d'action, pas de jargon marketing.
- **Identité visuelle** : Geist (sans-serif, titres en 600 très resserrés), encre `#111318`,
  papier chaud `#f4f3f0`, un seul accent terre cuite `#d9552b`. Le logo est un **G dessiné par
  des barres verticales**, « la voix du griot, ligne après ligne ». Le site anime déjà ces barres
  en vague pour ses chargements.
- **Périmètre** : des mémoires de master en technologie (Cloud et DevOps, Cybersécurité, IA,
  Science des données, Systèmes embarqués et IoT, Web et mobile…). Le résumé est public, le texte
  intégral réservé aux membres. Chaque mémoire porte : niveau, année, titre, établissement,
  auteur vérifié.

**Conséquence** : Griote AI doit être reconnaissable comme un produit Griote (mêmes fondations
de marque), mais avec son propre registre — celui de la lecture et de la réflexion, pas de la
vitrine.

## 2. Observations par produit

### SciSpace — la recherche comme « tâche »

- Rail d'icônes très fin à gauche (nouveau, accueil, outils, bibliothèque), tout l'espace au
  centre.
- Un seul grand champ : « Give me any task to work on… ». En dessous, des **puces d'outils**
  (Search Papers, Literature Review, Draft, Diagrams, Presentation). Le menu « Tools » propose
  des modes lourds décrits par leur portée (« Deep Research — Up to 500 papers », « Systematic
  Research — PRISMA 2020 »).
- Sélecteur de niveau d'effort (« Lite ») et micro dans la barre du champ.

**À retenir** : nommer les capacités par *ce que l'utilisateur veut faire*, et décrire un mode
par sa portée concrète. **À éviter** : la liste d'outils façon boîte à outils, qui suppose que
l'étudiant sait déjà de quoi il a besoin.

### Claude — la sobriété comme qualité

- Barre latérale : « Créer », « Rechercher », « Projets », « Votre bibliothèque », « Explorer »,
  puis l'historique « Récents ». Aucune icône superflue, libellés courts.
- Accueil : une seule phrase d'accroche en **serif léger (≈31 px, graisse 360)**, puis le champ
  (≈656 px de large). La serif donne immédiatement un ton de conversation posée.
- Le champ porte peu de choses : « + » pour joindre, sélecteur de modèle discret.

**À retenir** : serif pour la voix, sans-serif pour l'interface ; un champ ≈ 650–700 px ; un
historique en simple liste de titres. **À éviter** : copier la palette beige-orangé, trop proche
d'une marque existante — Griote a déjà sa propre terre cuite, plus vive, utilisée avec parcimonie.

### Perplexity — la réponse sourcée

Question posée : « Quelles méthodes pour étudier l'adoption du mobile money au Cameroun ? ».

- **Corps de réponse en serif 16 px / 26 px**, colonne ≈ 600 px ; intertitres en sans-serif gras.
  Le contraste serif (lecture) / sans (structure) rend une réponse longue scannable.
- Citations sous forme de **pastilles de domaine en fin de phrase** (« journals.openedition +2 »),
  survol = aperçu, clic = source.
- En tête de réponse : « Terminé › », un résumé repliable des étapes de recherche.
- Onglets « Réponse / Liens / Images » ; panneau « Sources · 10 » à droite.
- En fin de réponse : barre d'actions (copier, j'aime, je n'aime pas, bifurquer, « 10 sources »)
  puis **relances** préfixées d'une flèche « ↳ » (« Quelles variables socio-économiques inclure
  dans le modèle »).

**À retenir** : citation *dans* la phrase, aperçu au survol, liste des sources à part, relances
concrètes. **À éviter** : les pastilles de domaine web — pour un étudiant, « un mémoire de
l'Université de Douala, 2023 » a plus de sens qu'un nom de domaine.

### NotebookLM (désormais « Gemini Notebook ») — le document au centre

- Trois panneaux : **Sources** (ajout, recherche web, « Drop sources here »), **Chat**,
  **Studio** (résumé audio, carte mentale, rapports, quiz…).
- Le champ affiche un compteur « 0 source » : on sait toujours sur quoi l'IA s'appuie.
- Accueil du notebook : trois intentions en cartes (« Découvrir un nouveau sujet », « Créer
  quelque chose », « Avancer sur un projet »).
- Sous le champ : « Vérifiez les réponses […], car il peut se tromper. »
- Une citation cliquée ouvre la source **au passage exact**.

**À retenir** : rendre visible le *périmètre documentaire* de la conversation ; avertissement de
fiabilité permanent mais discret. **À éviter** : trois panneaux d'emblée — trop dense pour un
premier contact, surtout sur un ordinateur portable d'étudiant.

### Elicit — la rigueur comme promesse

- Display en **serif**, vert pétrole profond, beaucoup de blanc : registre « publication
  scientifique ».
- Vocabulaire de la méthode : « Refine your protocol », « Screen each paper », « Extract data »,
  « Synthesize the evidence » ; chaque affirmation « cites the exact sentence ».
- Champ unique « Make your next breakthrough » avec un sélecteur d'agent au-dessus.

**À retenir** : la crédibilité vient de la **traçabilité** (chaque affirmation reliée à une
source) et des tableaux de synthèse, pas de la décoration. **À éviter** : le ton « agent
swarms », éloigné d'un étudiant de master qui cherche d'abord à être guidé.

### Sources complémentaires (Dribbble, Behance, Awwwards, Lapa)

Les maquettes « AI chat » y sont dominées par les dégradés violets, le verre dépoli et les orbes
lumineux. Elles servent surtout de **contre-exemple** : aucun des cinq produits sérieux étudiés
ne les utilise. Ce qui revient chez les meilleurs : fonds légèrement chauds, une seule couleur
d'accent, typographie soignée, hiérarchie par l'espace plutôt que par des cartes.

## 3. Ce que l'on retient pour l'UX

1. **Une serif pour lire, une sans-serif pour agir.** Convergence nette chez Claude, Perplexity
   et Elicit. C'est le levier le plus puissant pour sortir du « clone de ChatGPT ».
2. **Partir de l'intention, pas de l'outil.** Un étudiant ne pense pas « literature review » mais
   « je n'arrive pas à formuler ma problématique ».
3. **La citation fait partie de la phrase.** Repère numéroté inline, aperçu au survol, liste
   complète à côté.
4. **Le périmètre est toujours visible** : quels documents sont joints, combien de sources.
5. **La démarche est montrée** (« Démarche › » repliable) : c'est pédagogique, et cela
   correspond à la mission d'accompagnement.
6. **Les relances prolongent la réflexion** au lieu de laisser une page blanche.
7. **L'honnêteté est un élément d'interface** : avertissement permanent, sources d'exemple
   marquées comme telles.

## 4. Choix recommandés pour Griote AI

| Sujet | Choix | Pourquoi |
| --- | --- | --- |
| Typographie | Geist (interface, marque Griote) + Newsreader (voix et lecture) | Continuité avec Griote, registre éditorial pour les réponses |
| Couleur | Papier chaud, encre, terre cuite Griote en accent rare | Identité existante, crédible, pas de dégradé |
| Signature | Le G en barres s'anime en onde pendant la génération | La « parole du griot » devient l'état « réflexion » |
| Accueil | Question en serif, champ large, 5 intentions de recherche, pistes ancrées dans des réalités africaines | Communique la vocation dès la première seconde |
| Réponses | Colonne ≈ 70 caractères, intertitres sans-serif, tableaux, encadrés de citation | Contenu scientifique long sans fatigue |
| Sources | Repères numérotés, aperçu au survol, panneau latéral avec type (mémoire Griote, article, rapport, ouvrage), référence APA copiable | Traçabilité, valorisation des mémoires africains |
| Navigation | Nouvelle conversation, Découvrir, Bibliothèque, Historique | Architecture simple, extensible |
| Africanité | Dans les contenus (exemples, établissements, problématiques), pas dans des motifs | Demande explicite du cahier des charges |

## 5. Composants à concevoir

- **Marque** : `GrioteMark`, `MarkLoader` (onde), logotype « Griote AI ».
- **Structure** : `AppShell`, `Sidebar` (repliable sur ordinateur, tiroir sur mobile),
  `HistoryList` groupée par période, `ThemeMenu`, en-tête mobile.
- **Accueil** : `WelcomeView`, `IntentPicker`, `SuggestionList`.
- **Saisie** : `Composer` (auto-hauteur, pièces jointes, glisser-déposer, intention active,
  envoi / arrêt), `AttachmentChip`.
- **Conversation** : `UserMessage`, `AssistantMessage`, `ResearchSteps`, `Markdown`,
  `Citation`, `MessageActions`, `FollowUps`, `GeneratingIndicator`.
- **Sources** : `SourcesPanel` (onglets Sources / Documents), `SourceCard`, `SourceTypeBadge`,
  `DocumentCard`.

## 6. Erreurs de conception à éviter

- Dégradés multicolores, glassmorphism, orbes, avatars de robot.
- Des cartes pour tout : les suggestions sont des lignes de texte, pas des tuiles.
- Les bulles des deux côtés : la réponse de l'assistant est un *texte*, pas une bulle.
- Des motifs « africains » décoratifs (wax, bogolan) plaqués sur l'interface.
- Les citations sous forme d'URL brutes ou de noms de domaine.
- Faire croire à une IA connectée : chaque écran rappelle que c'est une démonstration, et les
  sources fictives portent la mention « Exemple ».
- Animer ce qui revient cent fois par jour (navigation, ouverture du menu) ; on n'anime que ce
  qui informe (génération, apparition d'un message, panneau de sources).
- Une colonne de réponse trop large (> 75 caractères) : la lecture d'un texte scientifique
  devient pénible.
