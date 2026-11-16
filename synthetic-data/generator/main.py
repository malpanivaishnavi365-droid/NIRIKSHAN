"""NIRIKSHAN Synthetic Data Generator.

Generates deterministic, synthetic MPLADS-style project records and AI assessment request payloads.
All records are explicitly marked as synthetic and do not use real personal data.
"""

import argparse
import datetime
import hashlib
import json
import os
import random
import sys
import uuid
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

# Stable deterministic UUID namespace for NIRIKSHAN synthetic fixtures
NIRIKSHAN_NAMESPACE = uuid.UUID("e24c5381-54b9-4d62-9f17-b67812836235")


def deterministic_uuid(seed: int, entity_type: str, key: str) -> str:
    """Produces a deterministic, valid RFC 4122 v5 UUID based on seed and entity key."""
    name = f"{seed}:{entity_type}:{key}"
    return str(uuid.uuid5(NIRIKSHAN_NAMESPACE, name))


def deterministic_hash(seed: int, entity_type: str, key: str) -> str:
    """Produces a deterministic 64-character hex hash simulating SHA-256 evidence digests."""
    raw = f"{seed}:{entity_type}:{key}:synthetic_digest".encode("utf-8")
    return hashlib.sha256(raw).hexdigest()


class SyntheticDataGenerator:
    """Generates reproducible, synthetic MPLADS project datasets."""

    def __init__(self, seed: int = 42):
        self.seed = seed
        self.rnd = random.Random(seed)

    def generate_all(self) -> Dict[str, List[Dict[str, Any]]]:
        """Generates all 5 projects and their interconnected relational fixture sets."""
        # 1. Generate constituency & administrative references
        constituency_id = deterministic_uuid(self.seed, "constituency", "varanasi_cantt")
        mp_id = deterministic_uuid(self.seed, "mp", "fictional_mp_vns")
        district_authority_id = deterministic_uuid(self.seed, "authority", "dm_varanasi")
        implementing_agency_id = deterministic_uuid(self.seed, "agency", "up_pwd_cd1_vns")

        # 2. Project definitions (5 distinct civil works)
        project_templates = [
            {
                "index": 1,
                "work_code": "MPLADS-2024-VNS-001",
                "title": "Construction of CC Road and side drain from Main Chowk to Panchayat Bhavan in Village Baragaon",
                "description": "500-meter concrete road with M20 nominal mix and RCC box drain in village Baragaon, Varanasi.",
                "work_category": "ROADS",
                "village_town": "Baragaon",
                "block_tehsil": "Pindra",
                "latitude": 25.4851,
                "longitude": 82.8122,
                "sanctioned_amount": 1500000.0,
                "cumulative_expenditure": 1200000.0,
                "latest_bill_claimed_amount": 450000.0,
                "claimed_milestone_pct": 80.0,
                "sanction_date": "2024-04-15",
                "stipulated_completion_date": "2024-11-30",
                "contractor_ref": "ven-rec-8821",
                "contractor_name": "Kashi Civil Infrastructure Works (Fictional)",
                "contractor_active_works": 9,
                "contractor_delay_avg": 45.2,
                "contractor_defect_notices": 2,
                "sor_code": "PWD-ROAD-CC-04",
                "sor_desc": "Cement Concrete 1:2:4 M20 grade nominal mix road pavement",
                "sor_grade": "M20_CONCRETE",
                "quantity": 320.5,
                "unit": "cum",
                "claimed_rate": 5800.0,
                "mean_rate": 4920.0,
                "std_rate": 310.5,
                "sample_count": 142,
                "photo_stage": "SUPERSTRUCTURE",
                "photo_lat_offset": 0.0001,
                "photo_lon_offset": 0.0001,
                "duplicate_candidate": {
                    "cand_id": "proj-cand-vns-9021",
                    "work_code": "MPLADS-2022-VNS-0118",
                    "title": "Pavement of CC road near Baragaon Panchayat Ghar",
                    "description": "350m concrete road work near Panchayat Ghar Baragaon",
                    "work_category": "ROADS",
                    "latitude": 25.4854,
                    "longitude": 82.8126,
                    "sanction_year": 2022,
                },
            },
            {
                "index": 2,
                "work_code": "MPLADS-2024-VNS-002",
                "title": "Installation of Solar High-Mast Street Lighting System at Public Crossings in Village Cholapur",
                "description": "Supply, installation, and commissioning of 12-meter octagonal high-mast solar lighting system with battery backup.",
                "work_category": "COMMUNITY_INFRASTRUCTURE",
                "village_town": "Cholapur",
                "block_tehsil": "Cholapur",
                "latitude": 25.4389,
                "longitude": 83.0512,
                "sanctioned_amount": 950000.0,
                "cumulative_expenditure": 475000.0,
                "latest_bill_claimed_amount": 475000.0,
                "claimed_milestone_pct": 50.0,
                "sanction_date": "2024-05-10",
                "stipulated_completion_date": "2024-10-15",
                "contractor_ref": "ven-rec-4102",
                "contractor_name": "Purvanchal Urja Solutions (Fictional)",
                "contractor_active_works": 3,
                "contractor_delay_avg": 12.0,
                "contractor_defect_notices": 0,
                "sor_code": "ELEC-SOLAR-HM-02",
                "sor_desc": "High mast solar LED lighting tower complete with luminaire",
                "sor_grade": "COMMERCIAL_SOLAR",
                "quantity": 12.0,
                "unit": "nos",
                "claimed_rate": 45000.0,
                "mean_rate": 44200.0,
                "std_rate": 1800.0,
                "sample_count": 86,
                "photo_stage": "FOUNDATION",
                "photo_lat_offset": 0.0,
                "photo_lon_offset": 0.0,
                "duplicate_candidate": None,
            },
            {
                "index": 3,
                "work_code": "MPLADS-2024-VNS-003",
                "title": "Construction of Additional Community Hall & Library at Gram Panchayat Harhua",
                "description": "Multi-purpose community center with reading room, tiled flooring, electrification, and dual sanitation units.",
                "work_category": "COMMUNITY_BUILDINGS",
                "village_town": "Harhua",
                "block_tehsil": "Harhua",
                "latitude": 25.3812,
                "longitude": 82.9145,
                "sanctioned_amount": 2200000.0,
                "cumulative_expenditure": 1980000.0,
                "latest_bill_claimed_amount": 660000.0,
                "claimed_milestone_pct": 90.0,
                "sanction_date": "2024-03-01",
                "stipulated_completion_date": "2024-09-30",
                "contractor_ref": "ven-rec-5519",
                "contractor_name": "Ganga Builders & Erectors (Fictional)",
                "contractor_active_works": 5,
                "contractor_delay_avg": 24.5,
                "contractor_defect_notices": 1,
                "sor_code": "BLDG-BRICK-MAS-01",
                "sor_desc": "First class fly-ash brick masonry in cement mortar 1:6",
                "sor_grade": "CLASS_1_BRICK",
                "quantity": 185.0,
                "unit": "cum",
                "claimed_rate": 4900.0,
                "mean_rate": 4850.0,
                "std_rate": 210.0,
                "sample_count": 210,
                "photo_stage": "FINISHING",
                "photo_lat_offset": 0.0002,
                "photo_lon_offset": -0.0001,
                "duplicate_candidate": None,
            },
            {
                "index": 4,
                "work_code": "MPLADS-2024-VNS-004",
                "title": "Establishment of Deep Tube Well and Solar Piped Drinking Water Supply Unit in Village Rohania",
                "description": "Drilling of 150mm diameter deep tube well, installation of submersible pump, 5000L staging tank, and distribution pipeline.",
                "work_category": "DRINKING_WATER",
                "village_town": "Rohania",
                "block_tehsil": "Kashi Vidyapeeth",
                "latitude": 25.2678,
                "longitude": 82.9034,
                "sanctioned_amount": 1350000.0,
                "cumulative_expenditure": 675000.0,
                "latest_bill_claimed_amount": 675000.0,
                "claimed_milestone_pct": 50.0,
                "sanction_date": "2024-06-01",
                "stipulated_completion_date": "2024-12-15",
                "contractor_ref": "ven-rec-2983",
                "contractor_name": "Jal Shakti Hydrology Contracts (Fictional)",
                "contractor_active_works": 2,
                "contractor_delay_avg": 5.0,
                "contractor_defect_notices": 0,
                "sor_code": "WATER-TUBE-DEEP-03",
                "sor_desc": "Drilling bore hole 150mm dia by DTH rig in rocky strata",
                "sor_grade": "DEEP_AQUIFER",
                "quantity": 120.0,
                "unit": "m",
                "claimed_rate": 3200.0,
                "mean_rate": 3150.0,
                "std_rate": 180.0,
                "sample_count": 94,
                "photo_stage": "FOUNDATION",
                "photo_lat_offset": 0.0001,
                "photo_lon_offset": 0.0,
                "duplicate_candidate": None,
            },
            {
                "index": 5,
                "work_code": "MPLADS-2024-VNS-005",
                "title": "Construction of 2 Additional Classrooms and Toilet Block at Primary School, Village Sewapuri",
                "description": "RCC framed school building block with ramp, green board, electrification, and child-friendly sanitation facilities.",
                "work_category": "EDUCATION",
                "village_town": "Sewapuri",
                "block_tehsil": "Sewapuri",
                "latitude": 25.3214,
                "longitude": 82.7845,
                "sanctioned_amount": 1800000.0,
                "cumulative_expenditure": 1800000.0,
                "latest_bill_claimed_amount": 540000.0,
                "claimed_milestone_pct": 100.0,
                "sanction_date": "2024-01-15",
                "stipulated_completion_date": "2024-08-31",
                "contractor_ref": "ven-rec-6114",
                "contractor_name": "Varanasi Vidya Construction Co (Fictional)",
                "contractor_active_works": 4,
                "contractor_delay_avg": 18.0,
                "contractor_defect_notices": 0,
                "sor_code": "BLDG-RCC-ROOF-05",
                "sor_desc": "Reinforced cement concrete 1:1.5:3 in suspended floors and roofs",
                "sor_grade": "RCC_M20",
                "quantity": 95.0,
                "unit": "cum",
                "claimed_rate": 6800.0,
                "mean_rate": 6650.0,
                "std_rate": 280.0,
                "sample_count": 165,
                "photo_stage": "COMPLETED",
                "photo_lat_offset": 0.0,
                "photo_lon_offset": 0.0,
                "duplicate_candidate": None,
            },
        ]

        # Collection containers
        projects: List[Dict[str, Any]] = []
        measurement_books: List[Dict[str, Any]] = []
        mb_entries: List[Dict[str, Any]] = []
        bills: List[Dict[str, Any]] = []
        bill_mb_item_mappings: List[Dict[str, Any]] = []
        evidence_records: List[Dict[str, Any]] = []
        field_inspection_reports: List[Dict[str, Any]] = []
        assessment_requests: List[Dict[str, Any]] = []

        for tmpl in project_templates:
            idx = tmpl["index"]
            project_id = deterministic_uuid(self.seed, "project", str(idx))
            contractor_id = deterministic_uuid(self.seed, "contractor", tmpl["contractor_ref"])

            # -------------------------------------------------------------
            # 1. Project Entity Record
            # -------------------------------------------------------------
            project_record = {
                "id": project_id,
                "workCode": tmpl["work_code"],
                "title": tmpl["title"],
                "description": tmpl["description"],
                "workCategory": tmpl["work_category"],
                "constituencyId": constituency_id,
                "mpId": mp_id,
                "districtAuthorityId": district_authority_id,
                "implementingAgencyId": implementing_agency_id,
                "contractorId": contractor_id,
                "location": {
                    "latitude": tmpl["latitude"],
                    "longitude": tmpl["longitude"],
                    "locationPrecision": "EXACT_GPS",
                    "villageTown": tmpl["village_town"],
                    "blockTehsil": tmpl["block_tehsil"],
                    "district": "Varanasi",
                    "state": "Uttar Pradesh",
                },
                "financials": {
                    "estimatedCost": tmpl["sanctioned_amount"],
                    "sanctionedAmount": tmpl["sanctioned_amount"],
                    "cumulativeExpenditure": tmpl["cumulative_expenditure"],
                },
                "dates": {
                    "recommendedDate": "2024-02-10",
                    "sanctionDate": tmpl["sanction_date"],
                    "workOrderDate": "2024-05-01",
                    "stipulatedCompletionDate": tmpl["stipulated_completion_date"],
                    "actualCompletionDate": tmpl["stipulated_completion_date"] if tmpl["claimed_milestone_pct"] == 100.0 else None,
                },
                "reportedPhysicalProgressPct": tmpl["claimed_milestone_pct"],
                "status": "COMPLETED" if tmpl["claimed_milestone_pct"] == 100.0 else "IN_PROGRESS",
                "isSynthetic": True,
                "provenance": "NIRIKSHAN_SYNTHETIC_GENERATOR_V1",
            }
            projects.append(project_record)

            # -------------------------------------------------------------
            # 2. Evidence Records (MB scan, bill document, site photo)
            # -------------------------------------------------------------
            ev_mb_id = deterministic_uuid(self.seed, "evidence", f"mb_scan_{idx}")
            ev_mb_record = {
                "id": ev_mb_id,
                "projectId": project_id,
                "evidenceType": "MB_PAGE_SCAN",
                "sourceType": "STATE_PWD_E_MB",
                "sourceReferenceId": f"eMB-REF-{idx}-P14",
                "recordDate": tmpl["sanction_date"],
                "ingestionTimestamp": f"{tmpl['sanction_date']}T10:00:00Z",
                "recorderActorRef": f"je-actor-{idx}01",
                "documentReferenceUri": f"vault://evidence/{project_id}/mb_page_{idx}.pdf",
                "sha256Hash": deterministic_hash(self.seed, "evidence_mb", str(idx)),
                "fileMimeType": "application/pdf",
                "fileSizeBytes": 452810,
                "verificationStatus": "VERIFIED",
                "isSynthetic": True,
            }
            evidence_records.append(ev_mb_record)

            ev_bill_id = deterministic_uuid(self.seed, "evidence", f"bill_doc_{idx}")
            ev_bill_record = {
                "id": ev_bill_id,
                "projectId": project_id,
                "evidenceType": "BILL_DOCUMENT",
                "sourceType": "TREASURY_FEED",
                "sourceReferenceId": f"VOUCHER-PFMS-{idx}09",
                "recordDate": tmpl["stipulated_completion_date"],
                "ingestionTimestamp": f"{tmpl['stipulated_completion_date']}T14:30:00Z",
                "recorderActorRef": f"ae-actor-{idx}02",
                "documentReferenceUri": f"vault://evidence/{project_id}/bill_voucher_{idx}.pdf",
                "sha256Hash": deterministic_hash(self.seed, "evidence_bill", str(idx)),
                "fileMimeType": "application/pdf",
                "fileSizeBytes": 284100,
                "verificationStatus": "VERIFIED",
                "isSynthetic": True,
            }
            evidence_records.append(ev_bill_record)

            photo_lat = tmpl["latitude"] + tmpl["photo_lat_offset"]
            photo_lon = tmpl["longitude"] + tmpl["photo_lon_offset"]
            ev_photo_id = deterministic_uuid(self.seed, "evidence", f"photo_{idx}")
            ev_photo_record = {
                "id": ev_photo_id,
                "projectId": project_id,
                "evidenceType": "PHOTO",
                "sourceType": "MOBILE_FIELD_CAPTURE",
                "sourceReferenceId": f"IMG-STAGE-{idx}A",
                "recordDate": tmpl["stipulated_completion_date"],
                "ingestionTimestamp": f"{tmpl['stipulated_completion_date']}T11:20:00Z",
                "recorderActorRef": f"je-actor-{idx}01",
                "documentReferenceUri": f"vault://evidence/{project_id}/site_stage_{idx}.jpg",
                "sha256Hash": deterministic_hash(self.seed, "evidence_photo", str(idx)),
                "fileMimeType": "image/jpeg",
                "fileSizeBytes": 1845200,
                "verificationStatus": "VERIFIED",
                "metadata": {
                    "claimedStage": tmpl["photo_stage"],
                    "pHash": deterministic_hash(self.seed, "phash", str(idx))[:16],
                    "exifLatitude": photo_lat,
                    "exifLongitude": photo_lon,
                    "captureTimestamp": f"{tmpl['stipulated_completion_date']}T11:15:00Z",
                },
                "isSynthetic": True,
            }
            evidence_records.append(ev_photo_record)

            # -------------------------------------------------------------
            # 3. Measurement Book (MB) & MB Entries
            # -------------------------------------------------------------
            mb_id = deterministic_uuid(self.seed, "mb", str(idx))
            mb_record = {
                "id": mb_id,
                "projectId": project_id,
                "evidenceRecordId": ev_mb_id,
                "mbNumber": f"MB-VNS-2024-0{idx}",
                "dateOfIssue": "2024-05-15",
                "custodianJeRef": f"je-actor-{idx}01",
                "supervisingAeRef": f"ae-actor-{idx}02",
                "status": "IN_USE",
                "isSynthetic": True,
            }
            measurement_books.append(mb_record)

            mb_entry_id = deterministic_uuid(self.seed, "mb_entry", f"{idx}_1")
            entry_amount = round(tmpl["quantity"] * tmpl["claimed_rate"], 2)
            mb_entry_record = {
                "id": mb_entry_id,
                "mbId": mb_id,
                "projectId": project_id,
                "evidenceRecordId": ev_mb_id,
                "folioPageNumber": f"Page-{idx}4",
                "entryDate": "2024-08-20",
                "itemCode": tmpl["sor_code"],
                "normalizedItemDescription": tmpl["sor_desc"],
                "specificationGrade": tmpl["sor_grade"],
                "sorEditionYear": 2022,
                "region": "Varanasi_Plain",
                "measurements": {
                    "numberOfUnits": 1.0,
                    "totalQuantity": tmpl["quantity"],
                    "unitOfMeasure": tmpl["unit"],
                },
                "claimedRate": tmpl["claimed_rate"],
                "totalAmount": entry_amount,
                "signedByJe": True,
                "checkedByAe": True,
                "isSynthetic": True,
            }
            mb_entries.append(mb_entry_record)

            # -------------------------------------------------------------
            # 4. Milestone Bills & Bill-MB Mappings
            # -------------------------------------------------------------
            bill_id = deterministic_uuid(self.seed, "bill", str(idx))
            bill_item_id = deterministic_uuid(self.seed, "bill_item", f"{idx}_1")
            bill_record = {
                "id": bill_id,
                "projectId": project_id,
                "evidenceRecordId": ev_bill_id,
                "billNumber": f"BILL-MPLADS-2024-0{idx}",
                "billType": "FINAL_BILL" if tmpl["claimed_milestone_pct"] == 100.0 else "RUNNING_ACCOUNT",
                "claimedAmount": tmpl["latest_bill_claimed_amount"],
                "passedAmount": tmpl["latest_bill_claimed_amount"],
                "claimedMilestonePct": tmpl["claimed_milestone_pct"],
                "submissionDate": tmpl["stipulated_completion_date"],
                "approvalDate": tmpl["stipulated_completion_date"],
                "status": "PASSED",
                "items": [
                    {
                        "id": bill_item_id,
                        "billId": bill_id,
                        "itemSequence": 1,
                        "description": tmpl["sor_desc"],
                        "claimedQuantity": tmpl["quantity"],
                        "rate": tmpl["claimed_rate"],
                        "claimedAmount": entry_amount,
                    }
                ],
                "isSynthetic": True,
            }
            bills.append(bill_record)

            mapping_id = deterministic_uuid(self.seed, "bill_mb_map", f"{idx}_1")
            bill_mb_mapping_record = {
                "id": mapping_id,
                "billId": bill_id,
                "billItemId": bill_item_id,
                "mbEntryId": mb_entry_id,
                "contributingQuantity": tmpl["quantity"],
                "contributingAmount": entry_amount,
                "reconciliationNotes": f"Fully reconciled against MB Folio Page-{idx}4 by AE verification.",
                "isSynthetic": True,
            }
            bill_mb_item_mappings.append(bill_mb_mapping_record)

            # -------------------------------------------------------------
            # 5. Field Inspection Reports (Independent 1:N)
            # -------------------------------------------------------------
            inspection_id = deterministic_uuid(self.seed, "inspection", str(idx))
            inspection_record = {
                "id": inspection_id,
                "projectId": project_id,
                "inspectingOfficerRef": f"ee-actor-vns-{idx}",
                "officerDesignation": "EXECUTIVE_ENGINEER",
                "inspectionDate": tmpl["stipulated_completion_date"],
                "observedPhysicalStage": tmpl["photo_stage"],
                "measurementVerificationStatus": "VERIFIED",
                "inspectionRemarks": f"Physical verification at site completed. Stage observed: {tmpl['photo_stage']}.",
                "disposition": "SATISFACTORY",
                "isSynthetic": True,
            }
            field_inspection_reports.append(inspection_record)

            # -------------------------------------------------------------
            # 6. AI Assessment Request Payload (Matches ProjectAssessmentRequest)
            # -------------------------------------------------------------
            duplicate_candidates_input = []
            if tmpl["duplicate_candidate"]:
                cand = tmpl["duplicate_candidate"]
                duplicate_candidates_input.append({
                    "candidateProjectId": cand["cand_id"],
                    "workCode": cand["work_code"],
                    "title": cand["title"],
                    "description": cand["description"],
                    "workCategory": cand["work_category"],
                    "coordinates": {
                        "latitude": cand["latitude"],
                        "longitude": cand["longitude"],
                        "locationPrecision": "EXACT_GPS",
                    },
                    "sanctionYear": cand["sanction_year"],
                    "evidenceRefs": [f"ev-mb-entry-cand-{cand['cand_id']}"],
                })

            assessment_request_payload = {
                "assessmentContext": {
                    "projectId": project_id,
                    "workCode": tmpl["work_code"],
                    "triggerType": "RUNNING_BILL_SUBMISSION",
                    "modelVersion": "1.0.0-synthetic-baseline",
                },
                "projectMaster": {
                    "title": tmpl["title"],
                    "description": tmpl["description"],
                    "workCategory": tmpl["work_category"],
                    "district": "Varanasi",
                    "state": "Uttar Pradesh",
                    "coordinates": {
                        "latitude": tmpl["latitude"],
                        "longitude": tmpl["longitude"],
                        "locationPrecision": "EXACT_GPS",
                    },
                    "proximityThresholdsMeters": {
                        "strictPoint": 50,
                        "clusterBuffer": 100,
                        "neighborhoodBuffer": 250,
                    },
                },
                "financials": {
                    "sanctionedAmount": tmpl["sanctioned_amount"],
                    "cumulativeExpenditure": tmpl["cumulative_expenditure"],
                    "latestBillClaimedAmount": tmpl["latest_bill_claimed_amount"],
                    "claimedMilestonePct": tmpl["claimed_milestone_pct"],
                },
                "costAnalysisItems": [
                    {
                        "evidenceRef": f"ev-mb-entry-{idx}",
                        "sorItemCode": tmpl["sor_code"],
                        "normalizedDescription": tmpl["sor_desc"],
                        "specificationGrade": tmpl["sor_grade"],
                        "sorEditionYear": 2022,
                        "quantity": tmpl["quantity"],
                        "unitOfMeasure": tmpl["unit"],
                        "claimedRate": tmpl["claimed_rate"],
                        "region": "Varanasi_Plain",
                        "peerGroupStatistics": {
                            "sampleCount": tmpl["sample_count"],
                            "meanRate": tmpl["mean_rate"],
                            "stdDevRate": tmpl["std_rate"],
                            "medianRate": tmpl["mean_rate"] - 10.0,
                            "p25Rate": tmpl["mean_rate"] - 150.0,
                            "p75Rate": tmpl["mean_rate"] + 150.0,
                            "ratePeriod": "2024-2025",
                            "selectionCriteria": f"Exact item_code + {tmpl['sor_grade']} + {tmpl['unit']} + Varanasi_Plain + SoR-2022",
                            "confidenceLimitation": f"Robust synthetic peer group ({tmpl['sample_count']} samples in district cohort)",
                        },
                    }
                ],
                "duplicateCandidateProjects": duplicate_candidates_input,
                "timeline": {
                    "sanctionDate": tmpl["sanction_date"],
                    "stipulatedCompletionDate": tmpl["stipulated_completion_date"],
                    "evaluationDate": "2024-11-15",
                    "daysElapsed": 214,
                    "totalAllocatedDays": 229,
                },
                "reportedContractorRecord": {
                    "contractorRef": tmpl["contractor_ref"],
                    "reportedActiveConcurrentProjects": tmpl["contractor_active_works"],
                    "historicalAverageDelayDays": tmpl["contractor_delay_avg"],
                    "recordedDefectNotices": tmpl["contractor_defect_notices"],
                },
                "photoEvidence": [
                    {
                        "evidenceRef": f"ev-photo-{idx}",
                        "claimedStage": tmpl["photo_stage"],
                        "pHash": deterministic_hash(self.seed, "phash", str(idx))[:16],
                        "exif": {
                            "latitude": photo_lat,
                            "longitude": photo_lon,
                            "captureTimestamp": f"{tmpl['stipulated_completion_date']}T11:15:00Z",
                        },
                        "secureStreamToken": f"tok_sec_stream_syn_{idx}_{self.seed}",
                    }
                ],
                "isSynthetic": True,
            }
            assessment_requests.append(assessment_request_payload)

        return {
            "projects": projects,
            "measurement_books": measurement_books,
            "mb_entries": mb_entries,
            "bills": bills,
            "bill_mb_item_mappings": bill_mb_item_mappings,
            "evidence_records": evidence_records,
            "field_inspection_reports": field_inspection_reports,
            "assessment_requests": assessment_requests,
        }

    def write_fixtures(self, output_dir: str) -> Dict[str, str]:
        """Generates all datasets and writes formatted JSON fixtures to the output directory."""
        data = self.generate_all()
        out_path = Path(output_dir)
        out_path.mkdir(parents=True, exist_ok=True)

        written_files = {}
        for entity_name, records in data.items():
            filename = f"{entity_name}.json"
            target_file = out_path / filename
            with open(target_file, "w", encoding="utf-8") as f:
                json.dump(records, f, indent=2, ensure_ascii=False)
            written_files[entity_name] = str(target_file)

        return written_files


def main():
    parser = argparse.ArgumentParser(description="NIRIKSHAN Synthetic Data Generator")
    parser.add_argument("--seed", type=int, default=42, help="Deterministic random seed (default: 42)")
    parser.add_argument(
        "--output-dir",
        type=str,
        default=os.path.join(os.path.dirname(__file__), "..", "fixtures"),
        help="Directory to save generated JSON fixtures",
    )
    args = parser.parse_args()

    generator = SyntheticDataGenerator(seed=args.seed)
    written = generator.write_fixtures(args.output_dir)

    print(f"NIRIKSHAN Synthetic Data Generator completed successfully (seed={args.seed}).")
    print(f"Generated {len(written)} fixture files in: {os.path.abspath(args.output_dir)}")
    for name, filepath in written.items():
        print(f" - {name}: {filepath}")


if __name__ == "__main__":
    main()
