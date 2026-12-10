# NIRIKSHAN — TARGET PRODUCTION ENTERPRISE ARCHITECTURE
**Document ID:** `NIR-ARC-002`  
**Target Release:** Production Reliability Baseline  
**Architectural Style:** Polyglot Microservices with Zero-Trust Domain Isolation  

---

## 1. System Context & Top-Level Architecture

NIRIKSHAN operates as a secure, distributed multi-tier platform designed for statutory transparency and explainable risk intelligence:

```
                              [ CITIZEN & AUDITOR CLIENTS ]
                                            │
                     ┌──────────────────────┴──────────────────────┐
                     ▼                                             ▼
           [ Public Citizen Portal ]                    [ Internal RBAC Dashboards ]
           (Read-Only Public Dossiers,                 (Admin, Analyst, Reviewers,
           Category Explorer & GIS Map)                 Inspectors — Full Analytics)
                     │                                             │
                     └──────────────────────┬──────────────────────┘
                                            ▼
                           [ EDGE SECURITY & REVERSE PROXY ]
                           - TLS 1.3 Termination & HSTS
                           - Strict Content Security Policy (CSP)
                           - Correlation ID Tracking (`X-Correlation-ID`)
                                            │
                                            ▼
                           [ NIRIKSHAN SPRING BOOT CORE ]
                                   (Port 8080)
                           - Spring Security 6 & OAuth2 Resource Server
                           - Method-Level Jurisdictional Guards
                           - Project Dossier & Milestone Ledgers
                           - File Validation & Evidence Vault Service
                           - Circuit-Breaker AI Client
                                 │                    │
                  ┌──────────────┘                    └──────────────┐
                  ▼                                                  ▼
     [ PERSISTENCE TIER ]                               [ AI ANALYTICS SERVICE ]
       PostgreSQL 16 + PostGIS                                (Port 8000)
     - Flyway Versioned Migrations                       FastAPI + Pydantic
     - Spatial Indexes (GIST)                            - Engine 1: Duplicate Detection
     - Foreign Key Integrity                             - Engine 2: Cost Anomaly
     - Read-Replicas for Public                          - Engine 3: Progress-Spend
                                                         - Engine 4: Visual Evidence
                                                         - Engine 5: Delay Prediction
                                                         - VPS & DCI Orchestrator
```

---

## 2. Component Design & Responsibilities

### 2.1 Web Presentation Tier (`frontend`)
- **Technology:** React 18.2, TypeScript 5.2, Vite 5.1, Tailwind CSS 3.4.
- **Visual Design Identity:**
  - `#F5F3ED` (Warm Ivory Canvas)
  - `#315B48` / `#264839` (Forest Green Authority)
  - `#C18B45` (Warm Ochre Progress Indicator)
  - `#A65D48` (Terracotta Alert & Evidence Highlight)
  - `#343A35` (High-Contrast Charcoal Text)
  - `#E5E1D7` (Refined Stone-Grey Borders)
- **Routing & State:** Single-page application with browser URL query parameter synchronization (`?tab=map&project=[id]&category=[name]`), popstate support, and fail-closed role navigation.

### 2.2 Core Business & Domain Service (`backend`)
- **Technology:** Java 21, Spring Boot 3.3.5.
- **Key Modules:**
  - `security`: `JwtRoleConverter`, `ProjectSecurityService` (enforcing district boundary checks).
  - `client`: `AiServiceClient` equipped with custom resilience circuit breaker (`AiServiceCircuitBreaker.java`).
  - `service`: `ProjectDossierService`, `ProjectAssessmentPreparationService`, `AssessmentPersistenceService`.
  - `audit`: `AuditService` logging structured immutable security events (`AuditEvent.java`).
  - `retention`: `DataRetentionService` managing automated statutory compliance retention.

### 2.3 Analytics & Intelligence Engine (`ai-service`)
- **Technology:** Python 3.14, FastAPI, Pydantic v2.
- **Stateless Execution:** Microservice executes purely mathematical and statistical feature extraction from context payloads supplied by Spring Boot, eliminating distributed transaction locking.
- **Fail-Safe Orchestration:** If one engine fails or receives incomplete data, the orchestrator logs the engine-specific failure reason, computes DCI, and adjusts the composite score without crashing the pipeline.

### 2.4 Data Tier (`nirikshan_db`)
- **Database:** PostgreSQL 16 with PostGIS.
- **Migration Strategy:** Version-controlled Flyway migrations (`V1__baseline_schema.sql`, `V2__performance_and_scalability_indexes.sql`).
- **Optimization:** B-tree indexes on `work_code`, `district`, `status`; GIST spatial indexes on geometry columns.
