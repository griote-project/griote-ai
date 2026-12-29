---
title: [Démo] Reconnaissance des maladies du manioc sur smartphone par réseaux convolutifs
authors: Corpus de démonstration Griote AI
discipline: Informatique
license: CC-BY-4.0
status: PUBLISHED
---
# Avertissement

Travail fictif rédigé pour tester Griote AI. Il ne rapporte aucune expérience réelle.

# Contexte

Le manioc nourrit des centaines de millions de personnes. La mosaïque et la striure brune réduisent fortement les récoltes, et leur diagnostic précoce demande un agronome que les petits exploitants voient rarement. L'objectif est un diagnostic à partir d'une photo de feuille, sur un smartphone d'entrée de gamme, sans connexion internet.

# Méthode

Un réseau de neurones convolutif léger de type MobileNet est préentraîné sur des images générales puis affiné sur des photos de feuilles de manioc prises au champ. L'apprentissage par transfert compense le faible nombre d'images annotées. Le modèle est ensuite quantifié en entiers sur huit bits pour tenir en mémoire et répondre en moins d'une seconde.

# Résultats

La quantification réduit la taille du modèle d'environ quatre fois avec une perte de précision faible. Les erreurs les plus fréquentes viennent des photos floues ou prises à contre-jour ; une consigne de prise de vue affichée dans l'application les réduit.

# Discussion

Le diagnostic hors ligne est la condition de l'adoption en zone rurale. Le travail souligne aussi qu'un modèle entraîné dans une région doit être validé dans une autre, car les variétés et les conditions d'éclairage diffèrent.
