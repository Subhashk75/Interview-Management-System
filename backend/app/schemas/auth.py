from typing import Optional
from pydantic import BaseModel, ConfigDict, EmailStr, Field
from app.schemas.user import UserDto


class LoginRequest(BaseModel):
    email: EmailStr
    password: str
    rememberMe: bool = False


class LoginResponse(BaseModel):
    accessToken: str
    refreshToken: str
    tokenType: str = "Bearer"
    expiresIn: int
    rememberMe: bool = False
    user: UserDto

    model_config = ConfigDict(populate_by_name=True)


class CandidateRegisterRequest(BaseModel):
    fullName: str
    username: str
    email: EmailStr
    phone: Optional[str] = None
    password: str
    confirmPassword: str
    termsAccepted: bool = True


class ForgotPasswordRequest(BaseModel):
    email: EmailStr


class ResetPasswordRequest(BaseModel):
    token: str
    newPassword: str
    confirmPassword: str


class ChangePasswordRequest(BaseModel):
    currentPassword: str
    newPassword: str
    confirmPassword: str
