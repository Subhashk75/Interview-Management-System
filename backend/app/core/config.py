import os
from typing import List, Union
from pydantic import AnyHttpUrl, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    PROJECT_NAME: str = "Enterprise Interview Management System (IMS)"
    VERSION: str = "1.0.0"
    API_V1_STR: str = "/api/v1"

    # Database
    DATABASE_URL: str = (
        "mysql+pymysql://root:Subhash%24707338@localhost:3306/ims_db"
    )

    # Security & JWT
    JWT_SECRET_KEY: str = "dGVzdC1zZWNyZXQta2V5LWV4YW1wbGUtMjU2LWJpdHMtbG9uZy1mb3Itand0LXRlc3Rz"
    JWT_ALGORITHM: str = "HS256"
    ACCESS_TOKEN_EXPIRE_MINUTES: int = 15
    REFRESH_TOKEN_EXPIRE_DAYS: int = 7

    # Refresh Cookie
    REFRESH_COOKIE_NAME: str = "ims_refresh_token"
    COOKIE_SECURE: bool = False
    COOKIE_SAMESITE: str = "lax"
    COOKIE_PATH: str = "/api/v1/auth"

    # Password Reset & Rate Limiting
    PASSWORD_RESET_TOKEN_EXPIRE_MINUTES: int = 15
    PASSWORD_RESET_RATE_LIMIT_WINDOW_MINUTES: int = 15
    PASSWORD_RESET_EMAIL_LIMIT: int = 3
    PASSWORD_RESET_IP_LIMIT: int = 10
    FRONTEND_RESET_PASSWORD_URL: str = "http://localhost:3000/reset-password"
    FRONTEND_LOGIN_URL: str = "http://localhost:3000/login"

    # CORS
    CORS_ALLOWED_ORIGINS: List[str] = [
        "http://localhost:3000",
        "http://127.0.0.1:3000",
    ]

    # Email / SMTP
    SMTP_HOST: str = "localhost"
    SMTP_PORT: int = 587
    SMTP_USERNAME: str = ""
    SMTP_PASSWORD: str = ""
    SMTP_AUTH: bool = False
    SMTP_STARTTLS: bool = True
    MAIL_FROM: str = "noreply@ims.local"

    # File Uploads
    UPLOAD_DIR: str = "./uploads/resumes"
    MAX_FILE_SIZE_MB: int = 10

    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )


settings = Settings()
