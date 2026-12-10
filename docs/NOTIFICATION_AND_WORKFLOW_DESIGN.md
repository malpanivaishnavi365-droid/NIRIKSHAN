# NIRIKSHAN (निरीक्षण) — Notifications & Escalation Workflow
## Event-Driven Delivery & Priority Escalation

### 1. Architecture & Idempotency
The notification subsystem (`NotificationService.java`) provides in-app operational alert delivery to government officials:
- **Idempotency Protection**: Every notification event accepts an optional `idempotencyKey` (e.g. `notif-insp-12345`). Duplicate triggers within the event buffer are automatically suppressed.
- **Geographic & Role Scoping**: Notifications are targeted by role (`DISTRICT_REVIEWER`, `RISK_ANALYST`, `NIRIKSHAN_ADMIN`) and geographic boundaries (`district`, `state`).

---

### 2. Core Operational Event Triggers
1. **Inspection Submitted**: When a Field Inspector uploads site verification records, an alert is dispatched to the corresponding District Reviewer.
2. **Critical Assessment Identified**: Projects with $VPS \ge 80$ automatically trigger a High/Critical priority notification to the State Risk Analyst.
3. **Evidence Deficit Alert**: Projects with $C_{data} < 0.50$ flag missing documentation reminders.

---

### 3. Escalation Rules
- Verification priority escalates based on objective scoring thresholds:
  - **CRITICAL ($VPS \ge 80$)**: Immediate field audit scheduling recommended.
  - **HIGH ($60 \le VPS < 80$)**: Verification queue priority.
  - **MODERATE ($30 \le VPS < 60$)**: Routine inspection.
  - **LOW ($VPS < 30$)**: Standard periodic monitoring.
- **Regulatory Rule**: Escalations reflect verification priority only; they **never represent disciplinary findings or allegations of fraud**.
