# NIRIKSHAN (निरीक्षण) — Field Inspection & Offline Workflow
## Mobile-First Inspection Lifecycle & Offline Synchronization

### 1. Field Verification Lifecycle
```
[ 1. Site Visit Assignment ]
              │
              ▼
[ 2. Offline Draft Capture ] (Local observation notes, stage selection, progress %)
              │
              ▼
[ 3. Geotagged Photo Capture ] (EXIF GPS & timestamp metadata preserved)
              │
              ▼
[ 4. Network Restored & Sync ] (POST /inspections/submit with offlineDraftId)
              │
              ▼
[ 5. Server Validation & Audit ] (GPS bounding, timestamp separation, audit event)
              │
              ▼
[ 6. Reviewer Notification ] (Dispatched to District Reviewer queue)
```

---

### 2. Offline Resilience (`offlineStorage.ts` & `FieldInspectionService.java`)
- **Timestamp Separation**: Submissions explicitly record both `clientCapturedAt` (recorded on device at inspection time) and `serverReceivedAt` (recorded upon successful transmission).
- **Deduplication**: Submissions include a client-generated `offlineDraftId`. Re-sending an already synchronized draft returns HTTP 200 with `ALREADY_SYNCHRONIZED` status, preventing duplicate records.
- **GPS Metadata**: Coordinates are validated for valid geographical bounds ($-90^\circ \le \text{lat} \le +90^\circ$, $-180^\circ \le \text{lon} \le +180^\circ$).
- **Fail-Closed Isolation**: Field Inspectors do not have access to AI risk scores or financial dossiers, preventing confirmation bias during physical inspections.
