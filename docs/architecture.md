# Griote AI — Architecture

Ce document décrit comment le frontend est découpé, pourquoi, et ce qu'il faudra changer le jour
où le backend de Griote AI sera prêt. En résumé : **deux fichiers d'adaptateurs et une ligne dans
la racine de composition**. Aucun écran ne bouge.

## Aujourd'hui

Quelle que soit la question posée, Griote AI répond par une **annonce unique** : ce qu'est
Griote Project, son but, où il est hébergé (griote-project.org), ce que sera Griote AI et qu'il
arrive bientôt. La réponse est diffusée mot à mot, comme le ferait un modèle. L'interface ne
prétend jamais qu'un modèle est connecté : un badge et une mention sous la zone de saisie le
disent, et l'annonce elle-même le dit.

Les conversations sont gardées dans le navigateur (`localStorage`), sur l'appareil.

## Les couches

```
src/
├── config/          Faits sur Griote (nom, URL, pages, domaines) : une seule source
├── core/            Domaine pur : types, règles, contrats. Ni React, ni navigateur, ni réseau
│   ├── conversation/   Entités, réducteur, port ConversationRepository
│   └── assistant/      Port AssistantGateway, streamReply (événements → actions)
├── infrastructure/  Adaptateurs : les implémentations concrètes des ports
│   ├── assistant/      AnnouncementGateway (la réponse unique d'aujourd'hui)
│   └── storage/        Dépôts localStorage et mémoire
├── services/        Racine de composition : choisit les adaptateurs, les injecte
├── features/        Écrans et logique d'interface, par fonctionnalité
│   ├── conversations/  Provider : état + actions (start, send, stop, remove)
│   ├── chat/           Accueil, zone de saisie, suggestions
│   ├── conversation/   Fil, messages, liens, actions
│   └── history/        Historique groupé par date
├── components/      Briques partagées : ui (shadcn), brand, layout
└── app/             Routes Next.js, aussi fines que possible
```

Les dépendances vont **dans un seul sens** :

```
app → features → services → infrastructure → core
                    └──────────────────────→ core
```

`core` n'importe rien d'autre que lui-même. `features` ne connaît que les **interfaces** de `core`
et le contexte de `services`, jamais un adaptateur précis.

## Les deux ports

Toute l'application tient sur deux contrats, dans `src/core` :

```ts
// core/assistant/assistant-gateway.ts
interface AssistantGateway {
  reply(request: AssistantRequest, signal: AbortSignal): AsyncIterable<AssistantEvent>
}
type AssistantEvent =
  | { type: "text-delta"; text: string }        // un morceau de réponse, en Markdown
  | { type: "links"; links: RelatedLink[] }     // liens proposés sous la réponse
  | { type: "done" }

// core/conversation/conversation-repository.ts
interface ConversationRepository {
  load(): Promise<Conversation[]>
  save(conversations: readonly Conversation[]): Promise<void>
}
```

`streamReply` (dans `core/assistant`) transforme les événements de **n'importe quel**
`AssistantGateway` en actions du réducteur, et gère l'arrêt (`stopped`) et l'erreur (`failed`).
Le réducteur (`core/conversation/conversation-state.ts`) est la seule façon de modifier l'état ;
ses actions sont des données simples, qu'on peut journaliser, rejouer ou envoyer à un serveur.

## Les principes SOLID, concrètement

| Principe | Où on le voit |
| --- | --- |
| **Responsabilité unique** | Le contenu de l'annonce (`announcement-content.ts`), sa diffusion (`announcement-gateway.ts`) et le découpage du texte (`text-stream.ts`) sont trois fichiers. Le provider orchestre ; il ne sait ni écrire une réponse ni la stocker. |
| **Ouvert / fermé** | Un nouvel assistant ou un nouveau stockage s'ajoute comme un nouvel adaptateur, sans toucher au domaine ni aux écrans. Un nouveau type d'événement (sources, étapes…) s'ajoute à l'union `AssistantEvent` et à un `case` de `streamReply`. |
| **Substitution de Liskov** | Les dépôts localStorage et mémoire sont interchangeables : les écrans ne voient pas la différence. Les tests remplacent la passerelle par un faux sans rien changer d'autre. |
| **Ségrégation des interfaces** | Deux ports étroits plutôt qu'un « service API » global. Côté React, l'état et les actions sont deux contextes séparés : un bouton qui n'envoie que des actions ne se redessine pas à chaque mot diffusé. |
| **Inversion des dépendances** | Les écrans dépendent des interfaces de `core`. Le choix des implémentations est fait à un seul endroit, `services/services.ts`, et injecté par `ServicesProvider`. Les ids et l'heure sont injectés aussi (`DomainContext`), ce qui rend le domaine déterministe en test. |

