# PROJECT SCOPE: NIRIKSHAN (निरीक्षण)
### MPLADS Risk Analysis & Evidence Intelligence Decision-Support System

---

## 1. System Philosophy, Ethical Boundaries & Governance Safeguards

### 1.1 Decision-Support, Not Replacement
NIRIKSHAN is an analytical decision-support companion designed to **complement** the official Government of India **eSAKSHI** portal (administered by MoSPI). It **does not replace** eSAKSHI, the Public Financial Management System (PFMS), state e-procurement portals, or local departmental accounting systems. NIRIKSHAN ingests authorized data feeds, executes cross-evidence triangulation across disparate records, and surfaces structured risk flags for human field and administrative verification.

### 1.2 Verification Priority, Never "Fraud Probability"
In strict compliance with ethical public-sector AI governance and administrative justice:
- NIRIKSHAN **does not make findings or accusations of fraud, corruption, or guilt**, nor does it compute a "fraud probability."
- It identifies **statistical deviations**, **schedule slippages**, **spatial/semantic proximity**, **data inconsistencies**, and **evidence desynchronization**.
- All risk analytics are mapped to an explainable **0–100 Verification-Priority Score**, serving exclusively as an operational filter to help District Authorities, Executive/Assistant Engineers, and Oversight Officers prioritize on-site physical audits and administrative scrutiny.
- All engine outputs, illustrative sample payloads, and risk breakdowns in this documentation are **illustrative synthetic representations**, not findings or validated real-world results. All confidence values are heuristic estimates for testing and do not claim statistically calibrated confidence intervals.

### 1.3 Treatment of Official eSAKSHI System & Boundaries
- NIRIKSHAN **does not define, claim knowledge of, or mirror the internal official eSAKSHI database schema or undocumented APIs**.
- eSAKSHI information is ingested strictly as **authorized imported/source records** with explicit provenance tracking (`source_system = 'eSAKSHI_IMPORT'`, `import_batch_id`, `source_record_identifier`, `import_timestamp`).
- All internal database tables in NIRIKSHAN represent NIRIKSHAN's internal analytical store, designed to harmonize imported central data with local field evidence records.

### 1.4 Synthetic Data Realism & Predictive Accuracy Disclaimer
All initial development, pipeline testing, and algorithm benchmarks operate on **reproducible synthetic datasets**.
- **No Claims of Predictive Accuracy from Synthetic Data**: Synthetic data validates data ingestion pipelines, relational integrity, API contracts, and mathematical consistency.
- True empirical predictive accuracy, false-positive rates, and recall metrics can only be established once the system is evaluated against authorized, historical real-world eSAKSHI and district public works data under formal data-sharing protocols.

### 1.5 Decoupled Visual Evidence Evaluation & Secure Streaming
Site image validation is explicitly decoupled into two distinct analytical tracks:
1. **Track A (Metadata Consistency Checks)**: Evaluates image provenance, EXIF timestamps, GPS coordinate geodetic distance against project sites, camera metadata, and perceptual hash (`pHash`) deduplication (detecting reused images).
   > **Important Safeguard**: EXIF checks are classified as **metadata consistency checks** (testing timeline sequence and geographic proximity plausibility), **not as definitive proof of photograph authenticity**, since EXIF headers can be spoofed or altered.
2. **Track B (Visual Construction-Stage Classification)**: Utilizes computer vision to classify physical progress stages (Bare Ground, Excavation/Plinth, Superstructure, Finishing, Completion) using ephemeral, access-controlled image stream tokens (5-minute TTL). Images are processed in memory and never stored on FastAPI disk.

---

## 2. Classification Framework: Facts, Proposals, and Assumptions

Every component within this scope is classified under one of three headings:
- **[VF] Verified Facts**: Codified statutory guidelines (MPLADS Guidelines 2023), official published eSAKSHI workflow stages, and standard CPWD/state PWD accounting and Measurement Book rules.
- **[PF] Proposed Features**: The software architecture, five AI engines, scoring models, triangulation pipelines, and synthetic data generators designed in NIRIKSHAN.
- **[AV] Assumptions Requiring Validation**: Ground-truth data availability, digital readiness of field records, contractor identity matching, and field photograph quality.

---

