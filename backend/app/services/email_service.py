import logging
import smtplib
from email.mime.multipart import MIMEMultipart
from email.mime.text import MIMEText
from typing import Optional
from app.core.config import settings

logger = logging.getLogger("email_service")


class EmailService:
    @staticmethod
    def send_email(to_email: str, subject: str, html_content: str, text_content: Optional[str] = None) -> bool:
        if not settings.SMTP_HOST or settings.SMTP_HOST == "localhost" and not settings.SMTP_AUTH:
            logger.info(
                f"[MOCK EMAIL DISPATCH] To: {to_email} | Subject: {subject}\n"
                f"Content: {text_content or html_content}"
            )
            return True

        try:
            msg = MIMEMultipart("alternative")
            msg["Subject"] = subject
            msg["From"] = settings.MAIL_FROM
            msg["To"] = to_email

            if text_content:
                msg.attach(MIMEText(text_content, "plain"))
            msg.attach(MIMEText(html_content, "html"))

            with smtplib.SMTP(settings.SMTP_HOST, settings.SMTP_PORT, timeout=10) as server:
                if settings.SMTP_STARTTLS:
                    server.starttls()
                if settings.SMTP_AUTH and settings.SMTP_USERNAME and settings.SMTP_PASSWORD:
                    server.login(settings.SMTP_USERNAME, settings.SMTP_PASSWORD)
                server.sendmail(settings.MAIL_FROM, [to_email], msg.as_string())
            logger.info(f"Email sent successfully to {to_email}")
            return True
        except Exception as ex:
            logger.warning(f"Failed to send email to {to_email}: {ex}")
            return False

    @classmethod
    def send_password_reset_email(cls, to_email: str, reset_token: str) -> bool:
        reset_url = f"{settings.FRONTEND_RESET_PASSWORD_URL}?token={reset_token}"
        subject = "Reset Your IMS Account Password"
        html = f"""
        <!DOCTYPE html>
        <html>
        <head><meta charset="utf-8"></head>
        <body style="font-family: Arial, sans-serif; line-height: 1.6; color: #333;">
            <div style="max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #e2e8f0; border-radius: 8px;">
                <h2 style="color: #2563eb;">Interview Management System</h2>
                <p>Hello,</p>
                <p>We received a request to reset your password. Click the link below to set a new password:</p>
                <p style="margin: 25px 0;">
                    <a href="{reset_url}" style="background-color: #2563eb; color: #ffffff; padding: 12px 24px; text-decoration: none; border-radius: 6px; font-weight: bold;">Reset Password</a>
                </p>
                <p>This password reset link will expire in <strong>{settings.PASSWORD_RESET_TOKEN_EXPIRE_MINUTES} minutes</strong>.</p>
                <p>If you did not request a password reset, please ignore this email.</p>
                <hr style="border: none; border-top: 1px solid #e2e8f0; margin: 20px 0;">
                <p style="font-size: 12px; color: #64748b;">Enterprise Interview Management System</p>
            </div>
        </body>
        </html>
        """
        text = f"Reset your password by visiting this link: {reset_url}\nLink expires in {settings.PASSWORD_RESET_TOKEN_EXPIRE_MINUTES} minutes."
        return cls.send_email(to_email, subject, html, text)

    @classmethod
    def send_temporary_credentials_email(cls, to_email: str, full_name: str, temp_password: str) -> bool:
        login_url = settings.FRONTEND_LOGIN_URL
        subject = "Welcome to IMS - Your Staff Account Credentials"
        html = f"""
        <!DOCTYPE html>
        <html>
        <head><meta charset="utf-8"></head>
        <body style="font-family: Arial, sans-serif; line-height: 1.6; color: #333;">
            <div style="max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #e2e8f0; border-radius: 8px;">
                <h2 style="color: #2563eb;">Interview Management System</h2>
                <p>Dear {full_name},</p>
                <p>Your internal staff account has been created by the system administrator.</p>
                <div style="background-color: #f8fafc; padding: 15px; border-radius: 6px; margin: 20px 0;">
                    <p style="margin: 5px 0;"><strong>Username:</strong> {to_email}</p>
                    <p style="margin: 5px 0;"><strong>Temporary Password:</strong> <code style="background: #e2e8f0; padding: 2px 6px; border-radius: 4px;">{temp_password}</code></p>
                </div>
                <p>For your security, you will be required to change this temporary password upon your first login.</p>
                <p style="margin: 25px 0;">
                    <a href="{login_url}" style="background-color: #2563eb; color: #ffffff; padding: 12px 24px; text-decoration: none; border-radius: 6px; font-weight: bold;">Sign In to IMS</a>
                </p>
                <hr style="border: none; border-top: 1px solid #e2e8f0; margin: 20px 0;">
                <p style="font-size: 12px; color: #64748b;">Enterprise Interview Management System</p>
            </div>
        </body>
        </html>
        """
        text = f"Hello {full_name},\nYour account has been created.\nEmail: {to_email}\nTemporary Password: {temp_password}\nPlease sign in at {login_url} and update your password."
        return cls.send_email(to_email, subject, html, text)