## Brancher le vrai backend

1. **Écrire la passerelle.** Un fichier `infrastructure/assistant/http-assistant-gateway.ts` qui
   implémente `AssistantGateway`, par exemple en lisant un flux SSE :

   ```ts
   export function createHttpAssistantGateway(baseUrl: string): AssistantGateway {
     return {
       async *reply(request, signal) {
         const response = await fetch(`${baseUrl}/chat`, {
           method: "POST",
           headers: { "Content-Type": "application/json" },
           body: JSON.stringify(request),
           signal,
         })
         if (!response.ok || !response.body) throw new Error(`HTTP ${response.status}`)
         for await (const event of parseServerSentEvents(response.body)) yield event
       },
     }
   }
   ```

   Le serveur n'a qu'à émettre les mêmes trois événements. Le passage au vrai modèle se teste
   avec les tests existants de `streamReply`.
2. **Écrire le dépôt**, si l'historique doit suivre l'utilisateur d'un appareil à l'autre :
   `infrastructure/storage/http-conversation-repository.ts`, qui implémente `load` et `save`
   sur l'API de Griote. Le dépôt localStorage peut rester en cache local.
3. **Changer la racine de composition**, `services/services.ts` :

   ```ts
   assistant: createHttpAssistantGateway(process.env.NEXT_PUBLIC_GRIOTE_AI_URL!),
   ```

4. **Retirer les mentions de démo** : `DemoNotice`, le badge de l'accueil, le statut dans la
   barre latérale (ces deux derniers lisent `GRIOTE_AI.status` dans `config/site.ts`).

Les sources citées, les étapes de recherche ou les pièces jointes viendront plus tard comme de
nouveaux événements (`sources`, `step`…) et de nouveaux composants dans `features/conversation`,
sans réécrire ce qui existe.

## Pourquoi ça tient la charge

- **Le rendu suit les mots, pas la conversation entière.** Pendant la diffusion, seule la
  réponse en cours change de référence ; les autres messages et conversations gardent les
  leurs. Le rendu Markdown et les lignes de l'historique sont mémoïsés, donc ne se recalculent
  pas à chaque mot.
- **On n'écrit pas dans le stockage à chaque mot.** La sauvegarde attend la fin de la réponse.
- **Un `AbortController` par conversation** : arrêter, supprimer ou quitter la page coupe le
  flux proprement, côté client comme côté serveur (le `signal` est transmis à `fetch`).
- **Le stockage est versionné** (`{ version: 1, conversations }`) et borné (50 conversations).
  Une donnée abîmée ou d'un autre format est ignorée, jamais une erreur.
- **Les routes sont statiques ou en prérendu partiel** (`cacheComponents`). Une conversation
  se lit côté client ; quand elle viendra du serveur, la page `/c/[id]` pourra la charger dans
  son composant asynchrone sans changer `ConversationView`.
- **Chaque fonctionnalité est un dossier.** Ajouter « Bibliothèque » ou « Découvrir » demain,
  c'est un dossier dans `features/` et une route dans `app/`.

## Tests

`pnpm test` (Vitest) couvre ce qui ne s'affiche pas : le réducteur, `streamReply` (fin normale,
arrêt, erreur), la passerelle d'annonce, le dépôt localStorage (données abîmées, quota plein),
le regroupement de l'historique, l'échappement Markdown et le texte copié. L'interface est
vérifiée dans un vrai navigateur par `pnpm visual-check` (voir le README).
