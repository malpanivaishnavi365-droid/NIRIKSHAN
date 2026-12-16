import hashlib
import math
import re
from collections import Counter
from typing import Any, Dict, List, Optional, Tuple
from app.schemas.agentic import DuplicateGroupResult, RagSimilarCase

EMBEDDING_DIM = 384
_TOKEN_RE = re.compile(r"[a-zA-Z0-9\u0900-\u097F]+")
_STOPWORDS = {"the", "and", "for", "with", "this", "that", "near", "in", "of", "to", "a", "is", "work", "project"}

# Cross-lingual concept anchors so Marathi/Hindi/English queries share 384d vector space
_CONCEPT_ALIASES = {
    "पाणी": "water", "पानी": "water", "paani": "water", "नल": "water", "हैंडपंप": "handpump",
    "रस्ता": "road", "सड़क": "road", "rasta": "road", "नाली": "drain", "पूल": "bridge", "पुलिया": "bridge",
    "शाळा": "school", "स्कूल": "school", "shala": "school", "वर्गखोली": "classroom", "विद्यालय": "school",
    "दवाखाना": "health", "अस्पताल": "health", "आरोग्य": "health", "चिकित्सा": "health",
    "सभागृह": "hall", "भवन": "hall", "सामुदायिक": "community",
    "सोलर": "solar", "दिवा": "light", "वीज": "electricity", "बिजली": "electricity",
    "अपूर्ण": "incomplete", "अधूरा": "incomplete", "बंद": "locked", "ताला": "locked",
}


def _tokenize(text: str) -> Counter:
    raw = [t.lower() for t in _TOKEN_RE.findall(text or "") if len(t) > 1 and t.lower() not in _STOPWORDS]
    expanded: List[str] = []
    for tok in raw:
        expanded.append(tok)
        if tok in _CONCEPT_ALIASES:
            expanded.append(_CONCEPT_ALIASES[tok])
    return Counter(expanded)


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


def embed_text_384d(text: str) -> List[float]:
    """
    Deterministic 384-dimensional L2-normalized semantic vector using
    cross-lingual token + character n-gram feature hashing.
    Zero external model download required.
    """
    vec = [0.0] * EMBEDDING_DIM
    tokens = _tokenize(text)
    if not tokens:
        return vec

    features: List[Tuple[str, float]] = []
    for tok, freq in tokens.items():
        w = 1.0 + math.log1p(freq)
        features.append((f"tok:{tok}", w * 1.4))
        if len(tok) >= 3:
            for i in range(len(tok) - 2):
                features.append((f"tri:{tok[i:i+3]}", w * 0.6))

    for feat, weight in features:
        digest = hashlib.blake2b(feat.encode("utf-8"), digest_size=8).digest()
        idx = int.from_bytes(digest[:4], "little") % EMBEDDING_DIM
        sign = 1.0 if (digest[4] & 1) == 0 else -1.0
        vec[idx] += sign * weight

    norm = math.sqrt(sum(x * x for x in vec))
    if norm > 0.0:
        vec = [x / norm for x in vec]
    return vec


def cosine_similarity_384d(v1: List[float], v2: List[float]) -> float:
    if not v1 or not v2 or len(v1) != len(v2):
        return 0.0
    dot = sum(a * b for a, b in zip(v1, v2))
    return max(0.0, min(1.0, dot))


class VectorCaseIndex:
    """In-memory 384d vector index for authorized historical case memory."""

    def __init__(self) -> None:
        self._records: Dict[str, Tuple[List[float], Dict[str, Any]]] = {}

    def upsert_many(self, records: List[Dict[str, Any]]) -> None:
        for rec in records:
            ref_id = str(rec.get("referenceId") or rec.get("id") or "")
            if not ref_id:
                continue
            rec_text = f"{rec.get('title', '')} {rec.get('description', '')} {rec.get('category', '')} {rec.get('district', '')}"
            self._records[ref_id] = (embed_text_384d(rec_text), rec)

    def stats(self) -> Dict[str, Any]:
        return {"embeddingDim": EMBEDDING_DIM, "indexedCases": len(self._records)}


VECTOR_INDEX = VectorCaseIndex()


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

    VECTOR_INDEX.upsert_many(existing_records)
    q_lex = _tokenize(query_text)
    q_vec384 = embed_text_384d(f"{query_text} {category} {district or ''}")
    scored: List[Tuple[float, float, Dict[str, Any]]] = []

    for rec in existing_records:
        rec_text = f"{rec.get('title', '')} {rec.get('description', '')}"
        lex_sim = _cosine_similarity(q_lex, _tokenize(rec_text))
        vec_sim = cosine_similarity_384d(q_vec384, embed_text_384d(f"{rec_text} {rec.get('category', '')} {rec.get('district', '')}"))
        sem = 0.55 * vec_sim + 0.45 * lex_sim

        bonus = 0.0
        if district and rec.get("district") and str(rec["district"]).strip().lower() == district.strip().lower():
            bonus += 0.12
        if category and rec.get("category") and str(rec["category"]).strip().upper() == category.strip().upper():
            bonus += 0.12
        if related_project_code and rec.get("relatedProjectCode") == related_project_code:
            bonus += 0.18
        total_sim = min(1.0, sem * 0.78 + bonus)
        if total_sim >= 0.20:
            scored.append((total_sim, vec_sim, rec))

    scored.sort(key=lambda x: x[0], reverse=True)
    top_cases: List[RagSimilarCase] = []
    for sim, vec_sim, rec in scored[:top_k]:
        top_cases.append(
            RagSimilarCase(
                referenceId=str(rec.get("referenceId") or rec.get("id") or "UNKNOWN"),
                title=str(rec.get("title") or "Recorded Case"),
                category=str(rec.get("category") or category),
                district=rec.get("district"),
                similarityScore=round(sim, 3),
                vectorScore384d=round(vec_sim, 3),
                embeddingDim=EMBEDDING_DIM,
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
                f"Detected {len(dup_refs)} potentially related record(s) via 384d vector + category/district signals. "
                "Individual citizen tracking references are preserved."
            ),
            retainsIndividualRecords=True,
        )
    else:
        dup_result = DuplicateGroupResult(
            hasPotentialDuplicates=False,
            similarityExplanation="No high-similarity duplicate incident group detected (384d vector index checked).",
            retainsIndividualRecords=True,
        )

    return top_cases, dup_result
