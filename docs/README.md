# NIRIKSHAN (निरीक्षण)
### AI-Powered MPLADS Project Risk Analysis & Evidence Intelligence System

> **Statutory Notice & Governance Safeguards:**
> 1. **Decision-Support Sidecar**: NIRIKSHAN is an evidence intelligence, risk prioritization, and anomaly detection decision-support platform designed to **complement** the official Government of India **eSAKSHI** portal (administered by MoSPI). It **does not replace** eSAKSHI, state procurement systems, or statutory engineering oversight bodies.
> 2. **eSAKSHI Data Ingestion & Boundary**: NIRIKSHAN **does not define, claim knowledge of, or mirror the internal official eSAKSHI database schema or undocumented APIs**. eSAKSHI information is ingested strictly as **authorized imported source records** with explicit provenance tracking (`source_system = 'eSAKSHI_IMPORT'`).
> 3. **Verification Priority, Never Fraud Probability**: In strict compliance with ethical public-sector AI governance, NIRIKSHAN **does not make findings of fraud, corruption, or guilt**, nor does it produce a "fraud probability." All outputs are synthesized into an explainable **0–100 Verification-Priority Score**, which serves exclusively as an objective operational filter to help District Authorities and Engineers prioritize on-site physical audits and administrative scrutiny.
> 4. **Three-Tier Actor Model**: The system strictly separates **Official eSAKSHI Platform Users & Roles** (MPs, District Authorities as defined in published guidelines), **NIRIKSHAN Application Users & Permissions** (Admin, Risk Analyst, Reviewer, Field Inspector), and **Field & Evidence Actors** (Junior Engineers, Executive Engineers, Contractors) who are recorded on evidence records without necessarily holding eSAKSHI or NIRIKSHAN accounts.
> 5. **Common Evidence Provenance & Digital Availability**: All evidence records (Measurement Books, rough MB notebooks, RA/CC/Final bills, payment vouchers, photos) implement a common provenance model (`source_type`, `source_reference_id`, `record_date`, `ingestion_timestamp`, `document_reference_uri`, `verification_status`). Their digital availability at the district level is an operational assumption to validate. Unknown metadata is preserved as `NULL` and never forced into invented values.
> 6. **Synthetic Data Realism & Heuristic Confidence**: All initial development, pipeline testing, and algorithm benchmarks operate on **reproducible synthetic datasets**. We **do not claim empirical predictive accuracy from synthetic data**; all confidence metrics are heuristic synthetic estimates rather than statistically calibrated confidence intervals.
> 7. **Decoupled Visual Evidence & Metadata Consistency**: Site image verification strictly separates **Track A: Metadata Consistency Checks** (EXIF timestamp and coordinate consistency, not proof of authenticity; pHash deduplication) from **Track B: Visual Construction-Stage Classification** (computer vision scene recognition via ephemeral image streaming).
> 8. **Granular Cost Anomaly Analysis**: Costs are evaluated against comparable peer groups (matching item code, specification, unit, region, and Schedule of Rates edition/period) supplied by Spring Boot with explicit statistical parameters, rather than a single global Z-score.
> 9. **Decoupled Anomaly Scoring & Missing Evidence Handling**: The anomaly-based Verification-Priority Score ($0-100$, normalized across evaluated weights summing to $1.00$) is kept strictly separate from the Data Completeness Index ($0.0-1.0$). Missing evidence does not artificially inflate the anomaly score. When no engines can be evaluated ($E = \emptyset$), `verificationPriorityScore` is `null` (displayed in the UI as **"Not evaluated"**, never "0" or "Low Risk"), `priorityLevel` is `NOT_EVALUATED`, and completeness status is `INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED`.
> 10. **Independent Field Inspections**: Projects support independent 1:N field inspection reports that can occur before, during, or after any AI risk assessment.
> 11. **1:N Risk Assessment History**: Projects maintain a 1:N history of risk assessments, retaining model versions, input evidence references, engine outputs, and attributed factor explanations.
> 12. **Strictly Typed Finding References**: Findings distinguish between `supportingEvidenceRefs`, `supportingProjectRefs`, and `supportingRecordRefs` (with polymorphic records validated at the application layer).

---

## 1. Executive Overview

The **Members of Parliament Local Area Development Scheme (MPLADS)** funds durable community infrastructure across India. While the **eSAKSHI** portal digitizes central recommendations, sanctions, and fund drawdowns, monitoring physical execution on the ground across thousands of decentralized works creates critical operational bottlenecks:
- **Ground-to-Portal Synchronization Delays**: Lags between physical work execution on site, entries in local/state Measurement Books (MB), running account bill submissions, and central portal updates.
- **Physical Inspection Constraints**: Limited engineering cadre (Junior Engineers, Assistant/Executive Engineers) to physically verify every milestone on site.
- **Duplicate Asset Allocation Risks**: Identifying whether a proposed project overlaps semantically or spatially with existing assets funded under previous MP terms, state schemes, or panchayat funds.
- **Evidence Desynchronization**: Discrepancies between disbursed funds, claimed physical progress milestones, MB dimensional logs ($L \times B \times D$), and uploaded site photographs.

**NIRIKSHAN** operates as an analytical sidecar. It ingests project metadata, financial records, engineering measurements, and photographic evidence, passing them through five specialized AI analytics engines to produce a transparent, factor-attributed **0–100 Verification-Priority Score**.

---

## 2. Core Approved Technical Stack

