# NIRIKSHAN vs eSAKSHI vs MPLADS GUIDELINES (2023) — GAP ANALYSIS MATRIX
**Document ID:** `NIR-GAP-001`  
**Authoritative References:**  
- *Ministry of Statistics and Programme Implementation (MoSPI) — Revised MPLADS Guidelines 2023* (Effective 1st April 2023).  
- *Official eSAKSHI Web Portal Architecture & Published Transparency Specifications* (MoSPI / NIC).  
- *NIRIKSHAN Baseline Repository & Architecture* (`C:\Users\Admin\Downloads\New folder`).  

---

## 1. Executive Summary

This matrix establishes the precise regulatory and technical relationship between the official **MPLADS Scheme Guidelines (2023)**, the Ministry's official operational portal (**eSAKSHI**), and the **NIRIKSHAN Verification-Intelligence Platform**.

### Core Jurisdictional Boundary
- **eSAKSHI** is the primary transaction-processing and fund-flow tracking system of the Government of India. It administers recommendations, administrative sanctions, and vendor payment releases under the Single Nodal Account (SNA) regime.
- **NIRIKSHAN** is an **independent decision-support, evidence-intelligence, and verification-priority platform**. It does NOT replace eSAKSHI, sanctioning authorities, statutory auditors, or District Magistrates. It analyzes multi-source data consistency (recommendations, sanctions, bills, Measurement Books, photographs, GPS coordinates) to highlight records that require prioritized human verification.

---

## 2. MPLADS 12 Permissible Work Categories Reconciliation

The revised 2023 MPLADS Guidelines define 12 broad permissible thematic areas (Chapter 3 & Annexure-I). The software architecture must never artificially limit MPLADS to four categories.

| # | Permissible Thematic Area (MoSPI 2023) | eSAKSHI Category Code | NIRIKSHAN Model Mapping | Frontend Visual Grouping | Canonical Fixture Reference | Status |
|---|---|---|---|---|---|---|
| 1 | **Public / Community Buildings** | `COMM_BLDG` | `COMMUNITY_BUILDINGS` | **Other** (Community Buildings) | Harhua Community Hall (`MPLADS-2024-VNS-005`) | Supported & Reconciled |
| 2 | **Public Conveniences, Safety & Security** | `PUB_CONV` | `COMMUNITY_INFRASTRUCTURE` | **Other** (Public Safety/Lighting) | Cholapur Solar High-Mast (`MPLADS-2024-VNS-004`) | Supported & Reconciled |
| 3 | **Education** | `EDU` | `EDUCATION` | **Education** | Sewapuri Primary School (`MPLADS-2024-VNS-002`) | Supported & Reconciled |
| 4 | **Public Health & Family Welfare** | `HLTH` | `HEALTH` | **Health** | Baseline count: 0 (verified dynamic calculation) | Supported & Reconciled |
| 5 | **Drinking Water & Sanitation** | `DRK_WTR` | `DRINKING_WATER` | **Drinking Water** | Rohania Solar Tube Well (`MPLADS-2024-VNS-003`) | Supported & Reconciled |
| 6 | **Irrigation, Drainage & Flood Control** | `IRR_DRN` | `AGRICULTURE_WATER` | **Other** (Irrigation) | Dynamic projection via `isOtherCategory()` | Supported & Reconciled |
| 7 | **Animal Husbandry, Dairy & Fisheries** | `ANM_HUSB` | `ANIMAL_HUSBANDRY` | **Other** (Animal Husbandry) | Dynamic projection via `isOtherCategory()` | Supported & Reconciled |
| 8 | **Agriculture & Farmer Welfare** | `AGRI_WLF` | `AGRICULTURE` | **Other** (Agriculture) | Dynamic projection via `isOtherCategory()` | Supported & Reconciled |
| 9 | **Energy Supply & Distribution** | `ENGY_DIST` | `ENERGY` | **Other** (Energy) | Dynamic projection via `isOtherCategory()` | Supported & Reconciled |
| 10 | **Railways, Roads, Bridges & Pathways** | `RDS_BRDG` | `ROADS` | **Roads** | Baragaon CC Road (`MPLADS-2024-VNS-001`) | Supported & Reconciled |
| 11 | **Environment, Wildlife, Forests & Natural Resources** | `ENV_FOR` | `ENVIRONMENT` | **Other** (Environment) | Dynamic projection via `isOtherCategory()` | Supported & Reconciled |
| 12 | **Public Recreational Facilities, Sports & Parks** | `SPRT_REC` | `SPORTS_RECREATION` | **Other** (Sports & Recreation) | Dynamic projection via `isOtherCategory()` | Supported & Reconciled |

