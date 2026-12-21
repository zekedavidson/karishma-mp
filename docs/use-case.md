# Use cases

```mermaid
flowchart LR
    Student[Student] --> Own[Review own subjects and prediction reasons]
    Student --> Scenario[Explore an advisory what-if]
    Student --> Map[Review prerequisite foundations]
    Student --> StudentAlerts[Read personal alerts]
    Faculty[Faculty] --> Entry[Record attendance and scores]
    Faculty --> Import[Validate and import own offering CSV]
    Faculty --> Class[Review class trends and support needs]
    Faculty --> Follow[Add a follow-up note or resolve alert]
    Faculty --> Finalize[Confirm and finalize offering]
    Admin[Administrator] --> Accounts[Manage users and roles]
    Admin --> Curriculum[Manage subjects and acyclic prerequisites]
    Admin --> Calendar[Manage terms, offerings and enrollment]
    Admin --> Refresh[Run ETL and inspect runs]
    Admin --> Models[Train and compare checkpoint models]
    Admin --> Analysis[Department analytics and audit log]
    Admin --> Settings[Set thresholds and demo week]
```

Every API request checks current account state and token version. Services verify offering ownership or self-enrollment before reading records. A new account must change its password before using these flows. Faculty data-entry and finalization transactions lock the offering row to serialize closing an offering against edits.