- **Monorepo Layout**: Clean root structure comprising `/backend`, `/frontend`, `/ai-service`, `/synthetic-data`, `/docker`, and `/docs`.
- **Frontend Layer**: React 18+ with TypeScript, Tailwind CSS, and **Leaflet + React-Leaflet** for geospatial mapping (rendering project coordinates, configurable buffer rings, and GIS layers).
- **Core Enterprise Backend**: Java 21 with **Spring Boot 3.x** (REST controllers, Spring Security RBAC, eSAKSHI workflow state engine, audit ledger, and scheduled batch runners). Acts as the single orchestrator and data provider for the AI service.
- **Spatial Relational Database**: **PostgreSQL 16+ with PostGIS** for relational integrity, spatial types (`GEOMETRY(Point, 4326)`), and native spatial querying (`ST_DWithin`, `ST_Intersects`, `GIST` indexes).
- **AI Analytics Microservice**: Python 3.11+ with **FastAPI**, **Sentence-BERT** (`paraphrase-multilingual-MiniLM-L12-v2`), **GeoPandas/Shapely**, **OpenCV**, **ImageHash**, and **LightGBM/scikit-learn**. Operates statelessly with zero direct database connectivity.
- **Inter-Service Communication**: Direct **synchronous REST / JSON** endpoints between Spring Boot and FastAPI for on-demand project evaluations with strict data minimization (controlled evidence tokens, zero local filesystem paths), coupled with Spring Boot `@Scheduled` batch processing.
- **Synthetic Data & Seeding**: Python-based generator outputting deterministic, reproducible **JSON/CSV fixtures** in `/synthetic-data/fixtures`, accompanied by automated database seeding scripts.

---

## 3. Five AI Analytics Engines

```
                                  +-------------------------------------------------------+
                                  |                 NIRIKSHAN AI SERVICE                  |
                                  +-------------------------------------------------------+
                                                              |
            +--------------------+--------------------+-------+---------------+--------------------+
            |                    |                    |                       |                    |
            v                    v                    v                       v                    v
     [ Engine 1 ]         [ Engine 2 ]         [ Engine 3 ]            [ Engine 4 ]         [ Engine 5 ]
     Granular Cost        NLP + GIS            Delay                   Progress-            Decoupled Visual
     Anomaly Detection    Deduplication        Prediction              Expenditure          Evidence Analysis
     - Peer-Group SoR     - S-BERT Semantic    - Schedule Slippage     - Burn Rate vs       - Track A: Metadata
       Cohorts (from DB)    Matching on Cand.    Risk Regressor          Milestones           Consistency Checks
     - Unit & Spec Match  - Configurable Buffer- Administrative &      - MB Folio vs        - Track B: CV Stage
     - Frontload Skew     - Location Precision   Workload Latency        Voucher Variance     via Ephemeral Stream
     (w1 = 0.20)          (w2 = 0.25)          (w3 = 0.15)             (w4 = 0.20)          (w5 = 0.20)
            |                    |                    |                       |                    |
            +--------------------+--------------------+-------+---------------+--------------------+
                                                              |
                                                              v
                                              +-------------------------------+
                                              | Explainable Composite Scorer  |
                                              | (Pure Anomaly: 0-100 / Null)  |
                                              | (Data Completeness: 0.0-1.0)  |
                                              +-------------------------------+
                                                              |
                                                              v
                                              +-------------------------------+
                                              |  Field Inspection Queue &     |
                                              |  Administrative Advisory UI   |
                                              +-------------------------------+
```

---

## 4. Repository Structure (Monorepo)

```
nirikshan/
├── backend/                  # Java 21 / Spring Boot 3.x core service (Orchestrator & DB Owner)
├── frontend/                 # React 18+ / TypeScript / Tailwind CSS / Leaflet
├── ai-service/               # Python 3.11+ / FastAPI analytical microservice (Stateless)
├── synthetic-data/           # Synthetic generator, reproducible fixtures & seeder
├── docker/                   # Container definitions & multi-service docker-compose
├── docs/                     # Authoritative master documentation
│   ├── README.md
│   ├── PROJECT_SCOPE.md
│   ├── DEVELOPMENT_PHASES.md
│   └── ARCHITECTURE_NOTES.md
└── README.md                 # Root readme with system overview and guidelines
```

---

## 5. Documentation Directory Index

| Document | Direct File Link | Scope Covered |
| :--- | :--- | :--- |
| **Project Scope** | [docs/PROJECT_SCOPE.md](file:///c:/Users/Admin/Downloads/New%20folder/docs/PROJECT_SCOPE.md) | Full functional scope, three-tier actor model, evidence provenance, ground-to-portal hypotheses, 5 AI engines, and decoupled scoring. |
| **Development Phases** | [docs/DEVELOPMENT_PHASES.md](file:///c:/Users/Admin/Downloads/New%20folder/docs/DEVELOPMENT_PHASES.md) | Phased roadmap (Phases 0–5) with milestones, exit criteria, and deliverable checklists. |
| **Architecture Notes** | [docs/ARCHITECTURE_NOTES.md](file:///c:/Users/Admin/Downloads/New%20folder/docs/ARCHITECTURE_NOTES.md) | Technical architecture, PostGIS DDL, Spring Boot $\leftrightarrow$ FastAPI API contracts, and assumptions. |

---

## 6. Current Phase Status

- **Status**: Phase 0 (Specification & Documentation-Only Review).
- **Guardrails**: No application code or dependencies have been installed. Scaffolding is paused awaiting final user approval.
