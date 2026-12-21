# Java class relationships

```mermaid
classDiagram
    AuthFilter --> TokenService
    AuthFilter --> DbRepository
    AuthFilter --> Actor
    AuthController --> AuthService
    AdminController --> AdminService
    AdminController --> EtlService
    AdminController --> PredictionService
    FacultyController --> EntryService
    FacultyController --> DashboardService
    StudentController --> DashboardService
    StudentController --> PredictionService
    StudentController --> GraphService
    EntryService --> AcademicRules
    EntryService --> Csv
    EntryService --> AccessPolicy
    EntryService --> ActorTransactions
    AdminService --> ActorTransactions
    AdminService --> GraphService
    AuthService --> ActorTransactions
    DashboardService --> AccessPolicy
    DashboardService --> FeatureService
    GraphService --> SubjectGraph
    FeatureService --> SubjectGraph
    FeatureService --> DbRepository
    PredictionService --> FeatureService
    PredictionService --> MlClient
    PredictionService --> ActorTransactions
    EtlService --> FeatureService
    EtlService --> PredictionService
    ActorTransactions --> DbRepository
    AccessPolicy --> DbRepository
    DbRepository --> JdbcTemplate
```

Controllers translate HTTP and validated request records. Services own access decisions and academic rules. Only the repository contains application SQL. Graph algorithms use Java collections. ML transport uses the standard Java HTTP client; request DTOs, actors and graph nodes are records.
