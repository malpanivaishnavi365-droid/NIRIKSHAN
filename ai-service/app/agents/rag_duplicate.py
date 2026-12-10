import math
import re
from collections import Counter
from typing import Any, Dict, List, Optional, Tuple
from app.schemas.agentic import DuplicateGroupResult, RagSimilarCase

_TOKEN_RE = re.compile(r"[a-zA-Z0-9\u0900-\u097F]+")
_STOPWORDS = {"the", "and", "for", "with", "this", "that", "near", "in", "of", "to", "a", "is", "work", "project"}


def _tokenize(text: str) -> Counter:
    tokens = [t.lower() for t in _TOKEN_RE.findall(text or "") if len(t) > 1 and t.lower() not in _STOPWORDS]
    return Counter(tokens)


def _cosine_similarity(c1: Counter, c2: Counter) -> float:
    if not c1 or not c2:
        return 0.0
    common = set(c1.keys()) & set(c2.keys())
    num = sum(c1[k] * c2[k] for k in common)
    den1 = math.sqrt(sum(v * v for v in c1.values()))
    den2 = math.sqrt(sum(v * v for v in c2.values()))
    if den1 == 0.0 or den2 == 0.0:
        return 0.0
    return num / (den1 * den2)


def run_rag_and_duplicate_agents(
    query_text: str,
    category: str,
    district: Optional[str],
    related_project_code: Optional[str],
    existing_records: List[Dict[str, Any]],
    top_k: int = 3,
) -> Tuple[List[RagSimilarCase], DuplicateGroupResult]:
    if not existing_records:
        return [], DuplicateGroupResult(
            hasPotentialDuplicates=False,
            similarityExplanation="No authorized historical records provided for comparison.",
            retainsIndividualRecords=True,
        )

    q_vec = _tokenize(query_text)
    scored: List[Tuple[float, Dict[str, Any]]] = []

    for rec in existing_records:
        rec_text = f"{rec.get('title', '')} {rec.get('description', '')}"
        sem = _cosine_similarity(q_vec, _tokenize(rec_text))
        bonus = 0.0
        if district and rec.get("district") and str(rec["district"]).strip().lower() == district.strip().lower():
            bonus += 0.12
        if category and rec.get("category") and str(rec["category"]).strip().upper() == category.strip().upper():
            bonus += 0.12
        if related_project_code and rec.get("relatedProjectCode") == related_project_code:
            bonus += 0.18
        total_sim = min(1.0, sem * 0.75 + bonus)
        if total_sim >= 0.20:
            scored.append((total_sim, rec))

    scored.sort(key=lambda x: x[0], reverse=True)
    top_cases: List[RagSimilarCase] = []
    for sim, rec in scored[:top_k]:
        top_cases.append(
            RagSimilarCase(
                referenceId=str(rec.get("referenceId") or rec.get("id") or "UNKNOWN"),
                title=str(rec.get("title") or "Recorded Case"),
                category=str(rec.get("category") or category),
                district=rec.get("district"),
                similarityScore=round(sim, 3),
                resolutionSummary=rec.get("resolutionSummary"),
                sourceType=str(rec.get("sourceType") or "AUTHORIZED_HISTORY"),
            )
        )

    dup_refs = [c.referenceId for c in top_cases if c.similarityScore >= 0.55]
    if dup_refs:
        dup_result = DuplicateGroupResult(
            hasPotentialDuplicates=True,
            rootIncidentReference=dup_refs[0],
            relatedReferences=dup_refs,
            similarityExplanation=(
                f"Detected {len(dup_refs)} potentially related record(s) sharing semantic, category, or district signals. "
                "Individual citizen tracking references are preserved."
            ),
            retainsIndividualRecords=True,
        )
    else:
        dup_result = DuplicateGroupResult(
            hasPotentialDuplicates=False,
            similarityExplanation="No high-similarity duplicate incident group detected.",
            retainsIndividualRecords=True,
        )

    return top_cases, dup_result