---

## 3. End-to-End Scheme Lifecycle Gap Matrix

| Requirement | Official Source (2023 Guidelines) | eSAKSHI Capability | NIRIKSHAN Evidence | Implementation Status | Actual Gap | Priority | Recommended Architectural Solution |
|---|---|---|---|---|---|---|---|
| **MP Recommendation Logging** | Sec 2.1 — MP recommends eligible works through eSAKSHI portal | MP login, e-sign recommendation, priority marking | `MPRepository.java`, `ProjectSummaryDto.recommendedDate` | Implemented and verified | Detailed eSAKSHI dispatch payload ingestion | Medium | Implement automated eSAKSHI recommendation import adapter |
| **Nodal District Feasibility Review** | Sec 2.3 — District Authority examines technical/financial feasibility | District Planning Office feasibility report upload | `DistrictAuthorityRepository.java`, `ProjectGeographicScope.java` | Implemented and verified | Tracking inter-district transfers for Rajya Sabha MPs | Low | Add Nodal-to-Implementing District transfer state tracking |
| **Administrative Sanction Issuance** | Sec 2.6 — District Authority issues formal sanction order within 45 days | Digital sanction order generation, unique work code assignment | `SanctionOrderRepository.java`, `workCode` index, `sanctionDate` | Implemented and verified | None; sanction order references preserved | Complete | Maintain unique workCode indexing in database |
| **Implementing Agency Selection** | Sec 2.8 — District Authority designates capable Panchayati Raj or State agency | Agency registration, PFMS vendor mapping | `ImplementingAgencyRepository.java`, `ImplementingAgency.java` | Implemented and verified | Multiple co-executing agencies for large projects | Low | Ensure 1-to-many relationship in `ImplementingAgency` entity |
| **Work Order & Contract Execution** | Sec 2.9 — Implementing Agency issues work order within 30 days of sanction | Tender notice reference, work order date and amount | `WorkOrderRepository.java`, `WorkOrder.java` | Implemented and verified | None; stores estimated vs contract cost | Complete | Maintain cost divergence check in Cost Anomaly Engine |
| **Measurement Book (MB) Entry** | Sec 4.2 — Physical measurements recorded by Technical Officer in MB | Milestone measurement sheets, scanned MB entries | `MeasurementBookRepository.java`, `MbEntryRepository.java` | Implemented and verified | OCR extraction of handwritten rough MB notes | Medium | Ingest structured MB item measurements via Document Intelligence |
| **Milestone Bill Verification** | Sec 4.3 — Contractor bills verified against recorded MB items | Bill submission, tax invoices, deduction tracking | `MilestoneBillRepository.java`, `BillItemRepository.java` | Implemented and verified | Automatic reconciliation of GST/TDS tax deductions | Medium | Ingest gross bill vs net payable breakdown |
| **Payment Voucher & Fund Release** | Sec 4.4 — Fund released directly through SNA account to vendor | Public Financial Management System (PFMS) integration | `PaymentVoucherRepository.java`, `PaymentVoucher.java` | Implemented and verified | Payment record alone treated as verified completion | High | Disconnect payment release from physical verification status |
| **Stage-wise Physical Progress** | Sec 5.1 — Implementing Agency reports physical progress % | Web/mobile form for Foundation, Superstructure, Finishing | `reportedPhysicalProgressPct`, `stageName` | Implemented and verified | Agency self-reporting may diverge from site reality | High | Highlight physical-vs-spend divergence via Progress-Expenditure Engine |
| **Photographic Evidence Capture** | Sec 5.3 — Geotagged photographs mandatory before, during, and after work | Mobile app upload with embedded GPS coordinates | `ProjectPhotoRepository.java`, `FileValidationService.java` | Implemented and verified | Photo reuse across different works or duplicate uploads | High | Enforce image hash deduplication & EXIF offset calculation |
| **Mandatory Field Inspections** | Sec 6.1 — District Authority must inspect at least 10% of works; Executive Officers 100% | Inspection schedule, digital inspection diary | `FieldInspectionReportRepository.java`, `FieldInspectionService.java` | Implemented and verified | Inspection coverage tracking across entire district | High | Implement District Inspection Coverage Monitor in Reviewer Dashboard |
| **Completion Marking & Handover** | Sec 6.4 — Work marked complete, formal asset handover to User Agency | Completion certificate upload, asset transfer declaration | `actualCompletionDate`, `ProjectDossierDto.completion` | Implemented and verified | Post-handover asset maintenance and register entry | Medium | Ingest User Agency asset register serial number |
| **Utilization Certificate (UC)** | Sec 6.6 — Final UC submitted to MoSPI for subsequent installment releases | Form GFR 12-C digital generation and signature | `ProjectMasterDto`, `SanctionOrder.utilizationCertificate` | Implemented and verified | Automatic GFR 12-C reconciliation with PFMS ledger | Medium | Add UC status validator in Financial Reconciliation Engine |
| **Public Information Boards** | Sec 7.2 — Permanent display board installed on site with MP name & cost | Photograph of installed board required for completion | `PhotoEvidenceDto.caption`, `stageName = FINISHING` | Implemented and verified | OCR verification of board text (MP name, work code, cost) | Low | Add public board text template checker in Document Intelligence |

