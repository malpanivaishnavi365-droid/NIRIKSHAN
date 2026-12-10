# NIRIKSHAN — COMPREHENSIVE DATA DICTIONARY
**Document ID:** `NIR-ARC-001`  
**Standard:** Open Government Data (OGD) & Enterprise Architecture Standard  
**System Target:** NIRIKSHAN Core Platform & eSAKSHI Integration  

---

## 1. Project Master & Identification Attributes

| Field Name | Description & Meaning | Source Authority | Data Type | Mandatory | Publicly Publishable | Available in eSAKSHI Public | Auth Required | Missing Value Representation | AI Engine Consumer |
|---|---|---|---|---|---|---|---|---|---|
| `id` | Internal immutable UUID | NIRIKSHAN System | `UUID` / `CHAR(36)` | YES | NO (internal) | NO | YES | N/A | Orchestrator, All |
| `workCode` | Official unique work identifier (e.g. `MPLADS-2024-VNS-001`) | District Authority / eSAKSHI | `VARCHAR(64)` | YES | YES | YES | NO | N/A | Engine 1 (Similarity) |
| `title` | Formal sanctioned title of the development work | District Sanction Order | `VARCHAR(500)` | YES | YES | YES | NO | N/A | Engine 1 (Similarity) |
| `description` | Detailed scope of work, technical specifications & site | Implementing Agency Estimate | `TEXT` | NO | YES | PARTIAL | NO | `null` / empty string | Engine 1 (NLP), Engine 2 |
| `workCategory` | Broad MPLADS permissible category code (1 of 12) | MoSPI Guidelines / eSAKSHI | `VARCHAR(64)` | YES | YES | YES | NO | N/A | Engine 1, Engine 2 |
| `state` | State or Union Territory name (e.g. `Uttar Pradesh`) | eSAKSHI Master | `VARCHAR(100)` | YES | YES | YES | NO | N/A | RBAC Guard, All |
| `district` | Administrative District (e.g. `Varanasi`, `Gorakhpur`) | District Administration | `VARCHAR(100)` | YES | YES | YES | NO | N/A | RBAC Guard, All |
| `blockTehsil` | Sub-district administrative division (Block / Tehsil) | District Planning Office | `VARCHAR(100)` | NO | YES | YES | NO | `null` / `"N/A"` | Engine 1, GIS |
| `villageTown` | Village, Gram Panchayat, or Urban Locality | Implementing Agency Survey | `VARCHAR(150)` | NO | YES | YES | NO | `null` / `"N/A"` | Engine 1, GIS |
| `locationDescription` | Specific landmark or site boundary text | Site Feasibility Report | `VARCHAR(500)` | NO | YES | NO | NO | `null` | Engine 1 (Similarity) |
| `latitude` | Official site latitude in decimal degrees (WGS84) | Formal Sanction Survey | `NUMERIC(9, 6)` | NO | YES | PARTIAL | NO | `null` | Engine 1, Engine 4, GIS |
| `longitude` | Official site longitude in decimal degrees (WGS84) | Formal Sanction Survey | `NUMERIC(9, 6)` | NO | YES | PARTIAL | NO | `null` | Engine 1, Engine 4, GIS |
| `status` | Execution lifecycle state (`SANCTIONED`, `IN_PROGRESS`, `COMPLETED`) | Implementing Agency / District | `VARCHAR(32)` | YES | YES | YES | NO | N/A | Engine 5 (Delay) |

---

## 2. Financial & Milestone Records

| Field Name | Description & Meaning | Source Authority | Data Type | Mandatory | Publicly Publishable | Available in eSAKSHI Public | Auth Required | Missing Value Representation | AI Engine Consumer |
|---|---|---|---|---|---|---|---|---|---|
| `sanctionedAmount` | Upper fiscal ceiling authorized by District Authority | Formal Sanction Order | `NUMERIC(14, 2)` | YES | YES | YES | NO | N/A | Engine 2, Engine 3 |
| `estimatedCost` | Preliminary detailed engineering estimate (DPR) | Implementing Agency | `NUMERIC(14, 2)` | NO | NO | NO | YES | `null` | Engine 2 (Cost Anomaly) |
| `workOrderAmount` | Agreed contract value executed with vendor/contractor | Work Order / Agreement | `NUMERIC(14, 2)` | NO | NO | NO | YES | `null` | Engine 2, Engine 3 |
| `cumulativeExpenditure` | Total fund releases transferred from SNA account | PFMS / Treasury | `NUMERIC(14, 2)` | YES | YES | YES | NO | `0.00` | Engine 3 (Progress-Spend) |
| `reportedPhysicalProgressPct` | Agency-reported physical execution percentage (0–100%) | Monthly Progress Report | `NUMERIC(5, 2)` | YES | YES | YES | NO | `0.00` | Engine 3, Engine 5 |
| `mbNumber` | Measurement Book serial identifier | Technical Officer in charge | `VARCHAR(64)` | NO | NO | NO | YES | `null` | Financial Recon, DCI |
| `billNumber` | Contractor milestone invoice identifier | Contractor / Executing Agency | `VARCHAR(64)` | NO | NO | NO | YES | `null` | Financial Recon, DCI |
| `voucherNumber` | SNA payment release voucher reference | PFMS Single Nodal Agency | `VARCHAR(64)` | NO | NO | NO | YES | `null` | Financial Recon, DCI |

