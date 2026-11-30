import hashlib
import secrets
import string
import bcrypt


def verify_password(plain_password: str, hashed_password: str) -> bool:
    try:
        return bcrypt.checkpw(
            plain_password.encode("utf-8"),
            hashed_password.encode("utf-8"),
        )
    except Exception:
        return False


def get_password_hash(password: str) -> str:
    salt = bcrypt.gensalt(rounds=10)
    return bcrypt.hashpw(password.encode("utf-8"), salt).decode("utf-8")


def generate_secure_token(length: int = 32) -> str:
    """Generates a cryptographically secure URL-safe random string."""
    return secrets.token_urlsafe(length)


def hash_token_sha256(token: str) -> str:
    """Returns SHA-256 hexadecimal digest of a token."""
    return hashlib.sha256(token.encode("utf-8")).hexdigest()


def generate_temporary_password(length: int = 16) -> str:
    """Generates a secure temporary password containing uppercase, lowercase, digits, and symbols."""
    uppercase = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    lowercase = "abcdefghijkmnpqrstuvwxyz"
    digits = "23456789"
    symbols = "!@#$%"
    all_chars = uppercase + lowercase + digits + symbols

    # Ensure at least one character from each category
    password = [
        secrets.choice(uppercase),
        secrets.choice(lowercase),
        secrets.choice(digits),
        secrets.choice(symbols),
    ]
    password += [secrets.choice(all_chars) for _ in range(length - 4)]
    # Shuffle cryptographically
    shuffled = "".join(secrets.choice(password) for _ in range(length))
    # Better shuffle with secrets
    pw_list = list(password)
    for i in range(len(pw_list) - 1, 0, -1):
        j = secrets.randbelow(i + 1)
        pw_list[i], pw_list[j] = pw_list[j], pw_list[i]
    return "".join(pw_list)
