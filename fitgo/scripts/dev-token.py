import base64
import hashlib
import hmac
import json
import time

KEY = base64.b64decode("AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=")


def b64(raw: bytes) -> str:
    return base64.urlsafe_b64encode(raw).rstrip(b"=").decode()


def make(user_id: int, role: str) -> str:
    now = int(time.time())
    header = {"alg": "HS256", "typ": "JWT"}
    payload = {
        "userId": user_id,
        "role": role,
        "tokenId": "manual-test-%d" % now,
        "typ": "access",
        "iat": now,
        "exp": now + 3600,
    }
    signing = b64(json.dumps(header, separators=(",", ":")).encode()) + "." + \
        b64(json.dumps(payload, separators=(",", ":")).encode())
    sig = hmac.new(KEY, signing.encode(), hashlib.sha256).digest()
    return signing + "." + b64(sig)


if __name__ == "__main__":
    print(make(258143446995308546, "STUDENT"))