---

## 4. Financial Reconciliation Disconnects in Official Records

A crucial finding of this gap analysis is that **vendor payments released through eSAKSHI/PFMS do not inherently prove physical asset existence or structural compliance**.

| Financial Stage | Official Meaning in eSAKSHI | Common Analytical Misconception | NIRIKSHAN Intelligence Safeguard |
|---|---|---|---|
| **Sanctioned Amount** | Ceiling authorization of public funds for the work | Assumed to be cash already disbursed | Treated as upper fiscal boundary; variations trigger Cost Anomaly alerts |
| **Work Order Value** | Contractual commitment between Agency and Vendor | Assumed to match the sanction amount | Reconciled against sanction; savings (>10%) or escalation (>0%) highlighted |
| **Cumulative Expenditure** | Fund transfer released to contractor bank account | Assumed to equal verified physical progress | Reconciled against reported physical progress; divergences >20% trigger Engine 3 alert |
| **Measurement Book Value** | Legally binding engineering measurement of work in situ | Treated as optional paperwork | Required as primary evidence base for contractor bill authorization |
| **Utilization Certificate** | Formal statutory certification that funds were spent on object | Proof of project quality or defect-free completion | Tracked as procedural compliance milestone; does not replace field audit |

---

## 5. Strategic Integration Principles

1. **Complimentary Decision Support:** NIRIKSHAN functions as an audit and risk-prioritization lens over eSAKSHI data, never as an alternative transaction gateway.
2. **Fail-Closed Evidence Model:** Missing data (e.g. absent GPS tags, unuploaded MB sheets) is classified as **Data Incompleteness (low DCI)** rather than an automatic fraud allegation.
3. **Audited Provenance:** Every financial figure, progress percentage, and photograph in NIRIKSHAN preserves an immutable pointer to its original source record, upload date, and submitting authority.
