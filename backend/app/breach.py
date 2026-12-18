"""Check a password against known leaks with the Pwned Passwords range API.

Only the first 5 hex characters of the password's SHA-1 leave the machine
(k-anonymity); the service answers with every known suffix for that prefix,
padded with fake entries, and the comparison happens here. Nothing in this
module logs or stores the password, its hash or the prefix.
"""

import hashlib
import http.client
import re
import urllib.request
from collections.abc import Callable

RANGE_URL = "https://api.pwnedpasswords.com/range/{}"
TIMEOUT_SECONDS = 5
MAX_RESPONSE_BYTES = 1024 * 1024
USER_AGENT = "password-security-app"
PREFIX_LENGTH = 5

UNAVAILABLE = {"status": "unavailable", "count": 0}
SUFFIX_PATTERN = re.compile(r"[0-9A-F]{35}")


def fetch_range(prefix: str) -> str:
    """Return the raw range response for `prefix`; raise on any failure."""
    request = urllib.request.Request(  # noqa: S310 (fixed https URL)
        RANGE_URL.format(prefix),
        headers={"Add-Padding": "true", "User-Agent": USER_AGENT},
    )
    with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as response:  # noqa: S310
        data = response.read(MAX_RESPONSE_BYTES + 1)
    if len(data) > MAX_RESPONSE_BYTES:
        raise ValueError("response too large")
    return data.decode("utf-8")


def check_breach(password: str, fetch: Callable[[str], str] | None = None) -> dict:
    """Return {"status": "found"|"not_found"|"unavailable", "count": n}."""
    digest = hashlib.sha1(password.encode("utf-8"), usedforsecurity=False).hexdigest().upper()
    prefix, suffix = digest[:PREFIX_LENGTH], digest[PREFIX_LENGTH:]
    try:
        text = (fetch or fetch_range)(prefix)
        found = 0
        valid_lines = 0
        for line in text.splitlines():
            if not line.strip():
                continue
            candidate, separator, count = line.partition(":")
            candidate = candidate.strip().upper()
            if not separator or not SUFFIX_PATTERN.fullmatch(candidate):
                return dict(UNAVAILABLE)  # not a Pwned Passwords answer (proxy, portal...)
            occurrences = int(count)
            valid_lines += 1
            # Padding entries have a count of 0: they are not leaks.
            if candidate == suffix and occurrences > 0:
                found = occurrences
    # http.client errors (truncated or malformed answers) are not OSError subclasses.
    except (OSError, ValueError, http.client.HTTPException):
        return dict(UNAVAILABLE)
    if valid_lines == 0:
        # A padded answer always has hundreds of lines: an empty one proves nothing.
        return dict(UNAVAILABLE)
    if found:
        return {"status": "found", "count": found}
    return {"status": "not_found", "count": 0}
