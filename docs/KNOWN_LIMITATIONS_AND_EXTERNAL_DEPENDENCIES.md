# NIRIKSHAN (निरीक्षण) — Known Limitations & External Dependencies
## Architecture Boundaries & Production Prerequisites

### 1. Scientific & Analytical Limitations
1. **Decision-Support Boundary**: Priority levels (`LOW`, `MODERATE`, `HIGH`, `CRITICAL`) guide inspection queue scheduling. They **never constitute legal proof of fraud, corruption, or financial irregularity**.
2. **Evidence Completeness ($C_{data}$)**: Missing documents or unsubmitted photographs represent a data deficit; they do not automatically imply wrongdoing.
3. **Visual Engine Scope**: Operates on EXIF metadata consistency (timestamp, location tolerance), temporal milestone alignment, and perceptual hashing (pHash); does not perform deep raw pixel segmentation or CNN/ViT inferencing.
4. **GPS Metadata**: Device-reported coordinates are screening signals and can be subject to multipath interference or spoofing; they do not replace official physical verification.

---

### 2. External Infrastructure Dependencies (Phase 5)
1. **Live PostgreSQL/PostGIS Instance**: Required to execute spatial queries and run the 3 database-dependent test classes.
2. **Production Identity Provider (IdP)**: Requires Keycloak or government SSO with valid JWKS endpoint and claims mapping (`district`, `state`, `roles`, `nationwide_access`).
3. **Private Object Storage**: Requires S3-compatible cloud storage for production evidence retention.
4. **Antivirus Scanning Daemon**: Requires operational antivirus service to transition scan status from `NOT_CONFIGURED` to `CLEAN`.
5. **Physical Load Test Environment**: Requires dedicated staging cluster to validate the 1,000 concurrent user design objective.
