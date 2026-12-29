---
title: [Démo] Détection de fraude au mobile money par apprentissage automatique
authors: Corpus de démonstration Griote AI
discipline: Informatique
license: CC-BY-4.0
status: PUBLISHED
---
# Avertissement

Travail fictif rédigé pour tester Griote AI. Il ne rapporte aucune expérience réelle.

# Introduction

Les services de mobile money permettent d'envoyer et de recevoir de l'argent depuis un téléphone simple. Leur croissance rapide en Afrique de l'Ouest et centrale s'accompagne de fraudes : usurpation de compte après échange de carte SIM, faux agents, transactions fractionnées pour rester sous les seuils de contrôle. Ce travail étudie comment détecter ces fraudes à partir des seuls journaux de transactions.

# Données et variables

Le jeu de données décrit est composé de transactions anonymisées : montant, heure, type d'opération, ancienneté du compte, nombre de destinataires distincts sur vingt-quatre heures, et changement récent de carte SIM. Les fraudes représentent moins d'un pour cent des transactions, ce qui rend le problème fortement déséquilibré.

# Méthode

Trois familles de modèles sont comparées : une régression logistique, une forêt aléatoire et un modèle de gradient boosting. Le déséquilibre est traité par pondération des classes plutôt que par sur-échantillonnage, afin de ne pas créer de transactions artificielles. Les modèles sont évalués par l'aire sous la courbe précision-rappel, plus informative que l'exactitude lorsque la classe positive est rare.

# Résultats

Le gradient boosting obtient la meilleure aire sous la courbe précision-rappel. La variable la plus discriminante est le changement de carte SIM dans les quarante-huit heures précédant une transaction importante, suivie du nombre de destinataires distincts. La régression logistique reste utile comme référence interprétable pour les équipes de conformité.

# Limites

Les fraudeurs adaptent leurs pratiques : un modèle entraîné sur une période se dégrade sur la suivante. Le travail recommande un réentraînement mensuel et une surveillance de la dérive des données.
