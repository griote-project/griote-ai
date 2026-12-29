---
title: [Démo] Traduction automatique pour les langues africaines peu dotées
authors: Corpus de démonstration Griote AI
discipline: Informatique
license: CC-BY-4.0
status: PUBLISHED
---
# Avertissement

Travail fictif rédigé pour tester Griote AI. Il ne rapporte aucune expérience réelle.

# Problème

La plupart des langues africaines disposent de très peu de textes parallèles, ce qui limite la traduction automatique neuronale. Ce travail examine la traduction entre le français et deux langues peu dotées, en comparant plusieurs stratégies d'augmentation de données.

# Méthode

Un modèle multilingue préentraîné est affiné sur un petit corpus parallèle. Trois techniques sont comparées : la rétrotraduction de textes monolingues, l'apprentissage multilingue conjoint avec des langues apparentées, et la segmentation en sous-mots adaptée à la morphologie agglutinante. L'évaluation combine le score chrF, plus robuste que BLEU pour les langues à morphologie riche, et une évaluation humaine par des locuteurs natifs.

# Résultats

La rétrotraduction apporte le gain le plus net. L'apprentissage conjoint avec des langues apparentées aide surtout lorsque le corpus parallèle est très petit. Les évaluateurs humains signalent des erreurs de registre et de tons que les métriques automatiques ne voient pas.

# Recommandations

Constituer des corpus avec les communautés de locuteurs, publier les données sous licence ouverte, et toujours compléter les métriques automatiques par une évaluation humaine.
