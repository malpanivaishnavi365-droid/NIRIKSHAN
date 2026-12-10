# NIRIKSHAN — 5-ENGINE AI VERIFICATION & EXPLAINABILITY AUDIT

**Document ID:** `NIR-AI-001`  
**Audit Date:** 2026-12-09  
**Source Implementation:** `ai-service/app/engines/*.py`, `ai-service/tests/*.py`  
**Verified Test Result:** **138 / 138 unit tests passed (`0.023s`)**

---

## 1. Architecture & Weights (`ai-service/app/core/config.py`)

| Engine | Module | Weight | Current Implementation |
|---|---|---:|---|
| **Duplicate / Similarity Detection** | `duplicate_detection.py` | **0.25** | Haversine spatial proximity (`50m`/`100m`/`250m` defaults) + regex tokenization minus `ADMIN_STOPWORDS` (`0.40*Jaccard + 0.30*Containment + 0.30*SequenceMatcher`). Note: does not use `sentence-transformers` or cost-ratio proximity. |
| **Cost Anomaly Detection** | `cost_anomaly.py` | **0.20** | Z-score against `peerGroupStatistics` (`sampleCount >= 10`, finite positive `meanRate` and `stdDevRate`); rejects `stdDevRate <= 0` as `INVALID_PEER_STATISTICS`; flags `computedAmount > sanctionedAmount` (`COST_EXCEEDS_SANCTION`). |
| **Progress–Expenditure Consistency** | `progress_expenditure.py` | **0.20** | Compares `cumulativeExpenditure / sanctionedAmount` against `claimedMilestonePct / 100`, `total_mb_value`, and `latest_bill` (`+15` modifier if `latest_bill > total_mb_value * 1.05`). |
| **Visual Evidence Consistency** | `visual_evidence.py` | **0.20** | **Track A (Metadata):** EXIF GPS Haversine distance (`<=100m` on-site, `100-500m` periphery warning, `>500m` out of tolerance), timestamp chronology (`> max(eval, stipulated) + 24h`), 16-hex pHash Hamming distance (`==0` exact, `<=10` reuse). Missing EXIF/GPS scores `0.0` neutrally. **Track B (Stage):** Reported stage vs milestone %. Composite: `0.40*TrackA + 0.60*TrackB` when both present. |
| **Delay Analysis** | `delay_prediction.py` | **0.15** | Evaluates `sanctionDate`, `stipulatedCompletionDate`, `evaluationDate`, `claimedMilestonePct`, and optional `reportedContractorRecord` workload/delay/defect modifiers. |
| **Total** | | **1.00** | |

---

## 2. VPS & DCI Orchestration (`ai-service/app/engines/orchestrator.py`)

- **VPS (0–100):** Weighted average of `EVALUATED` engines ($E$), clamped to `[0.0, 100.0]`. Bands: `LOW` (`<30`), `MODERATE` (`30–<60`), `HIGH` (`60–<80`), `CRITICAL` (`>=80`), or `NOT_EVALUATED` if $E = \emptyset$.
- **DCI (0.0–1.0):** $\frac{\sum_{i \in E} w_i}{\sum_{i \in A} w_i}$ where $A$ is all evaluable engines (`EVALUATED` or `INSUFFICIENT_DATA`, excluding `UNAVAILABLE`/`FAILED`). `COMPLETE_EVALUATION` if $\text{DCI} \ge 0.60$, else `INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED`.
- **Safeguard Confirmed:** Missing evidence returns `INSUFFICIENT_DATA` (`score=None`), which reduces DCI without inflating VPS.

---

## 3. Verified Test Counts (`ai-service/tests/`)

Executed `python -m unittest discover -s tests -v` inside `ai-service/`:

| Test File | Verified Test Count | Status |
|---|---:|---|
| `test_cost_anomaly_engine.py` | 16 | Passed |
| `test_delay_prediction_engine.py` | 19 | Passed |
| `test_duplicate_detection_engine.py` | 35 | Passed |
| `test_progress_expenditure_engine.py` | 25 | Passed |
| `test_scoring_orchestrator.py` | 6 | Passed |
| `test_synthetic_contract.py` | 8 | Passed |
| `test_visual_evidence_engine.py` | 29 | Passed |
| **Total** | **138** | **100% Passed** |

---

## 4. Minor Discrepancies Identified

1. `orchestrator.py` computes `isGeotagWithinTolerance` using `dist <= 100.0` while `visual_evidence.py` classifies `100–500m` as `GEOTAG_PERIPHERY_WARNING` and `>500m` as `GEOTAG_OUT_OF_TOLERANCE`.
2. `router.py` `/health` still reports `"phase": "Phase 1 Scaffolding"`.
3. `requirements.txt` lists heavy ML packages (`torch`, `sentence-transformers`, `lightgbm`, `geopandas`, `opencv-python-headless`) that are not imported by the current deterministic engines.
