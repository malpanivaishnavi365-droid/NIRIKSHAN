import os
from pydantic_settings import BaseSettings


class Settings(BaseSettings):
    PROJECT_NAME: str = "NIRIKSHAN AI Service"
    API_V1_STR: str = "/api/v1"
    VERSION: str = "0.1.0"
    ENVIRONMENT: str = os.getenv("ENVIRONMENT", "development")
    LOG_LEVEL: str = os.getenv("LOG_LEVEL", "INFO")

    # Engine model artifact directories (placeholders for Phase 2/3)
    MODELS_DIR: str = os.getenv("MODELS_DIR", "./models")

    # Weights for Verification-Priority Score computation
    WEIGHT_COST_ANOMALY: float = 0.20
    WEIGHT_DUPLICATE_DETECTION: float = 0.25
    WEIGHT_DELAY_PREDICTION: float = 0.15
    WEIGHT_PROGRESS_EXPENDITURE: float = 0.20
    WEIGHT_VISUAL_EVIDENCE: float = 0.20

    class Config:
        case_sensitive = True


settings = Settings()
