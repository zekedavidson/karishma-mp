# Architecture

```mermaid
flowchart LR
    UI[HTML / CSS / vanilla JS + local Chart.js] -->|Bearer JWT| Filter[AuthFilter]
    Filter --> C[Controllers]
    C --> S[Services + AccessPolicy]
    S --> R[JdbcTemplate repositories]
    R --> OP[(spp: operational)]
    S --> ETL[ETL stored procedure]
    ETL --> DW[(spp_dw: ids-only warehouse)]
    DW --> F[Checkpoint feature builder]
    F --> ML[FastAPI: 127.0.0.1 + internal key]
    ML --> P[Predictions + reasons + alerts]
    P --> DW
    E[Read-only evaluation] --> DW
```

Each write transaction sets the MySQL session actor on the same pooled connection and clears it in a finally block. The backend alone holds the internal service key. Models see numeric identifiers and feature values. Predictions support conversations and never apply penalties.
