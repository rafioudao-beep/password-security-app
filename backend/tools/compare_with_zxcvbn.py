"""Print a Markdown comparison of our analyzer with zxcvbn on the test samples.

Run from backend/: `uv run python tools/compare_with_zxcvbn.py`
(zxcvbn is a dev dependency, used only as a reference).
"""

import math
import sys
from pathlib import Path

from zxcvbn import zxcvbn

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from app.analysis import analyze  # noqa: E402

SAMPLES = Path(__file__).resolve().parent.parent / "tests" / "data" / "comparison_samples.txt"


def main() -> None:
    lines = SAMPLES.read_text(encoding="utf-8").splitlines()
    samples = [line for line in lines if line and not line.startswith("#")]
    rows = []
    for pw in samples:
        ours, ref = analyze(pw), zxcvbn(pw)
        rows.append(
            (
                pw,
                ours["score"],
                ref["score"],
                ours["guesses_log10"],
                round(math.log10(ref["guesses"]), 2),
            )
        )
    same = sum(o == r for _, o, r, _, _ in rows)
    print(f"Accord : {same}/{len(rows)} ({100 * same / len(rows):.0f} %)\n")
    print(
        "| Mot de passe | Score (projet) | Score (zxcvbn) | log10 essais (projet) | "
        "log10 essais (zxcvbn) |"
    )
    print("|---|---|---|---|---|")
    for pw, o, r, og, rg in rows:
        if o != r:
            print(f"| `{pw}` | {o} | {r} | {og} | {rg} |")


if __name__ == "__main__":
    main()
