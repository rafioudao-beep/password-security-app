"""Compare our scores with zxcvbn (dev dependency, used as a reference only)."""

from pathlib import Path

from zxcvbn import zxcvbn

from app.analysis import analyze

SAMPLES = Path(__file__).resolve().parent / "data" / "comparison_samples.txt"


def load_samples() -> list[str]:
    lines = SAMPLES.read_text(encoding="utf-8").splitlines()
    return [line for line in lines if line and not line.startswith("#")]


def test_scores_agree_with_zxcvbn_on_95_percent():
    samples = load_samples()
    assert len(samples) >= 100
    diffs = []
    for pw in samples:
        ours, ref = analyze(pw)["score"], zxcvbn(pw)["score"]
        if ours != ref:
            diffs.append((pw, ours, ref))
    agreement = 1 - len(diffs) / len(samples)
    assert agreement >= 0.95, "\n".join(f"{pw!r}: ours={o} zxcvbn={r}" for pw, o, r in diffs)
