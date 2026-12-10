# NIRIKSHAN — AI Model Scientific Reference & Scoring Methodology
**Specification Version:** Release Candidate 1 (RC-1 Verified)  
**Microservice Endpoint:** `POST /api/v1/ai/assess-project`  
**Primary Metric:** Verification Priority Score (VPS) $\in [0.0, 100.0]$  
**Completeness Metric:** Data Completeness Index (DCI) $\in [0.0, 1.0]$

---

## 1. Principles of Government Decision Support

NIRIKSHAN is an **audit prioritization and risk screening platform** designed for public vigilance officers, district authorities, and program directors overseeing the Members of Parliament Local Area Development Scheme (MPLADS).

1. **Non-Accusatory Classification:** The system identifies *statistical anomalies*, *discrepancies*, and *inspection priorities*. It does not assert legal guilt, fraud, or intentional wrongdoing.
2. **Transparent Explainability:** Every composite score is decomposed into explicit sub-engine scores with verifiable evidentiary citations (e.g., specific MB entry IDs, bill vouchers, or photo metadata).
3. **Resilience to Missing Data:** Government project records often suffer from incomplete digitization. The scoring engine strictly separates **Risk Severity** from **Data Completeness**. Missing evidence *never* automatically adds artificial risk scores.

---

## 2. Detection Engine Architecture & Canonical Weights

The AI Service orchestrates five modular analytical engines:

| Engine | Module Name | Weight ($w_i$) | Analytical Focus |
|:---:|---|:---:|---|
| **1** | Cost Anomaly & Outlier Engine | **20% (0.20)** | Unit rate benchmarks, IQR / Z-score deviations against Schedule of Rates |
| **2** | Duplicate & Split Billing Engine | **25% (0.25)** | Levenshtein work description text overlap, PAN clustering, split tenders |
| **3** | Milestone Delay Prediction Engine | **15% (0.15)** | Execution window slippage, monsoon moratoriums, contractor saturation |
| **4** | Progress-Expenditure Discrepancy | **20% (0.20)** | Divergence between cumulative fund disbursements and verified physical work |
| **5** | Visual Evidence & Geotag Engine | **20% (0.20)** | EXIF GPS distance, capture clock skew, perceptual image hashing (pHash) |
| **Total** | | **100% (1.00)** | |

---

## 3. Mathematical Scoring Formulations

### 3.1 Verification Priority Score (VPS)
Let:
- $w_i$ be the canonical weight of engine $i$.
- $s_i \in [0.0, 100.0]$ be the risk score output by engine $i$.
- $E$ be the set of engines that executed with sufficient evidence (status `EVALUATED` with non-null score).
- $A$ be the set of evaluable engines available in the implementation (status `EVALUATED` or `INSUFFICIENT_DATA`).

When at least one engine evaluated ($E \neq \emptyset$):

$$VPS = \frac{\sum_{i \in E} w_i \cdot s_i}{\sum_{i \in E} w_i} + \text{criticalAdjustments}$$

The score is clamped: $\text{finalScore} = \min(100.0, \max(0.0, \text{round}(VPS, 2)))$.

### 3.2 Data Completeness Index (DCI)
The Data Completeness Index quantifies the proportion of required administrative and physical evidence available to the evaluable analytical engines:

$$DCI = \frac{\sum_{i \in E} w_i}{\sum_{i \in A} w_i} \quad (DCI \in [0.0, 1.0])$$

### 3.3 Engine Availability & Edge-Case Lifecycle
- **Case 1 (All engines UNAVAILABLE or FAILED, $A = \emptyset$):**  
  VPS is `null`, priority level is `"NOT_EVALUATED"`, DCI is `null`, status is `"NOT_ASSESSED"`.
- **Case 2 (Engines available, but all lack sufficient data, $A \neq \emptyset, E = \emptyset$):**  
  VPS is `null`, priority level is `"NOT_EVALUATED"`, DCI is `0.0`, status is `"INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED"`.
- **Case 3 (At least one engine evaluated, $E \neq \emptyset$):**  
  - If $DCI \ge 0.60$: status is `"COMPLETE_EVALUATION"`.
  - If $DCI < 0.60$: status is `"INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED"`.

### 3.4 Verification Priority Level Thresholds (Exact Code)
- **`LOW` Priority:** $\text{finalScore} < 30.0$ (Routine periodic verification).
- **`MODERATE` Priority:** $30.0 \le \text{finalScore} < 60.0$ (Desk audit recommended).
- **`HIGH` Priority:** $60.0 \le \text{finalScore} < 80.0$ (Field inspection required).
- **`CRITICAL` Priority:** $\text{finalScore} \ge 80.0$ (Immediate priority field audit and physical verification).

*Note:* The code uses `MODERATE` (not `MEDIUM`).

---

## 4. Visual Evidence Engine (Engine 5) Scientific Capabilities & Limitations

### Capabilities Implemented:
1. **Haversine Geotag Validation:** Computes Great Circle distance between photo EXIF GPS coordinates and sanctioned project site:
   - $d \le 100\text{ m}$: Normal on-site capture.
   - $100\text{ m} < d \le 500\text{ m}$: Cautionary advisory.
   - $d > 500\text{ m}$: Spatial anomaly (flagged).
2. **Timestamp Chronological Consistency:** Compares photo EXIF capture timestamp against inspection/reporting timestamps with a 24-hour sync tolerance.
3. **Perceptual Image Hashing (pHash):** Computes Discrete Cosine Transform (DCT) perceptual hashes to detect duplicate photo re-uploads across projects (Hamming distance $\le 5$ bits flags potential reuse).
4. **Reported Stage Alignment:** Compares the administrative project status (e.g. `COMPLETED`) against the reported photo stage descriptor.

### Explicit Scientific Boundaries & Limitations:
> [!IMPORTANT]
> - Engine 5 does **NOT** run raw-pixel deep learning, Convolutional Neural Networks (CNNs), or Vision Transformers (ViTs).
> - It does **NOT** measure construction progress percentages from pixels or certify visual authenticity.
> - EXIF metadata can be stripped, absent, or spoofed; missing EXIF metadata triggers `INSUFFICIENT_DATA`, never a fraudulent accusation.
> - Perceptual hashing is an initial screening heuristic to assist human auditors in scheduling physical inspections.
