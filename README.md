# Colliers de perles (kevperle)

Casse-tête de tri dans l'atelier d'Awa, la pintade perlière. Des perles mêlées sont enfilées sur des
fils plantés dans une barre de bois. On touche un fil : sa perle du bout se lève ; on touche un autre
fil : elle s'y pose, sur une perle de sa sorte ou sur un fil vide. Un fil qui porte toutes les perles
d'une sorte devient un collier fini, et son fermoir doré se referme. Le niveau est gagné quand chaque
sorte a son collier.

« Colliers de perles » est un nom de travail : le nom public et l'icône restent à choisir.

**Android** : [télécharger la dernière version](https://github.com/YANKAMKEVIN/kevperle/releases/latest/download/kevperle.apk)

## Le parti pris

Le genre est dominé par des jeux bien faits mais plombés par la publicité. Celui-ci est aussi soigné
et plus juste :

- aucune publicité imposée, pas de vies, pas d'attente, pas de compte, pas de connexion ;
- annuler, l'indice et recommencer sont gratuits et sans limite ;
- une impasse est signalée dès qu'elle se crée, et l'indice explique pourquoi il conseille cette perle ;
- un geste refusé dit toujours pourquoi (fil plein, autre sorte, collier fini, fermoir) ;
- un échec s'annule d'un toucher ;
- la couleur n'est jamais seule : chaque sorte de perle a sa couleur ET sa forme (ronde, losange,
  carrée, triangle, goutte, six pans, fleur), et la palette est vérifiée pour les trois daltonismes.

Contenu : 60 niveaux en 6 mondes (les 4 premiers, faits main, apprennent les règles par l'action ; le
premier se gagne en un geste, le quatrième est un piège), des niveaux sans fin ensuite, un coffre et
un collier dans l'écrin toutes les 10 victoires, des nouveautés annoncées à l'avance (fils de longueurs
différentes au niveau 11, perles cachées au 21, fils à fermoir au 31), et un collier du jour, le même
pour tous, qui fait grandir une série.

Les niveaux 5 à 60 sont générés puis figés : `outils/ChoisirGraines` (test JVM à lancer à la main
avec `CHOISIR_GRAINES=1`) a choisi pour chacun une graine dont la solution du solveur tombe dans la
courbe de difficulté voulue, et les tests vérifient qu'ils restent tous gagnables.

## Architecture

Kotlin Multiplatform et Compose Multiplatform : une seule base de code pour Android et iOS.

| Module | Rôle |
| --- | --- |
| `kit:core` | Socle réutilisable, Kotlin pur : hasard reproductible, sauvegarde versionnée, pile d'écrans |
| `kit:ui` | Socle réutilisable, Compose : vibrations, sons, stockage, retour, veille |
| `core` | Le jeu en Kotlin pur : règles, solveur, générateur, campagne, sauvegarde, scène animée, déroulé d'une partie |
| `composeApp` | Le jeu à l'écran : ViewModels, navigation, interface Compose partagée |
| `androidApp` | Coquille Android |
| `iosApp` | Coquille iOS (projet Xcode généré par XcodeGen) |

Les règles ne connaissent ni l'écran ni l'horloge. Le solveur (A* pondéré sur un plateau compact,
fils vides symétriques regroupés) sert trois fois : vérifier les niveaux, prouver une impasse (la
recherche épuise toutes les positions), et donner l'indice, qui dit pourquoi le coup est bon. La scène (`core/scene`) est une frise chronologique
en Kotlin pur que l'écran lit à chaque image : le plateau ne redessine que pendant une animation.
Tous les niveaux sont vérifiés gagnables par le solveur dans les tests.

## Commandes

```bash
./gradlew ktlintCheck detekt                       # style et analyse
./gradlew :kit:core:jvmTest :core:jvmTest          # moteur (règles, solveur, campagne, sauvegarde, scène)
./gradlew :core:koverVerify                        # couverture du moteur (90 % au moins)
./gradlew :composeApp:desktopTest                  # présentation, palette, parcours d'interface complet
./gradlew :composeApp:run                          # le jeu dans une fenêtre de bureau
./gradlew :androidApp:assembleDebug                # APK de développement
python3 outils/sons.py                             # régénère la banque de sons (synthèse, déterministe)
python3 outils/icone.py                            # régénère icônes et écrans de démarrage
```

Sans SDK Android, seuls `kit:core` et `core` sont inclus : ils se compilent et se testent partout.

## Qualité

La CI bloque sur : ktlint, detekt, tests du moteur avec couverture, tests de présentation, parcours
d'interface complet sur bureau, APK signé et contrôlé (paquet, version, aucune permission réseau),
parcours instrumenté sur émulateur Android avec captures, puis compilation et démarrage sur simulateur
iPhone. Les contrôles d'ergonomie sont automatisés : un seul écran avant de jouer, premier geste en
moins de dix secondes, bouton principal sous le pouce, cibles d'au moins 44 dp, contraste des textes,
simulation des daltonismes.

La version est dans le fichier `VERSION`. Pour signer l'APK avec la clé de Kevin, ajouter les secrets
`ANDROID_KEYSTORE_BASE64` et `ANDROID_KEYSTORE_PASSWORD` au dépôt ; sans eux, l'APK est signé avec une
clé de debug.

## Crédits

Polices Fredoka et Nunito (SIL Open Font License). Sons, musique, icône et illustrations créés pour
le jeu, par synthèse et dessin en code.