## 3. Three-Tier Actor Model: eSAKSHI Roles vs. NIRIKSHAN Users vs. Field Actors [VF / PF]

NIRIKSHAN strictly distinguishes between three distinct categories of actors:

```
+----------------------------------------------------------------------------------------------------+
|                                    THREE-TIER ACTOR ARCHITECTURE                                   |
+-----------------------------------+----------------------------------------------------------------+
| 1. OFFICIAL eSAKSHI PLATFORM      | Users and roles defined in official published MPLADS           |
|    USERS & ROLES [VF]             | guidelines and documentation:                                  |
|                                   | - Member of Parliament (MP): Recommends works via eSAKSHI.      |
|                                   | - District Authority (DM / DC / Collector): Admin & Financial  |
|                                   |   Sanction (AS/FS), overall scheme accountability.             |
|                                   | - Central MoSPI & State Nodal Officers: Scheme-wide monitoring.|
+-----------------------------------+----------------------------------------------------------------+
| 2. NIRIKSHAN APPLICATION USERS &  | System-level personas operating the NIRIKSHAN decision-support |
|    PERMISSIONS [PF]               | platform:                                                      |
|                                   | - Platform Administrator (`NIRIKSHAN_ADMIN`): System configs.  |
|                                   | - Risk Analyst / Reviewer (`RISK_ANALYST`): Inspects scores,  |
|                                   |   configures engine thresholds, reviews model outputs.         |
|                                   | - District Reviewing Officer (`DISTRICT_REVIEWER`): Reviews    |
|                                   |   priority queues, issues field inspection mandates.           |
|                                   | - Field Inspection Officer (`FIELD_INSPECTOR`): Conducts site  |
|                                   |   audits, submits ground verification reports.                 |
+-----------------------------------+----------------------------------------------------------------+
| 3. FIELD & EVIDENCE ACTORS        | Entities recorded as attributes of evidence records who do     |
|    (Recorded in Evidence) [VF/AV] | NOT necessarily hold eSAKSHI accounts or NIRIKSHAN logins:     |
|                                   | - Junior Engineer (JE): Measurement Book recording custodian.  |
|                                   | - Assistant / Executive Engineer (AE/EE): Measurement checker. |
|                                   | - Contractor / Vendor: Commercial entity executing civil work. |
|                                   | - Site Labor / Witness: Mentioned in inspection or MB notes.   |
+-----------------------------------+----------------------------------------------------------------+
```

---

## 4. Common Evidence Provenance Model [PF]

Every piece of evidence ingested into NIRIKSHAN (Measurement Books, rough MB notebooks, bills, vouchers, photographs, site notes) adheres to a mandatory **Common Evidence Provenance Model**:

```
+----------------------------------------------------------------------------------------------------+
|                                  COMMON EVIDENCE PROVENANCE MODEL                                  |
+-----------------------------------+----------------------------------------------------------------+
| Field Name                        | Description & Policy                                           |
+-----------------------------------+----------------------------------------------------------------+
| `source_type`                     | Origin system: `eSAKSHI_IMPORT`, `STATE_PWD_FEED`,             |
|                                   | `SCANNED_PHYSICAL_DOC`, `MANUAL_FIELD_ENTRY`, `DIRECT_UPLOAD`.  |
| `source_reference_id`             | Primary key or reference token in the originating system.      |
| `record_date`                     | Date the physical or local event actually took place on site.  |
| `ingestion_timestamp`             | Timestamp when NIRIKSHAN ingested or registered the record.   |
| `recorder_actor_ref`              | Name/Designation/ID of recording officer (nullable if unknown).|
| `document_reference_uri`          | Controlled document vault URI or cryptographic content hash.   |
| `verification_status`             | `UNVERIFIED`, `PENDING_INSPECTION`, `VERIFIED`, `DISPUTED`.   |
| `audit_trail_id`                  | Foreign key linking to immutable audit ledger history.          |
+-----------------------------------+----------------------------------------------------------------+
```
> **Governance Rule:** Missing or unknown metadata fields are kept `NULL`. NIRIKSHAN **never forces synthetic or invented placeholder values** into provenance fields for real-world records.

---

## 5. eSAKSHI Lifecycle & Distinct Field Engineering Records [VF / PF]

