export interface Suggestion {
  field: string
  prompt: string
}

/** Starting points shown on the welcome screen: technology research, as on Griote Project. */
export const SUGGESTIONS: readonly Suggestion[] = [
  { field: "Intelligence artificielle", prompt: "Comment formuler une problématique sur la détection de fraude au mobile money ?" },
  { field: "Génie logiciel", prompt: "Quelle méthode pour évaluer une application mobile utilisée hors connexion ?" },
  { field: "Cybersécurité", prompt: "Quels mémoires africains existent sur la sécurité des PME ?" },
  { field: "Systèmes embarqués et IoT", prompt: "Comment structurer un mémoire de master sur l'irrigation connectée ?" },
]
