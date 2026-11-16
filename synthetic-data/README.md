# NIRIKSHAN Synthetic Data Generation & Seeding Framework

This module provides reproducible synthetic data generation and database seeding scripts for the NIRIKSHAN platform.

## Important Safeguards & Methodological Principles

1. **Synthetic & Heuristic Nature**: All generated datasets, rates, confidence values, and contractor profiles are synthetic fixtures generated for system validation, performance testing, and UI workflow demonstrations. They **do not represent actual government records**, real contractors, live eSAKSHI data, or verified field audits.
2. **Deterministic & Reproducible**: Data generators utilize fixed seeds (e.g., `seed=42`) ensuring identical datasets across development and test environments.
3. **Artifact Decoupling**: Generated outputs are exported as structured JSON and CSV fixtures in `fixtures/` and ingested into PostgreSQL + PostGIS via explicit database seeder scripts (`seeder/`).
4. **No Real-World Predictive Claims**: Synthetic testing data is used to verify pipeline execution and explainability schemas; no claims of real-world statistical predictive accuracy are made without ground-truth calibration against authorized historical data.

## Directory Layout

```
synthetic-data/
├── README.md               # Methodological and usage instructions
├── requirements.txt        # Python dependencies for generator & seeder
├── generator/              # Generators for projects, MB folios, bills, and evidence
│   ├── __init__.py
│   └── main.py             # Deterministic synthetic data generator (CLI)
├── fixtures/               # Exported JSON synthetic fixtures
│   ├── projects.json
│   ├── measurement_books.json
│   ├── mb_entries.json
│   ├── bills.json
│   ├── bill_mb_item_mappings.json
│   ├── evidence_records.json
│   ├── field_inspection_reports.json
│   └── assessment_requests.json
└── seeder/                 # Database ingestion scripts for PostgreSQL/PostGIS (Planned)
    └── __init__.py
```

## Running the Synthetic Generator

The generator uses Python's standard library and does not require third-party dependencies.

### Default Generation (seed=42)
```bash
python synthetic-data/generator/main.py
```
This generates exactly 5 relational MPLADS projects and all associated records in `synthetic-data/fixtures/`.

### Custom Deterministic Seed
You can specify any integer seed to generate an alternate reproducible dataset:
```bash
python synthetic-data/generator/main.py --seed 101
```

### Specifying a Custom Output Directory
```bash
python synthetic-data/generator/main.py --seed 42 --output-dir ./custom_fixtures
```

## Running Verification Tests

To verify determinism, relational referential integrity, and Pydantic schema validation:
```bash
cd ai-service
python -m unittest discover -s tests -p "test_*.py"
```
