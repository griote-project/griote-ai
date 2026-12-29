# Contrat attendu de Griote Platform

Ce que Griote AI appelle sur Griote Platform, et ce qu'il en attend (dossier, section 11 ;
décision D-30). La plateforme n'expose pas encore cette API : ce document est la proposition à
valider avec son équipe. Côté Griote AI, il est appliqué par `GriotePlatformConnector` (appels)
et `PlatformWebhookController` (webhooks).

## Authentification

| Sens | Moyen |
| --- | --- |
| Griote AI → plateforme | `Authorization: Bearer <GRIOTE_PLATFORM_TOKEN>`, un jeton de service réservé à Griote AI, en lecture seule |
| Utilisateur → Griote AI | Le JWT HS256 de la plateforme (`POST /api/auth/login`), vérifié avec le même secret (`JWT_SECRET` côté plateforme, `GRIOTE_JWT_SECRET` ici). `sub` est l'identifiant du compte ; c'est le `subject` des contrôles d'accès |
| Plateforme → Griote AI (webhooks) | Signature HMAC-SHA256, secret partagé `GRIOTE_WEBHOOK_SECRET` (au moins 32 octets) |

Les identifiants (`id` de travail et de fichier) suivent `[A-Za-z0-9_-]{1,64}`. Griote AI les
préfixe par `griote:` en interne. Les dates sont en ISO-8601 UTC.

## 1. Lister les changements

`GET /v1/works?updatedSince=2026-12-01T00:00:00Z&cursor=<opaque>`

```json
{
  "items": [
    { "id": "w_42", "change": "UPDATED", "occurredAt": "2026-12-20T10:15:00Z" },
    { "id": "w_17", "change": "DELETED", "occurredAt": "2026-12-21T08:00:00Z" }
  ],
  "nextCursor": "eyJvZmZzZXQiOjEwMH0"
}
```

- `change` vaut `UPDATED`, `DELETED` ou `ACCESS_CHANGED`.
- Les éléments sont triés par `occurredAt` croissant.
- `nextCursor` vaut `null` sur la dernière page.
- `updatedSince` est absent lors de la première synchronisation : la plateforme renvoie alors tout.

## 2. Lire un travail

`GET /v1/works/{id}` renvoie `404` ou `410` si le travail n'existe plus.

```json
{
  "id": "w_42",
  "title": "Détection d'intrusion par apprentissage fédéré",
  "authors": ["A. Nguema", "B. Fotso"],
  "discipline": "Informatique",
  "license": "CC-BY-4.0",
  "status": "PUBLISHED",
  "url": "https://griote-project.org/works/w_42",
  "files": [{ "id": "main", "mediaType": "application/pdf" }],
  "updatedAt": "2026-12-20T10:15:00Z"
}
```

Seul un travail `PUBLISHED` est indexé. Un brouillon, un travail en relecture ou retiré est
retiré de l'index s'il y était.

## 3. Télécharger un fichier

`GET /v1/works/{id}/files/{fileId}` renvoie les octets du fichier.

- Le type de média est celui annoncé dans `files`. Formats lus aujourd'hui : `application/pdf`
  (avec couche texte) et `text/markdown`.
- La réponse est lue au fil de l'eau et coupée au-delà de 50 Mo
  (`griote.knowledge.ingestion.max-file-bytes`).

## 4. Contrôler l'accès

`POST /v1/access/check`

```json
{ "subject": "1234", "workIds": ["w_42", "w_17", "w_8"] }
```

```json
{ "allowed": ["w_42", "w_8"] }
```

- Une seule requête par réponse, pour tous les travaux candidats.
- Griote AI garde chaque décision 60 s dans Valkey (`griote.integration.platform.access-cache-ttl`).
- Un webhook `work.access_changed` périme toutes les décisions sur ce travail.
- Un identifiant absent de `allowed` est refusé.
- Une erreur ou un délai dépassé refuse tout : la réponse est rendue sans sources.

## Webhooks

La plateforme les envoie à `POST /api/v1/webhooks/platform`.

```http
X-Griote-Timestamp: 1767002400
X-Griote-Signature: sha256=5f2c…
Content-Type: application/json

{ "type": "work.updated", "workId": "w_42", "occurredAt": "2026-12-29T10:00:00Z" }
```

- `type` vaut `work.updated`, `work.deleted` ou `work.access_changed`.
- La signature est `hex(HMAC-SHA256(secret, timestamp + "." + corps brut))`. L'horodatage est en
  secondes Unix.
- Un horodatage à plus de 5 minutes de l'horloge de Griote AI est refusé, ce qui empêche le rejeu.

| Réponse | Sens |
| --- | --- |
| `202` | Accepté : le changement est en file, appliqué en quelques secondes |
| `400` | Corps illisible, type inconnu ou identifiant invalide : ne pas renvoyer |
| `401` | Signature absente, fausse ou expirée |
| `503` | Aucun secret configuré côté Griote AI |

Les webhooks raccourcissent le délai, ils ne remplacent pas la liste des changements : une
synchronisation par `updatedSince` rattrape ce qu'un webhook perdu a manqué.

## À faire côté plateforme

1. Émettre un jeton de service pour Griote AI et partager `JWT_SECRET` (ou passer à un jeton
   asymétrique, RS256 avec JWKS, ce que Griote AI pourra vérifier sans secret partagé).
2. Exposer les quatre routes ci-dessus sous `/v1`.
3. Émettre les trois webhooks signés à chaque publication, retrait ou changement de droits.
