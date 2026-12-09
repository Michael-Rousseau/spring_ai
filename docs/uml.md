# Diagrammes UML

Sources Mermaid (rendues par GitHub) ; exports PNG dans [`uml/`](uml/).

## Diagramme de classes — domaine

Un repas garde sa photo et **toutes** ses analyses ; l'analyse actuelle est la plus récente. Les calories sont calculées à partir des macronutriments, jamais fournies par le modèle.

```mermaid
classDiagram
    direction LR
    class Meal {
        <<Entity>>
        -Long id
        -LocalDateTime eatenAt
        +recordAnalysis(AnalysisSource source, FoodEstimate estimate, String userHint, Instant at) Analysis
        +currentAnalysis() Analysis
    }
    class MealPhoto {
        <<Entity>>
        -Long id
        -String contentType
        -byte[] content
    }
    class Analysis {
        <<Entity>>
        -Long id
        -AnalysisSource source
        -String dishName
        -int kilocalories
        -String userHint
        -Instant createdAt
        +estimate() FoodEstimate
    }
    class Macros {
        <<Embeddable>>
        -BigDecimal carbsGrams
        -BigDecimal fatGrams
        -BigDecimal proteinGrams
        +kilocalories() int
    }
    class Ingredient {
        <<Embeddable>>
        -String name
        -int grams
    }
    class AnalysisSource {
        <<enumeration>>
        AI_ANALYSIS
        AI_REANALYSIS
        USER_CORRECTION
    }
    class FoodEstimate {
        <<record>>
        +String dishName
        +List~Ingredient~ ingredients
        +Macros macros
    }
    Meal "1" *-- "1" MealPhoto : photo
    Meal "1" *-- "1..*" Analysis : analyses
    Analysis "1" *-- "1" Macros : macros
    Analysis "1" *-- "0..*" Ingredient : ingredients
    Analysis --> AnalysisSource : source
    Analysis ..> FoodEstimate : estimate()
    FoodEstimate --> Macros
    FoodEstimate --> Ingredient
    note for Macros "kilocalories = 4 × glucides + 4 × protéines + 9 × lipides"
    note for Meal "currentAnalysis() = dernière analyse enregistrée"
```

## Diagramme de classes — couches

Les contrôleurs appellent les services ; le service de repas ne connaît le modèle d'IA qu'à travers l'interface `FoodAnalyzer`, implémentée avec Spring AI. Les préférences ne passent pas par JPA : elles sont dans la session HTTP, que Spring Session JDBC enregistre dans H2.

```mermaid
classDiagram
    direction TB
    namespace web {
        class MealController {
            <<RestController /api/meals>>
            +upload(photo, eatenAt) MealDetails
            +history(pageable) PagedModel~MealSummary~
            +details(id) MealDetails
            +photo(id) byte[]
            +reanalyze(id, hint) MealDetails
            +correct(id, correction) MealDetails
            +delete(id) void
        }
        class StatsController {
            <<RestController /api/stats>>
            +daily(from, to) List~DailyIntake~
            +summary(days) NutritionSummary
        }
        class PreferencesController {
            <<RestController /api/preferences>>
            +getPreferences() Preferences
            +savePreferences(preferences, session) Preferences
        }
    }
    namespace application {
        class MealService {
            +analyzeNewMeal(PhotoData photo, LocalDateTime eatenAt) MealDetails
            +reanalyze(long mealId, String userHint) MealDetails
            +correct(long mealId, MealCorrection correction) MealDetails
            +history(Pageable pageable) Page~MealSummary~
            +details(long mealId) MealDetails
            +photo(long mealId) PhotoData
            +delete(long mealId) void
        }
        class NutritionStatsService {
            +dailyIntake(LocalDate from, LocalDate to) List~DailyIntake~
            +summary(LocalDate today, int days) NutritionSummary
        }
        class FoodAnalyzer {
            <<interface>>
            +analyze(PhotoData photo) FoodEstimate
            +reanalyze(PhotoData photo, FoodEstimate previous, String userHint) FoodEstimate
        }
    }
    namespace ai {
        class SpringAiFoodAnalyzer {
            -ChatClient chatClient
            +analyze(PhotoData photo) FoodEstimate
            +reanalyze(PhotoData photo, FoodEstimate previous, String userHint) FoodEstimate
        }
        class PhotoDownscaler {
            +downscale(PhotoData photo) PhotoData
        }
        class PlateAnalysis {
            <<record>>
            +toEstimate() FoodEstimate
        }
    }
    namespace persistence {
        class MealRepository {
            <<interface>>
            +findWithPhotoById(long id) Optional~Meal~
            +findEatenBetween(LocalDateTime start, LocalDateTime end) List~Meal~
        }
    }
    class ChatClient {
        <<Spring AI>>
    }
    class JpaRepository {
        <<Spring Data JPA>>
    }
    class HttpSession {
        <<Spring Session JDBC>>
    }
    MealController --> MealService
    StatsController --> NutritionStatsService
    PreferencesController ..> HttpSession : attribut preferences
    MealService --> FoodAnalyzer
    MealService --> MealRepository
    NutritionStatsService --> MealRepository
    FoodAnalyzer <|.. SpringAiFoodAnalyzer : implémente
    SpringAiFoodAnalyzer --> PhotoDownscaler
    SpringAiFoodAnalyzer --> ChatClient : Mistral
    SpringAiFoodAnalyzer ..> PlateAnalysis : sortie structurée
    MealRepository --|> JpaRepository : Meal, Long
```

## Diagramme de séquence — analyse d'une photo

L'appel au modèle se fait hors transaction ; si le modèle échoue, rien n'est enregistré. Une nouvelle analyse (`POST /api/meals/{id}/reanalysis`) suit le même chemin avec `reanalyze` : la photo, l'analyse précédente et l'indication de l'utilisateur sont envoyées au modèle, et le résultat est ajouté comme analyse `AI_REANALYSIS`.

```mermaid
sequenceDiagram
    autonumber
    actor U as Utilisateur
    participant P as Page web
    participant C as MealController
    participant S as MealService
    participant A as SpringAiFoodAnalyzer
    participant M as Mistral
    participant R as MealRepository
    U->>P: choisit une photo, « Analyser »
    P->>C: POST /api/meals (multipart : photo, eatenAt)
    C->>S: analyzeNewMeal(photo, eatenAt)
    S->>S: vérifie le format (JPEG/PNG, sinon 415)
    Note over S,M: hors transaction : l'appel au modèle dure plusieurs secondes
    S->>A: analyze(photo)
    A->>A: PhotoDownscaler : 1536 px max
    A->>M: ChatClient : consigne + image + schéma JSON de PlateAnalysis
    alt réponse valide
        M-->>A: JSON (plat, ingrédients, glucides, lipides, protéines)
        A-->>S: FoodEstimate
        S->>R: transaction : save(repas + photo + analyse AI_ANALYSIS)
        Note right of R: l'analyse calcule les kcal (4 / 9 / 4)
        S-->>C: MealDetails
        C-->>P: 201 Created, Location /api/meals/{id}
        P-->>U: plat, calories, macronutriments, ingrédients
    else modèle injoignable ou réponse invalide
        A-->>S: FoodAnalysisException
        S-->>C: exception, rien n'est enregistré
        C-->>P: 502 application/problem+json
        P-->>U: message d'erreur
    end
```
