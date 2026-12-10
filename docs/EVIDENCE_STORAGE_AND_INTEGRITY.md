# NIRIKSHAN (निरीक्षण) — Evidence Storage, Validation & Integrity
## Document Lifecycle, File Validation & Antivirus Boundary

### 1. Evidence Architecture
NIRIKSHAN decouples business logic from physical storage through `StorageService`:
- `LocalStorageService`: Implements development and offline evaluation storage in `base-path` (`/tmp/nirikshan/evidence` or Windows configured path).
- Future Object Storage: Production deployments implement `StorageService` using S3-compliant APIs or government cloud object stores.

---

### 2. Multi-Layer Upload Validation (`FileValidationService.java`)
Every uploaded document or photograph must pass strict four-stage validation:
1. **Size Boundary**: Strictly capped at 25 MB ($26,214,400\text{ bytes}$).
2. **Magic Bytes Signature Inspection**:
   - PDF: Must start with byte sequence `%PDF` (`0x25 0x50 0x44 0x46`).
   - JPEG: Must start with SOI marker `0xFF 0xD8 0xFF`.
   - PNG: Must start with PNG header `0x89 0x50 0x4E 0x47`.
   - Any executable, script, or mismatched file is rejected as `UNKNOWN` format.
3. **Filename Sanitization**: Path separators (`/`, `\`), null bytes, and traversal dots (`..`) are stripped, neutralizing directory traversal attacks.
4. **Cryptographic Fingerprint**: Computes SHA-256 digest over file bytes for immutable provenance tracking.

---

### 3. Antivirus & Malware Scanning Boundary
- **Interface**: `AntivirusScanner.java` defines `ScanStatus` (`CLEAN`, `INFECTED`, `PENDING`, `NOT_CONFIGURED`, `SCAN_FAILED`).
- **Policy Rule**: In offline or development setups where an antivirus daemon (e.g. ClamAV) is unprovisioned, files are truthfully marked `NOT_CONFIGURED`.
- **Integrity Notice**: A matching SHA-256 hash proves only byte-level integrity against corruption or modification; it **never certifies legal authenticity or truthfulness of the evidence**.
