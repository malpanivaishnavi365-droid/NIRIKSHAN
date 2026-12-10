import os
import re
import time
import uuid
from collections import deque
from datetime import datetime, timezone
from typing import Any, Deque, Dict, List, Optional

_PHONE_RE = re.compile(r"\b(?:\+?\d[\d\s\-]{7,}\d)\b")
_EMAIL_RE = re.compile(r"[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}")

# Bounded in-memory sanitized trace ring buffer for read-only observability
_SANITIZED_TRACES: Deque[Dict[str, Any]] = deque(maxlen=200)


def sanitize_text(text: Optional[str]) -> Optional[str]:
    if not text:
        return text
    cleaned = _PHONE_RE.sub("[REDACTED_PHONE]", text)
    cleaned = _EMAIL_RE.sub("[REDACTED_EMAIL]", cleaned)
    return cleaned[:240]


def record_agent_span(
    trace_id: str,
    agent_name: str,
    duration_ms: float,
    status: str,
    confidence: Optional[float] = None,
    policy_reason: Optional[str] = None,
    retrieved_refs: Optional[List[str]] = None,
    output_summary: Optional[str] = None,
) -> Dict[str, Any]:
    span = {
        "spanId": str(uuid.uuid4()),
        "traceId": trace_id,
        "agentName": agent_name,
        "timestamp": datetime.now(timezone.utc).isoformat(),
        "durationMs": round(duration_ms, 2),
        "status": status,
        "confidence": round(confidence, 3) if confidence is not None else None,
        "policyReason": sanitize_text(policy_reason),
        "retrievedRefs": retrieved_refs or [],
        "outputSummary": sanitize_text(output_summary),
        "langfuseConfigured": bool(os.getenv("LANGFUSE_PUBLIC_KEY") and os.getenv("LANGFUSE_SECRET_KEY")),
    }
    _SANITIZED_TRACES.appendleft(span)
    return span


def get_sanitized_traces(limit: int = 50) -> List[Dict[str, Any]]:
    safe_limit = max(1, min(limit, 200))
    return list(_SANITIZED_TRACES)[:safe_limit]


class SpanTimer:
    def __init__(self) -> None:
        self.start = time.perf_counter()

    def elapsed_ms(self) -> float:
        return (time.perf_counter() - self.start) * 1000.0
