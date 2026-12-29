/**
 * Everything the app says about Griote lives here, so a URL or a name changes in one place.
 * Facts come from griote-project.org.
 */
export const GRIOTE_PROJECT = {
  name: "Griote Project",
  url: "https://griote-project.org",
  host: "griote-project.org",
  pages: {
    about: "https://griote-project.org/a-propos",
    theses: "https://griote-project.org/depots",
    join: "https://griote-project.org/inscription",
  },
  fields: [
    "intelligence artificielle",
    "cybersécurité",
    "génie logiciel",
    "science des données",
    "réseaux et télécommunications",
    "systèmes embarqués et IoT",
    "web et mobile",
  ],
} as const

export const GRIOTE_AI = {
  name: "Griote AI",
  tagline: "L'assistant de recherche de Griote Project",
  description:
    "Griote AI aidera les étudiants et les chercheurs en technologies à formuler une problématique, choisir une méthode et explorer les mémoires publiés sur Griote Project.",
  status: "En développement",
} as const
