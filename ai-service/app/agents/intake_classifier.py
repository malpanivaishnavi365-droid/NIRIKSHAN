import json
import os
import re
import urllib.request
from typing import Dict, List, Optional, Tuple
from app.schemas.agentic import ClassificationOutput, ExtractedCitizenDraft

_DEVANAGARI_RE = re.compile(r"[\u0900-\u097F]")
_WORK_CODE_RE = re.compile(r"MPLADS-\d{4}-[A-Z]{2,5}-\d{3,}", re.IGNORECASE)
_POP_RE = re.compile(r"\b(\d{2,6})\s*(?:people|villagers|families|residents|लोग|नागरिक|परिवार|लोक|कुटुंब)\b", re.IGNORECASE)

_MARATHI_MARKERS = {"आहे", "आम्हाला", "पाणी", "रस्ता", "शाळा", "दवाखाना", "गावात", "गरज", "अपूर्ण", "बंद", "नाही", "कृपया", "पाहिजे"}
_HINDI_MARKERS = {"है", "हमें", "पानी", "सड़क", "स्कूल", "अस्पताल", "गाँव", "गांव", "जरूरत", "अधूरा", "नहीं", "चाहिए", "हैंडपंप"}

_CATEGORY_RULES: List[Tuple[str, str, str, set]] = [
    ("DRINKING_WATER", "Drinking Water & Handpump/Pipeline", "Rural Water Supply / Jal Nigam",
     {"water", "handpump", "tank", "borewell", "pipeline", "drinking", "पाणी", "नल", "जल", "पानी", "हैंडपंप", "टंकी"}),
    ("ROADS", "Village Road / Drainage / Bridge", "Public Works Department (PWD) / Rural Engineering",
     {"road", "cc road", "bridge", "culvert", "drain", "street", "रस्ता", "पूल", "नाली", "सड़क", "पुलिया"}),
    ("EDUCATION", "School Classrooms / Library / Boundary Wall", "District Basic Education / Secondary Education",
     {"school", "classroom", "library", "anganwadi", "bench", "शाळा", "वर्गखोली", "स्कूल", "विद्यालय", "कक्षा"}),
    ("HEALTH", "Primary Health Centre / Medical Equipment", "District Chief Medical Officer (CMO)",
     {"health", "hospital", "clinic", "phc", "ambulance", "medicine", "दवाखाना", "आरोग्य", "अस्पताल", "चिकित्सा"}),
    ("ENERGY", "Solar Street / High-Mast Lighting", "State Renewable Energy / UPNEDA",
     {"solar", "light", "electricity", "high-mast", "transformer", "दिवा", "वीज", "सोलर", "बिजली", "लाइट"}),
    ("COMMUNITY_BUILDINGS", "Community Hall / Panchayat Bhavan", "Panchayati Raj / Rural Development",
     {"hall", "community", "bhavan", "shelter", "सभागृह", "समाज मंदिर", "सामुदायिक", "भवन"}),
]

_OBSERVATION_KEYWORDS = {
    "missing", "board", "locked", "incomplete", "not started", "stopped", "broken", "damaged",
    "बंद", "अपूर्ण", "अधूरा", "बोर्ड", "नाही", "नहीं", "बंद पड़ा", "ताला"
}


def detect_language(text: str, preferred: Optional[str] = None) -> str:
    if preferred in {"mr", "hi", "en"}:
        return preferred
    if _DEVANAGARI_RE.search(text):
        tokens = set(re.findall(r"[\u0900-\u097F]+", text))
        mr_hits = len(tokens & _MARATHI_MARKERS)
        hi_hits = len(tokens & _HINDI_MARKERS)
        if mr_hits > hi_hits:
            return "mr"
        if hi_hits > 0:
            return "hi"
        # Marathi common suffixes fallback
        if any(w in text for w in ("आहे", "आम्ही", "गावात", "माहिती", "पाहिजे")):
            return "mr"
        return "hi"
    lower = text.lower()
    if any(w in lower for w in ("paani", "rasta", "shala", "gaav", "pahije", "ahe")):
        return "mr"
    return "en"


_ROMAN_SYNONYMS = {
    "paani": "water", "pani": "water", "rasta": "road", "sadak": "road",
    "shala": "school", "davakhana": "hospital", "aspatal": "hospital",
    "bijli": "electricity", "adhura": "incomplete", "band": "locked",
}


def clean_multilingual_text(text: str) -> str:
    cleaned = re.sub(r"\s+", " ", (text or "").strip())
    return cleaned


