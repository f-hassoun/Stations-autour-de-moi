# Stations-autour-de-moi

## Catalogue des stations

La [base SQLite embarquée](app/src/main/assets/stations.sqlite3) contient les stations de métro,
de RER et de Transilien desservies par la RATP ou la SNCF en Île-de-France.
L’application lit les stations et les lignes depuis cette base locale.

Le catalogue est dérivé de trois jeux de données d’Île-de-France Mobilités, catalogue créé à l'aide d'un script python généré par IA faisant la fusion des trois jeux de données.

- [Arrêts et lignes associées](https://data.iledefrance-mobilites.fr/explore/dataset/arrets-lignes/) et
  [Référentiel des lignes](https://data.iledefrance-mobilites.fr/explore/dataset/referentiel-des-lignes/),
  sous [licence ODbL](https://opendatacommons.org/licenses/odbl/1-0/).
- [Référentiel des arrêts – Relations](https://prim.iledefrance-mobilites.fr/fr/jeux-de-donnees/relations),
  sous [Licence Ouverte v2.0](https://www.etalab.gouv.fr/licence-ouverte-open-licence/).