```mermaid
flowchart TD
    subgraph eSAKSHI_Imported_Flow ["Tier 1: Authorized Imported eSAKSHI Records"]
        A["1. MP Recommendation<br/>(Imported from eSAKSHI batch)"] --> B["2. District Authority Feasibility<br/>(Eligibility & Guideline Check)"]
        B --> C["3. Admin & Financial Sanction (AS/FS)<br/>(Sanctioned Outlay, Work Code)"]
    end

    subgraph Field_Evidence_Records ["Tier 2: Distinct Field Engineering Evidence Records"]
        C --> D["4. Tendering & Work Order<br/>(ContractorRecord & WorkOrder)"]
        D --> E["5. Ground Execution & Rough MB Notes<br/>(Junior Engineer Rough Notebook)"]
        E --> F["6. Formal Measurement Book (MB)<br/>(Detailed L x B x D Item Recordings)"]
        F --> G["7. Running Account (RA) Bills<br/>(BillItems M:N to MB Entries)"]
        G --> H{"Is Physical Work Complete?"}
        H -- "No (Next Stage)" --> E
        H -- "Yes" --> I["8. CC Bills & Final Bill<br/>(Full MB Reconciliation & Joint Signoff)"]
        G --> V["Payment Vouchers & Bank Advices<br/>(Treasury / PFMS Payment Refs)"]
        I --> V
    end

    subgraph Independent_Inspection ["Tier 3: Independent Field Inspection Layer"]
        F & G & I --> FI["Field Inspection Reports<br/>(1:N Independent on Project)"]
    end

    subgraph Analytics_Layer ["Tier 4: Photographic Evidence & AI Analytics"]
        E & F & G & I --> P["Photographs (Track A & B)<br/>(Pre-work, In-progress, Completion)"]
        P & V & G & I --> R["NIRIKSHAN Risk Assessment<br/>(1:N Assessment History)"]
        R -.->|M:N Optional Mapping| FI
    end
```

### 5.1 Distinct Engineering Evidence Records
1. **Measurement Book (MB) [VF]**: Legal master accounting register recording itemized civil quantities ($L \times B \times D$) mapped to Schedule of Rates (SoR) codes.
2. **MB Rough Notebook & Rough Notes [VF]**: Pocket field notebook carried by Junior Engineers during site visits, logging initial dimensions.
3. **Running Account (RA) Bills & Bill Items [VF]**: Progress claims submitted by contractors. Individual bill items link via `bill_mb_item_mappings` to multiple MB entries.
4. **Completion Certificate (CC) Bills & Final Bills [VF]**: CC bills certify sub-structure milestones; Final Bills settle total project accounts post joint inspection.
5. **Payment Vouchers [VF]**: Treasury payment authorizations, PFMS transaction references, and bank credit confirmations.
6. **Photographic Evidence [VF]**: Compulsory images captured at pre-commencement, intermediate execution, and completion (with MPLADS inscription plaque).
7. **Field Inspection Reports [VF / PF]**: Independent records of physical inspections conducted on the project before, during, or after AI assessments ($1:N$ on Project), linked to assessments via the optional $M:N$ junction table `risk_assessment_inspection_mappings`.

---

## 6. Ground-to-Portal Information Gaps: Hypotheses to Validate [AV]

| Hypothesis ID | Discrepancy Phenomenon | Indicator in Data Streams |
| :--- | :--- | :--- |
| `HYP-01: REPORTING_LAG` | **Reporting Latency**: Physical work progresses on site, but central status updates lag due to administrative bandwidth. | High frequency of field logs / MB entries juxtaposed with stagnant central status, followed by sudden multi-milestone batch updates. |
| `HYP-02: PREMATURE_DRAWDOWN` | **Premature Financial Drawdown**: Running bills processed and paid, but ground physical execution is minimal or stalled. | Financial expenditure ratio ($Expenditure / Sanction > 75\%$) while verified physical progress $< 40\%$ and site photos show early stages. |
| `HYP-03: MB_BILL_DESYNC` | **MB vs. Bill Desynchronization**: Claimed bill quantities diverge from dimensional entries recorded in the Measurement Book. | Line items in running bills lack corresponding $L \times B \times D$ entries in the referenced MB folios. |
| `HYP-04: PHOTO_METADATA_ANOMALY` | **Geotag or Timestamp Divergence**: Uploaded photos lack valid EXIF metadata, were captured months prior, or GPS deviates from site. | Geodetic distance $d_{photo-site} > \text{Configurable Threshold}$, EXIF timestamp contradicts billing period, or EXIF stripped. |
| `HYP-05: PHOTO_RECYCLING` | **Reused Photographic Evidence**: The same image file is submitted across multiple bills or distinct project IDs. | Matching perceptual hash (`pHash` Hamming distance $\le 5$) between photos of different works or milestones. |
| `HYP-06: STAGE_MISCLASSIFICATION` | **Visual Stage Contradiction**: Claimed progress stage does not match visual evidence. | Bill claims superstructure/finishing, but computer vision model classifies stream image as bare ground or excavation. |
| `HYP-07: REPEAT_ASSET_ALLOCATION` | **Duplicate Spatial Sanction**: Proposing an asset at a location where a similar asset was recently sanctioned. | High semantic similarity in work titles paired with spatial proximity within configurable buffer distance. |