def _try_gemini_cleanup(text: str) -> Tuple[str, str]:
    """Optional Gemini REST cleanup when GEMINI_API_KEY is configured; deterministic fallback otherwise."""
    api_key = os.getenv("GEMINI_API_KEY", "").strip()
    if not api_key:
        return clean_multilingual_text(text), "DETERMINISTIC_MULTILINGUAL"
    try:
        model = os.getenv("GEMINI_MODEL", "gemini-2.0-flash-lite")
        url = f"https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={api_key}"
        payload = json.dumps({
            "contents": [{"parts": [{"text": f"Clean and normalize this citizen infrastructure message without changing facts or adding details: {text}"}]}]
        }).encode("utf-8")
        req = urllib.request.Request(url, data=payload, headers={"Content-Type": "application/json"}, method="POST")
        with urllib.request.urlopen(req, timeout=4) as resp:
            data = json.loads(resp.read().decode("utf-8"))
            cand = data.get("candidates", [{}])[0].get("content", {}).get("parts", [{}])[0].get("text", "").strip()
            if cand:
                return clean_multilingual_text(cand), "GEMINI_ENHANCED"
    except Exception:
        pass
    return clean_multilingual_text(text), "DETERMINISTIC_MULTILINGUAL"


def get_intake_engine_mode() -> str:
    return "GEMINI_ENHANCED" if os.getenv("GEMINI_API_KEY", "").strip() else "DETERMINISTIC_MULTILINGUAL"


def run_intake_and_classification(
    text: str,
    preferred_language: Optional[str] = None,
    district: Optional[str] = None,
    related_project_code: Optional[str] = None,
) -> Tuple[ExtractedCitizenDraft, ClassificationOutput]:
    cleaned_text, _ = _try_gemini_cleanup(text)
    lang = detect_language(cleaned_text, preferred_language)
    lower = cleaned_text.lower()
    for rom, eng in _ROMAN_SYNONYMS.items():
        if rom in lower and eng not in lower:
            lower = f"{lower} {eng}"

    code_match = _WORK_CODE_RE.search(text)
    extracted_code = related_project_code or (code_match.group(0).upper() if code_match else None)

    is_obs = any(k in lower for k in _OBSERVATION_KEYWORDS)
    if extracted_code:
        workflow_type = "EXISTING_PROJECT_COMPLAINT"
    elif is_obs:
        workflow_type = "GROUND_OBSERVATION"
    else:
        workflow_type = "JAN_AAVASHYAKTA"

    best_cat = "OTHER"
    best_sub = "General Public Infrastructure"
    best_dept = "District Planning Office / Implementing Agency"
    best_hits = 0

    for cat, sub, dept, keywords in _CATEGORY_RULES:
        hits = sum(1 for kw in keywords if kw in lower)
        if hits > best_hits:
            best_hits = hits
            best_cat = cat
            best_sub = sub
            best_dept = dept

    confidence = min(0.94, 0.48 + best_hits * 0.14 + (0.10 if len(text.strip()) >= 30 else 0.0))

    urgency = "MEDIUM"
    if any(w in lower for w in ("urgent", "emergency", "accident", "collapse", "flood", "तातडी", "आणीबाणी", "तुरंत", "खतरा")):
        urgency = "HIGH"
    elif len(text.strip()) < 25:
        urgency = "LOW"

    pop_match = _POP_RE.search(text)
    estimated_pop = int(pop_match.group(1)) if pop_match else None

    missing: List[str] = []
    if not district:
        missing.append("District name")
    if len(text.strip()) < 25:
        missing.append("More specific location or village/locality details")
    if workflow_type == "GROUND_OBSERVATION" and not extracted_code:
        missing.append("Target MPLADS project selection")

    hints = ["Site photograph (optional)"]
    if workflow_type == "JAN_AAVASHYAKTA":
        hints.append("Approximate number of households/residents benefited")

    clean_title = text.strip().splitlines()[0][:110]
    if len(clean_title) < 8:
        clean_title = f"{best_cat.replace('_', ' ').title()} Request"

    reply_map: Dict[str, str] = {
        "mr": f"तुमची माहिती संरचित मसुद्यात तयार केली आहे ({best_cat.replace('_', ' ')}). कृपया तपशील तपासून पुष्टी करा.",
        "hi": f"आपकी जानकारी का संरचित मसौदा तैयार किया गया है ({best_cat.replace('_', ' ')}). कृपया विवरण जांचकर पुष्टि करें।",
        "en": f"Prepared a structured draft classified under {best_cat.replace('_', ' ')}. Please review and confirm before submission.",
    }

    draft = ExtractedCitizenDraft(
        workflowType=workflow_type,
        detectedLanguage=lang,
        title=clean_title,
        category=best_cat,
        subcategory=best_sub,
        description=text.strip(),
        district=district,
        relatedProjectCode=extracted_code,
        urgency=urgency,
        estimatedPeopleAffected=estimated_pop,
        missingInformation=missing,
        supportingEvidenceHints=hints,
        requiresConfirmation=True,
        responseMessage=reply_map.get(lang, reply_map["en"]),
    )

    classification = ClassificationOutput(
        category=best_cat,
        subcategory=best_sub,
        responsibleDepartmentCandidate=best_dept,
        confidence=round(confidence, 3),
        explanation=f"Matched {best_hits} domain keyword(s) for {best_cat} with text length {len(text.strip())} chars.",
    )
    return draft, classification
