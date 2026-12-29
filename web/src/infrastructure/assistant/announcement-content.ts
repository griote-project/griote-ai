import { GRIOTE_AI, GRIOTE_PROJECT } from "@/config/site"
import type { RelatedLink } from "@/core/conversation/conversation"

const QUOTE_LENGTH = 120

/** The question is shown back inside Markdown: escape it so it cannot add links or formatting. */
export function escapeMarkdown(text: string): string {
  return text.replace(/[\\`*_{}[\]()#+\-.!|>~<]/g, (character) => `\\${character}`)
}

function quote(question: string): string {
  const clean = question.replace(/\s+/g, " ").trim()
  const short = clean.length > QUOTE_LENGTH ? `${clean.slice(0, QUOTE_LENGTH - 1).trimEnd()}…` : clean
  return escapeMarkdown(short)
}

/** The one answer of this preview: who Griote is, where it lives, and what Griote AI will be. */
export function buildAnnouncement(question: string): string {
  const asked = question.trim() ? `à « ${quote(question)} »` : "à votre question"
  const fields = GRIOTE_PROJECT.fields.join(", ")

  return `Merci pour votre question. ${GRIOTE_AI.name} est **en cours de développement** : il ne sait pas encore répondre ${asked}, mais il arrive bientôt. En attendant, voici le projet dont il fait partie.

## ${GRIOTE_PROJECT.name}

${GRIOTE_PROJECT.name} valorise la **recherche africaine en technologies**. Trop de mémoires soutenus sur le continent restent sur une étagère de faculté, sans être lus au-delà du jury : la plateforme leur donne une archive durable et des lecteurs.

- **Des mémoires vérifiés.** Les membres déposent leur mémoire de master ; l'équipe vérifie à la main l'identité, l'inscription et l'authenticité du travail avant de le publier.
- **Ouverts à la lecture.** Le résumé est accessible à tous, le texte intégral aux membres.
- **Des auteurs reconnus.** Dès son premier travail accepté, un membre devient auteur vérifié, avec une page publique.
- **La technologie, dans toute sa diversité** : ${fields}.

La plateforme est en ligne sur **[${GRIOTE_PROJECT.host}](${GRIOTE_PROJECT.url})**.

## ${GRIOTE_AI.name}

${GRIOTE_AI.name} sera l'assistant de recherche de ${GRIOTE_PROJECT.name}, construit à partir des travaux déposés sur la plateforme. Il aidera les étudiants et les chercheurs en technologies à :

1. formuler et préciser une problématique de recherche ;
2. comprendre une méthode et justifier leur démarche ;
3. explorer les mémoires publiés sur Griote, en citant ses sources ;
4. découvrir ce qui a déjà été fait sur le continent, sur leur sujet.

> Le griot transmettait la mémoire par la parole. ${GRIOTE_AI.name} la transmettra aussi par les outils.

## En attendant

Parcourez les mémoires déjà publiés, ou déposez le vôtre : c'est lui qui nourrira demain les réponses de ${GRIOTE_AI.name}.`
}

export const ANNOUNCEMENT_LINKS: readonly RelatedLink[] = [
  { label: "Parcourir les mémoires", description: "Les travaux publiés, par domaine", href: GRIOTE_PROJECT.pages.theses },
  { label: "Découvrir le projet", description: "La mission de Griote Project", href: GRIOTE_PROJECT.pages.about },
  { label: "Rejoindre Griote", description: "Créer un compte et déposer", href: GRIOTE_PROJECT.pages.join },
]
