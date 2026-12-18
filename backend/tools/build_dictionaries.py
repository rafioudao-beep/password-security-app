"""Build the ranked dictionaries used by the password analyzer.

Downloads each source at a pinned version, checks its SHA-256, then writes one
file per dictionary to app/data/dictionaries/ (one word per line, most frequent
first). Run once from backend/: `uv run python tools/build_dictionaries.py`.
The generated files are committed; tests and the app never download anything.
Sources and licences are listed in the NOTICE file at the repository root.
"""

import csv
import hashlib
import io
import re
import unicodedata
import urllib.request
import zipfile
from collections import Counter
from pathlib import Path

OUT_DIR = Path(__file__).resolve().parent.parent / "app" / "data" / "dictionaries"

ZXCVBN = "https://raw.githubusercontent.com/dropbox/zxcvbn/67c4ece9efc40c9d0a1d7d995b2b22a91be500c2/data/"
RICHELIEU = (
    "https://raw.githubusercontent.com/tarraschk/richelieu/"
    "04c9b968ea53c96f07398eeca2b81e004bf41f3e/french_passwords_top20000.txt"
)
FREQUENCY_WORDS = (
    "https://raw.githubusercontent.com/hermitdave/FrequencyWords/"
    "525f9b560de45753a5ea01069454e72e9aa541c6/content/2018/fr/fr_50k.txt"
)
INSEE_FIRST_NAMES = "https://www.insee.fr/fr/statistiques/fichier/7633685/nat2022_csv.zip"

SHA256 = {
    ZXCVBN + "passwords.txt": "6313cc5ef683a0461416318ee3b16f3d771a3cd10ea2aae54571d27ff95d951f",
    ZXCVBN + "english_wikipedia.txt": (
        "d328355469e93df15b091fd20a8fd171e056e5a870b65bcf08298a4eb93a6160"
    ),
    ZXCVBN + "us_tv_and_film.txt": (
        "b0704e8a43437ce98d088e224a4976212cc1abd6ad33c4b0eaddefb3d5ca982d"
    ),
    ZXCVBN + "surnames.txt": "4ec7babc98a4ed0347b97fe26d7df34520c577c4e587abf8924e8ddd6939a01d",
    ZXCVBN + "female_names.txt": "9067937d9acdafb6c92683ce343dff785db5224b40df05723964adb3d41055ae",
    ZXCVBN + "male_names.txt": "cc68490c2ef895961f568833130f90f43a41f0a4fffb1990d84bbadd0b405c63",
    RICHELIEU: "094cda0b34492992f68c2aaca7a076f46184365f4c4e614698fec5bffc0dac98",
    FREQUENCY_WORDS: "f81f7c570b6433764da99aa30f4dfb08d81c5926301377b709af23a13b1f9596",
    INSEE_FIRST_NAMES: "c13b45e770c684b3c8531f28b6e3eae62194dc6dc86205fa17e4c6447b01b81d",
}

PASSWORD_RE = re.compile(r"[\x21-\x7e]+")
WORD_RE = re.compile(r"[a-z]+")


def download(url: str) -> bytes:
    # Fixed HTTPS URLs from the table above, never user input.
    with urllib.request.urlopen(url, timeout=60) as response:  # noqa: S310
        data = response.read()
    digest = hashlib.sha256(data).hexdigest()
    if digest != SHA256[url]:
        raise SystemExit(f"SHA-256 mismatch for {url}: {digest}")
    return data


def fold(text: str) -> str:
    """Lowercase and strip accents character by character (same length)."""
    return "".join(unicodedata.normalize("NFKD", c.lower())[0] for c in text)


def first_column(data: bytes) -> list[str]:
    return [line.split()[0] for line in data.decode("utf-8").splitlines() if line.strip()]


def ranked(words, pattern: re.Pattern, limit: int | None = None) -> list[str]:
    """Keep valid words in order, without duplicates, up to `limit`."""
    seen: dict[str, None] = {}
    for word in words:
        word = word.lower()
        if pattern.fullmatch(word) and word not in seen:
            seen[word] = None
            if limit is not None and len(seen) == limit:
                break
    return list(seen)


def french_first_names(data: bytes, limit: int) -> list[str]:
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        text = archive.read("nat2022.csv").decode("utf-8")
    totals: Counter[str] = Counter()
    for row in csv.DictReader(io.StringIO(text), delimiter=";"):
        name = row["preusuel"]
        if name.startswith("_"):  # _PRENOMS_RARES
            continue
        totals[fold(name).replace("-", "").replace("'", "").replace(" ", "")] += int(row["nombre"])
    return ranked((name for name, _ in totals.most_common()), WORD_RE, limit)


def build() -> dict[str, list[str]]:
    return {
        "passwords": ranked(first_column(download(ZXCVBN + "passwords.txt")), PASSWORD_RE, 30_000),
        "passwords_fr": ranked(first_column(download(RICHELIEU)), PASSWORD_RE),
        "english_wikipedia": ranked(
            first_column(download(ZXCVBN + "english_wikipedia.txt")), WORD_RE, 30_000
        ),
        "us_tv_and_film": ranked(
            first_column(download(ZXCVBN + "us_tv_and_film.txt")), WORD_RE, 20_000
        ),
        "surnames": ranked(first_column(download(ZXCVBN + "surnames.txt")), WORD_RE, 10_000),
        "female_names": ranked(first_column(download(ZXCVBN + "female_names.txt")), WORD_RE),
        "male_names": ranked(first_column(download(ZXCVBN + "male_names.txt")), WORD_RE),
        "french": ranked(
            (fold(w) for w in first_column(download(FREQUENCY_WORDS))), WORD_RE, 30_000
        ),
        "french_first_names": french_first_names(download(INSEE_FIRST_NAMES), 10_000),
    }


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    for name, words in build().items():
        (OUT_DIR / f"{name}.txt").write_text("\n".join(words) + "\n", encoding="utf-8")
        print(f"{name}: {len(words)} words")


if __name__ == "__main__":
    main()