---

## 3. Timeline & Milestone Dates

| Field Name | Description & Meaning | Source Authority | Data Type | Mandatory | Publicly Publishable | Available in eSAKSHI Public | Auth Required | Missing Value Representation | AI Engine Consumer |
|---|---|---|---|---|---|---|---|---|---|
| `recommendedDate` | Date Member of Parliament recommended work | MP Office via eSAKSHI | `DATE` | NO | YES | YES | NO | `null` | Engine 5 (Delay) |
| `sanctionDate` | Date formal administrative sanction order was signed | District Authority | `DATE` | YES | YES | YES | NO | N/A | Engine 5 (Delay) |
| `workOrderDate` | Date work order was awarded to executing agency/vendor | Implementing Agency | `DATE` | NO | NO | NO | YES | `null` | Engine 5 (Delay) |
| `stipulatedCompletionDate` | Contractually agreed completion deadline | Sanction Order / Agreement | `DATE` | NO | NO | NO | YES | `null` | Engine 5 (Delay) |
| `actualCompletionDate` | Date completion certificate was officially recorded | District Authority / Agency | `DATE` | NO | YES | YES | NO | `null` | Engine 5 (Delay) |

---

## 4. Photographic & Field Evidence Attributes

| Field Name | Description & Meaning | Source Authority | Data Type | Mandatory | Publicly Publishable | Available in eSAKSHI Public | Auth Required | Missing Value Representation | AI Engine Consumer |
|---|---|---|---|---|---|---|---|---|---|
| `photoUrl` | Vault URI of the verified inspection photograph | Evidence Vault Storage | `VARCHAR(1000)` | YES | YES | YES | NO | N/A | Engine 4 (Visual) |
| `fileHashSha256` | SHA-256 cryptographic digest of image bytes | File Validation Service | `CHAR(64)` | YES | NO | NO | YES | N/A | Engine 4 (Deduplication) |
| `capturedAt` | ISO 8601 timestamp extracted from EXIF header | Camera Device Sensor | `TIMESTAMP` | NO | YES | NO | NO | `null` ("Recorded on site") | Engine 4 (Chronology) |
| `photoLatitude` | Embedded EXIF GPS latitude of camera position | Camera GPS Sensor | `NUMERIC(9, 6)` | NO | YES | NO | NO | `null` ("GPS Unavailable") | Engine 4 (Displacement) |
| `photoLongitude` | Embedded EXIF GPS longitude of camera position | Camera GPS Sensor | `NUMERIC(9, 6)` | NO | YES | NO | NO | `null` ("GPS Unavailable") | Engine 4 (Displacement) |
| `azimuthDegrees` | Compass bearing of camera orientation ($0^\circ–360^\circ$) | Device Magnetometer | `INTEGER` | NO | YES | NO | NO | `null` | Engine 4 (Orientation) |
| `stageName` | Execution milestone stage (`FOUNDATION`, `SUPERSTRUCTURE`, `FINISHING`) | Field Inspector | `VARCHAR(64)` | YES | YES | YES | NO | `"FIELD"` | Engine 4 (Stage Check) |

---

## 5. AI Risk & Decision-Support Attributes (Internal Only)

| Field Name | Description & Meaning | Source Authority | Data Type | Mandatory | Publicly Publishable | Available in eSAKSHI Public | Auth Required | Missing Value Representation | Consumer Tier |
|---|---|---|---|---|---|---|---|---|---|
| `vpsScore` | Verification Priority Score (0–100) | AI Scoring Orchestrator | `NUMERIC(5, 2)` | NO | **STRICTLY NO** | NO | YES (Internal) | `null` | Admin, Analyst, Reviewer |
| `priorityLevel` | Priority classification (`LOW`, `MODERATE`, `HIGH`, `CRITICAL`) | AI Scoring Orchestrator | `VARCHAR(16)` | NO | **STRICTLY NO** | NO | YES (Internal) | `null` | Admin, Analyst, Reviewer |
| `dciScore` | Data Completeness Index (0.00–1.00) | AI Scoring Orchestrator | `NUMERIC(3, 2)` | NO | **STRICTLY NO** | NO | YES (Internal) | `null` | Admin, Analyst, Reviewer |
| `engineFindings` | JSON array of detailed findings per engine | AI Engines 1–5 | `JSONB` | NO | **STRICTLY NO** | NO | YES (Internal) | `[]` | Internal Reviewers |
