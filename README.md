# Stations autour de moi

L’application aide à repérer les stations de métro,
de RER et de Transilien desservies par la RATP ou la SNCF autour de sa position
en Île-de-France.

## Utiliser l’application

- **Carte.** Le point bleu indique la position du téléphone. Les stations dans un rayon de
  **2 km à vol d’oiseau** s’actualisent à mesure que l’utilisateur se déplace. Un déplacement
  manuel met le suivi de la caméra en pause. Le bouton **Me recentrer** le réactive.
- **Fiche station.** Un appui sur un marqueur ouvre la fiche avec la distance calculée à
  l’ouverture, les lignes, leurs pictogrammes et leurs opérateurs. Les autres stations du même
  pôle d’échange sont accessibles depuis la fiche.
- **En cas d’indisponibilité.** Sans position, le catalogue reste consultable sur la carte et
  la fiche signale que la distance est indisponible. Si le fond détaillé échoue, un plan
  simplifié conserve les marqueurs et l’accès aux fiches. Le bouton **Réessayer** relance
  le chargement du fond.

La localisation est utilisée lorsque la carte est au premier plan. Le fond détaillé est chargé
par MapLibre Compose. Les stations, les lignes et les pictogrammes sont fournis avec
l’application. Aucune clé API n’est nécessaire.
[Fonds de carte OpenFreeMap](https://openfreemap.org/)

## Architecture

Le projet utilise **Kotlin** et **Jetpack Compose**. Chaque écran dispose de son `ViewModel`
et expose son `UiState` via un `StateFlow`.

| Écran | ViewModel et état | Responsabilités |
| --- | --- | --- |
| [Carte](app/src/main/java/com/fadi/stations_autour_de_moi/StationsMap.kt) | [`MapViewModel` et `MapUiState`](app/src/main/java/com/fadi/stations_autour_de_moi/MapViewModel.kt) | Charger le catalogue, exposer les états de chargement, d’erreur et de liste vide, puis recalculer les stations visibles lorsque la position change. |
| [Fiche station](app/src/main/java/com/fadi/stations_autour_de_moi/StationDetails.kt) | [`StationDetailsViewModel` et `StationDetailsUiState`](app/src/main/java/com/fadi/stations_autour_de_moi/StationDetailsViewModel.kt) | Présenter la station sélectionnée, calculer sa distance et conserver l’historique des fiches de correspondance. |

[MainActivity](app/src/main/java/com/fadi/stations_autour_de_moi/MainActivity.kt) relie les
deux écrans. [MapLocation](app/src/main/java/com/fadi/stations_autour_de_moi/MapLocation.kt)
gère l’autorisation et les mises à jour de la position. Le
[catalogue](app/src/main/java/com/fadi/stations_autour_de_moi/StationCatalog.kt)
lit la base SQLite embarquée. Le
[calcul de proximité](app/src/main/java/com/fadi/stations_autour_de_moi/StationDistances.kt)
est partagé par la carte et la fiche.

## Données et pictogrammes

La [base SQLite embarquée](app/src/main/assets/stations.sqlite3) contient **715 stations et
30 lignes**. Les quais d’une même zone de correspondance sont regroupés sous un marqueur.
Le lien entre les zones d’un même pôle est conservé pour naviguer entre leurs fiches.

Le catalogue dérive de trois jeux de données d’Île-de-France Mobilités.

- [Arrêts et lignes associées](https://data.iledefrance-mobilites.fr/explore/dataset/arrets-lignes/)
  et [Référentiel des lignes](https://data.iledefrance-mobilites.fr/explore/dataset/referentiel-des-lignes/),
  sous [licence ODbL](https://opendatacommons.org/licenses/odbl/1-0/).
- [Référentiel des arrêts – Relations](https://prim.iledefrance-mobilites.fr/fr/jeux-de-donnees/relations),
  sous [Licence Ouverte v2.0](https://www.etalab.gouv.fr/licence-ouverte-open-licence/).

Les indices de ligne d’Île-de-France Mobilités proviennent des archives Wikimedia Commons
et sont convertis en ressources vectorielles Android. Si un pictogramme manque, la fiche
affiche le numéro ou la lettre aux couleurs du Référentiel des lignes.
[Métro](https://commons.wikimedia.org/wiki/Category:Paris_Metro_icons) ·
[RER](https://commons.wikimedia.org/wiki/Category:Paris_RER_icons) ·
[Transilien](https://commons.wikimedia.org/wiki/Category:Paris_Transilien_signs)

## Tests et démonstration

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
```

La deuxième commande nécessite un émulateur ou un téléphone connecté. Les tests unitaires
couvrent les deux `ViewModel`, le calcul des distances et le seuil de 2 km. Les tests Android
vérifient le rendu du pictogramme officiel et du badge de secours.

## Trois propositions de l’IA corrigées ou refusées

| Proposition initiale de l’IA | Décision prise et raison |
| --- | --- |
| Prendre une liste triée par distance comme écran d’accueil. | Après clarification du besoin, la carte est devenue l’écran d’accueil. En marchant, l’utilisateur peut voir son point bouger et situer les stations autour de lui. |
| Afficher une seule fiche pour une correspondance métro–RER. | L’analyse du fichier `relations.json` a conduit à garder une fiche par zone et à relier les fiches du même pôle. À Roissy, les terminaux 2 et 3 gardent ainsi chacun leur marqueur et leur distance. |
| Récupérer les pictogrammes par l’API officielle PRIM à partir des identifiants de ligne. | La récupération via PRIM a été remplacée par les versions archivées sur Wikimedia Commons. Les 30 pictogrammes sont embarqués et affichés hors connexion. Un badge aux couleurs du référentiel permet de gérer les pictogrammes manquants. |

L’IA a également aidé à écrire le script Python qui fusionne les trois exports et génère
le catalogue local. Ainsi qu'aider à écrire ce ReadMe.
