# Itadaki いただき

POC d'application de nutrition et d'aide à la prise d'habitudes alimentaires saines — projet Spring AI, EPITA ING3, équipe **babyfoot**.

À partir de la photo d'une assiette, l'application nomme le plat, liste les ingrédients visibles, estime les glucides, lipides et protéines, et calcule les calories. L'utilisateur peut signaler une erreur et guider une nouvelle analyse, corriger lui-même les valeurs, consulter l'historique de ses repas et suivre l'évolution de sa consommation.

![Documentation Swagger de l'API](docs/screenshots/swagger.png)

## Fonctionnalités

| Besoin du sujet | Ce que fait Itadaki |
|---|---|
| Téléverser une photo et laisser l'application deviner le contenu et les calories | `POST /api/meals` : le modèle de vision (Mistral via Spring AI) renvoie le nom du plat, les ingrédients avec leur poids estimé et les macronutriments ; l'application en déduit les calories. |
| Signaler une analyse incorrecte et donner des indications pour une deuxième analyse | `POST /api/meals/{id}/reanalysis` : la photo, l'analyse précédente et l'indication (« ce n'est pas du poulet mais du tofu ») sont renvoyées au modèle. |
| Corriger l'estimation | `POST /api/meals/{id}/corrections` : l'utilisateur saisit lui-même le nom et les macronutriments, les calories sont recalculées. |
| Consulter l'historique des photos, des calories et des analyses | `GET /api/meals` (paginé) et `GET /api/meals/{id}` : chaque repas garde **toutes** ses analyses (IA, nouvelle analyse IA, correction), la plus récente étant l'analyse actuelle. |
| Voir l'évolution de sa consommation | `GET /api/stats/daily` : calories et macronutriments par jour, jours sans repas inclus ; affichés en graphique sur 7 ou 30 jours. |
| Aider à prendre des habitudes saines (ajout) | `GET /api/stats/summary` : résumé en haut de la page — calories du jour, moyenne par jour, origine des calories comparée aux repères de l'ANSES, plat le plus fréquent de la semaine. |
| Se fixer un objectif (ajout) | `PUT /api/preferences` : objectif de calories par jour, propre à chaque navigateur et gardé dans sa session HTTP (Spring Session JDBC) ; affiché en barre de progression dans le résumé et en ligne sur le graphique. |

L'interface web (`http://localhost:8080`) est une page unique qui consomme la même API REST que Swagger.

## Démarrage

Prérequis : JDK 25 ou plus récent (ou Docker), une clé d'API [Mistral](https://console.mistral.ai/).

```bash
cp .env.example .env          # puis renseigner MISTRAL_API_KEY dans .env
./mvnw spring-boot:run
```

Ou avec Docker, sans JDK :

```bash
cp .env.example .env          # puis renseigner MISTRAL_API_KEY dans .env
docker compose up --build
```

| URL | |
|---|---|
| http://localhost:8080 | Application |
| http://localhost:8080/swagger-ui.html | Documentation interactive de l'API (Swagger UI) |
| http://localhost:8080/v3/api-docs | Spécification OpenAPI (JSON) — copie YAML dans [`docs/openapi.yaml`](docs/openapi.yaml) |
| http://localhost:8080/h2-console | Console H2 — JDBC URL `jdbc:h2:file:./data/itadaki`, utilisateur `sa`, mot de passe vide. Les sessions sont dans `SPRING_SESSION` et `SPRING_SESSION_ATTRIBUTES` |

### Configuration

| Variable (`.env` ou environnement) | Rôle | Défaut |
|---|---|---|
| `MISTRAL_API_KEY` | Clé d'API Mistral | obligatoire |
| `MISTRAL_MODEL` | Modèle Mistral, qui doit accepter les images | `mistral-medium-latest` |
| `ITADAKI_PORT` | Docker uniquement : port de l'application sur la machine | `8080` |

`.env` est lu par Spring Boot (`spring.config.import`) depuis le répertoire de lancement et n'est pas versionné. La base H2 est stockée dans `./data/` (non versionné) : l'historique survit aux redémarrages, comme les sessions HTTP (cookie `SESSION`, valable 30 jours).

### Docker

- **Image** ([`Dockerfile`](Dockerfile)) en deux étapes : compilation avec le Maven Wrapper (JDK 25), puis une image avec le seul JRE 25, lancée par un utilisateur non root. Les tests ne sont pas rejoués à la construction (`./mvnw test`).
- **Clé d'API** : [`compose.yaml`](compose.yaml) la lit dans `.env` au démarrage du conteneur ; `.env` n'est jamais copié dans l'image (`.dockerignore`).
- **Données** : la base H2 (repas, photos, analyses, sessions) est dans le volume `itadaki-data`. Elle survit à `docker compose down`, pas à `docker compose down -v`.
- **Port** : ouvert sur `127.0.0.1` seulement, car la console H2 exécute n'importe quelle requête SQL. Dans le conteneur, la console voit les requêtes arriver de la passerelle Docker : `compose.yaml` l'autorise donc à les accepter (`SPRING_H2_CONSOLE_SETTINGS_WEBALLOWOTHERS`).
- **Derrière un VPN d'entreprise qui inspecte le HTTPS**, la construction échoue au téléchargement de Maven (`PKIX path building failed`) : le conteneur ne connaît pas le certificat du VPN. Construire l'image VPN coupé.

## API

| Méthode | Chemin | Description |
|---|---|---|
| `POST` | `/api/meals` | Téléverse une photo (multipart `photo`, JPEG/PNG ≤ 20 Mo, `eatenAt` optionnel) et renvoie la première analyse — `201 Created` |
| `GET` | `/api/meals?page=&size=&sort=` | Historique paginé, du plus récent au plus ancien |
| `GET` | `/api/meals/{id}` | Repas avec son analyse actuelle et toutes les précédentes |
| `GET` | `/api/meals/{id}/photo` | Photo d'origine |
| `POST` | `/api/meals/{id}/reanalysis` | `{"hint": "..."}` — nouvelle analyse IA guidée par l'utilisateur |
| `POST` | `/api/meals/{id}/corrections` | `{"dishName", "carbsGrams", "fatGrams", "proteinGrams", "ingredients"?}` — correction manuelle |
| `DELETE` | `/api/meals/{id}` | Supprime le repas, sa photo et ses analyses — `204` |
| `GET` | `/api/stats/daily?from=&to=` | Un total par jour (7 derniers jours par défaut, 366 jours max) |
| `GET` | `/api/preferences` | Préférences de ce navigateur (objectif calorique), lues dans sa session |
| `PUT` | `/api/preferences` | `{"dailyKilocalorieGoal": 2000}` (500 à 10 000, `null` pour le retirer) — enregistré dans la session |
| `GET` | `/api/stats/summary?days=` | Résumé : aujourd'hui, totaux et moyenne sur les `days` derniers jours (7 par défaut), plat le plus fréquent |

Les erreurs suivent la RFC 9457 (`application/problem+json`) : `404` repas introuvable, `415` photo absente ou format non supporté, `400` saisie invalide, `413` fichier trop lourd, `502` modèle d'IA injoignable ou réponse invalide.

Exemple :

```bash
curl -F photo=@assiette.jpg http://localhost:8080/api/meals
curl -H 'Content-Type: application/json' -d '{"hint":"Le riz est complet"}' http://localhost:8080/api/meals/1/reanalysis
```

## Architecture

Diagrammes UML — classes du domaine, classes des couches, séquence d'analyse d'une photo : [`docs/uml.md`](docs/uml.md) (exports PNG dans [`docs/uml/`](docs/uml/)).

```mermaid
flowchart LR
    UI["Page web<br/>(static/index.html)"] --> WEB
    SW["Swagger UI"] --> WEB
    subgraph app [Spring Boot]
        WEB["web<br/>MealController · StatsController<br/>PreferencesController · ApiExceptionHandler"] --> APP["application<br/>MealService · NutritionStatsService"]
        APP --> PORT(["FoodAnalyzer<br/>(interface)"])
        AI["ai<br/>SpringAiFoodAnalyzer<br/>PhotoDownscaler"] -. implémente .-> PORT
        APP --> REPO["persistence<br/>MealRepository (Spring Data JPA)"]
        APP --> DOM["domain<br/>Meal · Analysis · Macros"]
    end
    AI -- "ChatClient + image<br/>sortie structurée JSON" --> MISTRAL[("Mistral API")]
    REPO --> H2[("H2<br/>./data/itadaki")]
    WEB -- "session HTTP<br/>(Spring Session JDBC)" --> H2
```

```mermaid
erDiagram
    MEAL ||--|| MEAL_PHOTO : "photo"
    MEAL ||--|{ ANALYSIS : "analyses (la dernière = actuelle)"
    ANALYSIS ||--o{ ANALYSIS_INGREDIENT : "ingrédients"
    MEAL { long id  datetime eaten_at }
    MEAL_PHOTO { long id  string content_type  blob content }
    ANALYSIS { long id  enum source  string dish_name  decimal carbs_grams  decimal fat_grams  decimal protein_grams  int kilocalories  string user_hint  instant created_at }
    ANALYSIS_INGREDIENT { string name  int grams }
    SPRING_SESSION ||--o{ SPRING_SESSION_ATTRIBUTES : "attributs (preferences)"
    SPRING_SESSION { string session_id  long expiry_time  int max_inactive_interval }
    SPRING_SESSION_ATTRIBUTES { string attribute_name  blob attribute_bytes }
```

| Paquetage (`fr.epita.babyfoot.itadaki`) | Rôle |
|---|---|
| `domain` | Entités et règles : un repas, ses analyses, le calcul des calories |
| `application` | Cas d'usage (analyser, réanalyser, corriger, historique, statistiques) et l'interface `FoodAnalyzer` |
| `ai` | Implémentation de `FoodAnalyzer` avec Spring AI |
| `persistence` | Dépôt Spring Data JPA |
| `web` | Contrôleurs REST, requêtes validées, gestion des erreurs |
| `config` | Horloge, métadonnées OpenAPI |

## Choix techniques

- **Les calories sont calculées par l'application**, pas par le modèle : `4 × glucides + 4 × protéines + 9 × lipides` (coefficients d'Atwater). Le total affiché est toujours cohérent avec les macronutriments, y compris après une correction manuelle.
- **Sortie structurée** : Spring AI génère un schéma JSON à partir du record `PlateAnalysis` et convertit la réponse du modèle en objet Java (`ChatClient…entity(PlateAnalysis.class)`), sans parsing de texte.
- **Toutes les analyses sont conservées** (source `AI_ANALYSIS`, `AI_REANALYSIS` ou `USER_CORRECTION`, avec l'indication de l'utilisateur) ; on peut retracer comment on est arrivé à la valeur actuelle.
- **Le modèle est derrière une interface** (`FoodAnalyzer`) : le reste de l'application ne connaît pas Mistral et les tests utilisent un faux analyseur. Passer à Ollama ou à un autre fournisseur ne touche que la configuration et le paquetage `ai`.
- **L'appel au modèle se fait hors transaction** : il dure plusieurs secondes et ne doit pas bloquer une connexion à la base.
- **Photos réduites avant envoi** au modèle (1536 px de côté max.) pour accélérer l'analyse ; la photo d'origine est conservée telle quelle. Elle est stockée dans une table séparée pour que l'historique ne charge pas les images.
- **Moyenne par jour avec repas** : un jour sans photo est un jour non saisi, pas un jour de jeûne ; le compter ferait baisser la moyenne à tort. Le plat le plus fréquent n'est affiché qu'à partir de deux repas identiques.
- **Repères nutritionnels** : la part des calories venant des glucides (40–55 %), des lipides (35–40 %) et des protéines (10–20 %) est comparée aux apports conseillés par l'ANSES (2016) pour un adulte.
- **Sessions HTTP dans la base (Spring Session JDBC)** : la session n'est plus dans la mémoire de Tomcat mais dans H2, donc un redémarrage ne la perd pas. Elle ne sert qu'aux préférences du navigateur (pas de connexion) : cookie `SESSION` HttpOnly, SameSite=Lax, valable 30 jours. Les tables (`spring.session.jdbc.initialize-schema=always`) sont créées au démarrage ; par défaut Spring Boot ne le fait que pour une base en mémoire.
- **Échec rapide** : les tentatives automatiques de Spring AI sont limitées pour qu'une panne du fournisseur renvoie une erreur `502` en quelques secondes au lieu de bloquer la requête.

## Tests

```bash
./mvnw test
```

55 tests : calcul des calories, cas d'usage du service sur une base H2 en mémoire (analyse, nouvelle analyse, correction, historique, suppression, échec du modèle), statistiques journalières et résumé (moyenne, plat le plus fréquent, période invalide), adaptateur Spring AI avec un faux modèle (photo envoyée, schéma demandé, indication transmise telle quelle, réponses invalides), réduction des photos, contrôleurs REST (codes HTTP, validation, erreurs), préférences en session (sur un vrai Tomcat : cookie `SESSION`, ligne dans `SPRING_SESSION_ATTRIBUTES`, relecture par le cookie) et contenu de la documentation OpenAPI.

## Limites et pistes

- Un seul utilisateur, sans authentification : les repas sont communs, seul l'objectif calorique est propre à chaque navigateur.
- Les estimations du modèle restent approximatives (portions, sauces, huile de cuisson) : d'où la correction manuelle.
- Formats acceptés : JPEG et PNG. Les photos HEIC d'iPhone doivent être converties (Réglages › Appareil photo › Formats › « Le plus compatible »).
- Pistes : objectifs journaliers et alertes, conseils d'équilibre alimentaire générés par l'IA, modèle local via Ollama pour fonctionner hors ligne, comptes utilisateurs.
