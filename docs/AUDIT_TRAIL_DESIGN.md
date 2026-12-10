# NIRIKSHAN (निरीक्षण) — Tamper-Evident Audit Trail Design
## Append-Only Logging & Cryptographic Integrity Chaining

### 1. Purpose & Scope
The NIRIKSHAN Audit Trail captures all security-critical operations, authentication failures, authorization denials, evidence access/upload, report generation, and AI assessment runs to ensure accountability under Indian public records standards.

---

### 2. Audit Event Schema
Each audit record is encapsulated as an immutable `AuditEvent`:
```json
{
  "id": "e9b2c841-4567-4890-a123-bcdef0123456",
  "timestampUtc": "2026-11-26T17:30:00.000Z",
  "actorId": "usr-reviewer-varanasi",
  "actorRole": "ROLE_DISTRICT_REVIEWER",
  "actorDistrict": "Varanasi",
  "actorState": "Uttar Pradesh",
  "action": "SUBMIT_FIELD_INSPECTION",
  "entityType": "Project",
  "entityId": "proj-001",
  "correlationId": "corr-x98f21a-1732623000",
  "outcome": "SUCCESS",
  "details": "Stage: ROOF_SLAB, Progress: 55%",
  "previousHash": "a1b2c3d4...64-char-hex",
  "currentHash": "f8e7d6c5...64-char-hex"
}
```

---

### 3. Cryptographic Chaining Algorithm
Every event computes `currentHash` using SHA-256 over:
$$\text{Hash}_n = \text{SHA256}(\text{id} \parallel \text{timestamp} \parallel \text{actor} \parallel \text{action} \parallel \text{entityType} \parallel \text{entityId} \parallel \text{outcome} \parallel \text{Hash}_{n-1})$$

The genesis block utilizes a fixed 64-character null hash (`0000...0000`).

#### Sequential Verification:
`AuditService.verifyIntegrity()` traverses the event buffer in chronological order, recomputing hashes and validating that each record's `previousHash` exactly equals the predecessor's `currentHash`. Any in-memory tampering or reordering is immediately detected.

---

### 4. Legal & Operational Limitations
- **Tamper-Evidence vs. Tamper-Proofing**: Hash chaining demonstrates sequential integrity within the application runtime. It does not replace physical WORM (Write Once Read Many) storage or external ledger timestamping against root infrastructure administrators.
- **Privacy & Redaction**: Audit records log metadata, entity references, and outcome codes. They **never record raw passwords, bearer tokens, or full confidential evidence documents**.
