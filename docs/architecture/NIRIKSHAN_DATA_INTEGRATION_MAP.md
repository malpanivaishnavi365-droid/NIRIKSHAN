# NIRIKSHAN — MULTI-SOURCE DATA INTEGRATION & INGESTION ARCHITECTURE
**Document ID:** `NIR-INT-001`  
**Execution Date:** 2026-11-29  
**Integration Boundary:** Government Data Integration, Non-Scraping Compliance & Source Provenance  

---

## 1. Multi-Source Integration Architecture

NIRIKSHAN integrates data across five authorized pipelines, enforcing strict legal compliance, security boundaries, and provenance tracking:

```
┌─────────────────────────────────┐       ┌─────────────────────────────────┐
│     eSAKSHI Public Portal       │       │    Authorized MoSPI Ingestion   │
│  (Published Progress & Sanction)│       │   (SNA Ledgers & PFMS Disburse) │
└────────────────┬────────────────┘       └────────────────┬────────────────┘
                 │                                         │
                 ▼                                         ▼
┌───────────────────────────────────────────────────────────────────────────┐
│              NIRIKSHAN INGESTION & DATA PROVENANCE ADAPTER                │
│       - Validates source digital signatures and batch timestamps          │
│       - Resolves Work Code identifiers against state geographic registry   │
│       - Computes cryptographic SHA-256 evidence digests                   │
└─────────────────────────────────────┬─────────────────────────────────────┘
                                      │
       ┌──────────────────────────────┼──────────────────────────────┐
       ▼                              ▼                              ▼
┌──────────────┐              ┌──────────────┐              ┌────────────────┐
│ Implementing │              │    Field     │              │   NIRIKSHAN    │
│    Agency    │              │  Inspection  │              │ Canonical Data │
│ (MB & Bills) │              │  (Geotags)   │              │ (Ground Truth) │
└──────────────┘              └──────────────┘              └────────────────┘
```

---

## 2. Ingestion Channel Specifications

| Channel Identifier | Channel Description | Data Elements Provided | Ingestion Protocol | Update Cadence | Security & Provenance Controls |
|---|---|---|---|---|---|
| `CH-01: eSAKSHI-PUB` | Official eSAKSHI Public Transparency Feeds | Work code, sanctioned amount, broad category, district/block, agency name, reported progress % | HTTPS REST / Open Government Data JSON | Nightly batch synchronization | Read-only; signed API tokens; public fields only |
| `CH-02: MOSPI-AUTH` | Authorized Ministry Single Nodal Account (SNA) Data | Release order numbers, PFMS voucher references, treasury transfer timestamps, GFR 12-C UCs | Authenticated Mutual TLS (mTLS) API / Secure S3 Bucket | Real-time event webhook | Scoped to authorized government credentials |
| `CH-03: AGENCY-MB` | Implementing Agency Technical Uploads | Scanned Measurement Books, technical drawings, milestone contractor tax invoices | Secure Web Multipart Upload (`/api/v1/evidence/upload`) | Milestone trigger (foundation, superstructure, finishing) | Antivirus scan, MIME validation, 10MB limit |
| `CH-04: FIELD-MOBILE`| Authorized Field Inspector Mobile Interface | Live geotagged inspection photographs, camera azimuth, physical inspection checklist notes | Authenticated JWT REST (`POST /api/v1/inspections`) | Real-time from site | Device certificate, EXIF extraction, tamper check |
| `CH-05: NIRIKSHAN-REF`| Ground-Truth Canonical Baseline Registry | Verified geographic boundaries, district envelopes, standard cost schedules (DSR) | PostgreSQL database migrations (`V1`, `V2`) | Managed deployment release | Immutable historical seeders |

---

## 3. Strict Prohibitions & Compliance Safeguards

1. **Zero Unsanctioned Web Scraping:** NIRIKSHAN never executes unauthenticated or reverse-engineered scraping against eSAKSHI private endpoints, avoiding load degradation on national infrastructure.
2. **Cryptographic Provenance Guarantee:** Every evidence item records `source_system`, `source_import_batch_id`, `created_at`, `submitted_by_user_id`, and `file_hash_sha256`.
3. **No Overwrite Policy:** Historical evidence is append-only. When an implementing agency submits a revised estimate or amended progress figure, a new version record is generated while preserving the previous entry for audit traceability.