---

## 7. The Five AI Analytics Engines [PF]

```
+----------------------------------------------------------------------------------------------------+
|                                    NIRIKSHAN FIVE AI ENGINES SUMMARY                               |
+------------------------------------+---------------------------------------------------------------+
| Engine Name                        | Core Methodologies & Primary Outputs                          |
+------------------------------------+---------------------------------------------------------------+
| 1. Granular Cost Anomaly           | - Peer-Group Comparison: Item code, quantity, unit, spec,     |
|                                    |   region, SoR edition, and rate period.                       |
|                                    | - Z-Score & Isolation Forest against Spring-supplied stats.   |
|                                    | - Returns `supportingEvidenceRefs`.                           |
+------------------------------------+---------------------------------------------------------------+
| 2. NLP + GIS Deduplication         | - S-BERT semantic embeddings on Spring-supplied candidates.   |
|                                    | - Configurable spatial buffers (e.g. 50m, 100m, 250m).        |
|                                    | - Returns `supportingProjectRefs` exclusively for projects.   |
+------------------------------------+---------------------------------------------------------------+
| 3. Delay Prediction Engine         | - Gradient Boosted Decision Tree (LightGBM) regressor.        |
|                                    | - Administrative latency, contractor reported workload,       |
|                                    |   regional monsoon calendar, and terrain complexity features. |
|                                    | - Returns `supportingRecordRefs` for contractor profiles.     |
+------------------------------------+---------------------------------------------------------------+
| 4. Progress-Expenditure Engine     | - Progress-Spend Divergence Index ($\Delta_{PSD}$).           |
|                                    | - S-Curve trajectory deviation analysis.                      |
|                                    | - MB-to-bill temporal synchronization check.                  |
|                                    | - Returns `supportingEvidenceRefs`.                           |
+------------------------------------+---------------------------------------------------------------+
| 5. Decoupled Visual Evidence       | - Track A: EXIF GPS distance, timestamp checks, pHash dedupe. |
|                                    |   (Treated as metadata consistency, not proof of authenticity)|
|                                    | - Track B: CNN stage classification via ephemeral image stream|
|                                    | - Returns `supportingEvidenceRefs`.                           |
+------------------------------------+---------------------------------------------------------------+
```

---

## 8. Response Validity, Handling Missing Engines & Decoupled Scoring [PF]

### 8.1 Normalized Engine Weights
The system defines normalized weights for the five analytical engines whose total equals exactly $1.00$:
- $w_1 = 0.20$ : Granular Cost Anomaly Detection Engine
- $w_2 = 0.25$ : NLP + GIS Duplicate / Similar Project Detection Engine
- $w_3 = 0.15$ : Delay Prediction Engine
- $w_4 = 0.20$ : Progress-Expenditure Consistency Engine
- $w_5 = 0.20$ : Decoupled Visual Evidence Analysis Engine
$$\sum_{i=1}^{5} w_i = 0.20 + 0.25 + 0.15 + 0.20 + 0.20 = 1.00$$

Every individual engine score $S_i$ is bounded within $[0.0, 100.0]$ points.

### 8.2 Response Validity States
Every engine returns one of four explicit execution states:
- `EVALUATED`: Sufficient valid evidence was present and successfully analyzed.
- `UNAVAILABLE`: Engine was intentionally offline or unconfigured.
- `INSUFFICIENT_DATA`: Required evidence was not present in records (e.g., no MB entries, no photos).
- `FAILED`: An unhandled execution exception occurred during processing.

Let $E \subseteq \{1, 2, 3, 4, 5\}$ denote the subset of engines returning `status = 'EVALUATED'`.

### 8.3 Data Completeness Index ($C_{data}$)
The Data Completeness Index is the sum of normalized weights for engines with status `EVALUATED`:
$$C_{data} = \sum_{i \in E} w_i \quad \in [0.0, 1.0]$$

Administrative Completeness Status:
- If $C_{data} \ge 0.60$: `COMPLETE_EVALUATION`
- If $C_{data} < 0.60$: `INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED`

### 8.4 Exact Verification-Priority Score Equation
The **Verification-Priority Score ($V$)** is a nullable scalar metric expressed in priority points $[0.0, 100.0]$:

1. **If no engines were evaluated** ($E = \emptyset$, i.e., $C_{data} = 0.0$):
   - `verificationPriorityScore`: `null`
   - `priorityLevel`: `NOT_EVALUATED`
   - `dataCompletenessIndex`: `0.0`
   - `completenessStatus`: `INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED`
   *(Do NOT assign or display a numeric anomaly score. The UI displays "Not evaluated", never "0" or "Low Risk").*

2. **If at least one engine was evaluated** ($E \neq \emptyset$):
   $$V = \min\left(100.0, \max\left(0.0, \frac{\sum_{i \in E} w_i \cdot S_i}{\sum_{i \in E} w_i} + \sum_{k} \delta_{critical, k}\right)\right)$$
   - `priorityLevel` is assigned based on $V$:
     - $V \in [0.0, 29.99]$: `LOW`
     - $V \in [30.0, 59.99]$: `MODERATE`
     - $V \in [60.0, 79.99]$: `HIGH`
     - $V \in [80.0, 100.0]$: `CRITICAL`

Where:
- $\frac{\sum_{i \in E} w_i \cdot S_i}{\sum_{i \in E} w_i}$ is the normalized, weight-adjusted mean of evaluated anomaly scores (bounded in $[0.0, 100.0]$ points).
- $\delta_{critical, k}$ represents bounded additive penalty adjustments (in points $\in [0.0, 100.0]$) triggered by deterministic integrity violations (e.g., $+25.0$ points when a site photo's perceptual hash matches an unrelated project's image across different work codes).
- The clamping functions $\min(100.0, \max(0.0, \dots))$ mathematically guarantee that the final score $V$ is **always strictly bounded between $0.0$ and $100.0$**.
- **Separation of Missing Evidence**: Missing evidence never silently adds an artificial data-deficiency penalty to $V$, nor does it treat missing engines as zero anomaly risk ($S_i = 0$). Un-evaluated engines are omitted from the denominator normalization $\sum_{i \in E} w_i$, and missing evidence is monitored entirely through $C_{data}$.

### 8.5 Frontend Display Guidance
- When `verificationPriorityScore` is `null` (and `priorityLevel == 'NOT_EVALUATED'`):
  - Badge displays: **"Not evaluated"** (Neutral Grey).
  - Status alert displays: **"Insufficient Evidence — Field Verification Recommended"** (Warning Yellow/Orange).
  - **Never display a score of "0" or classify the project as "Low Risk"**.

---

## 9. Independent Field Inspection & Human-in-the-Loop Workflow [VF / PF]

1. **Independent Field Audits**: Field engineers can conduct and log inspections at any time across the project lifecycle independently of whether an AI risk assessment has been run ($1:N$ on `projects`).
2. **AI-Assisted Mandate Generation**: When a risk assessment is triggered, the system generates a targeted physical audit brief with specific checkpoints and supporting evidence citations.
3. **Optional Association**: Field inspections can be optionally mapped to historical risk assessments via `risk_assessment_inspection_mappings` for post-audit verification.
4. **Audit Outcome Logging**: Findings are logged (`ANOMALY_CONFIRMED`, `DATA_ENTRY_ERROR_RESOLVED`, `ACCEPTABLE_FIELD_VARIATION`, `ROUTINE_INSPECTION`).
5. **Adaptive Recalibration**: Human audit determinations serve as ground truth for ongoing model recalibration.
