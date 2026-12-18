"""Time to guess a password under four attack scenarios, as orders of magnitude."""

# Guesses per second for each scenario.
SCENARIOS = {
    "online_throttled": 100 / 3600,  # 100 guesses per hour (rate-limited login)
    "online_unthrottled": 10,  # 10 guesses per second
    "offline_slow": 1e4,  # slow hash such as bcrypt or Argon2
    "offline_fast": 1e10,  # fast hash such as MD5 or SHA-1, on GPUs
}

MINUTE = 60
HOUR = 60 * MINUTE
DAY = 24 * HOUR
MONTH = 2_629_746  # average month
YEAR = 31_556_952  # average Gregorian year
CENTURY = 100 * YEAR

# (upper bound in seconds, unit size, singular, plural)
UNITS = (
    (MINUTE, 1, "seconde", "secondes"),
    (HOUR, MINUTE, "minute", "minutes"),
    (DAY, HOUR, "heure", "heures"),
    (MONTH, DAY, "jour", "jours"),
    (YEAR, MONTH, "mois", "mois"),
    (CENTURY, YEAR, "an", "ans"),
    (100 * CENTURY, CENTURY, "siècle", "siècles"),
)


def display_time(seconds: float) -> str:
    if seconds < 1:
        return "instantané"
    for bound, unit, singular, plural in UNITS:
        if seconds < bound:
            amount = int(seconds / unit + 0.5)
            return f"{amount} {singular if amount == 1 else plural}"
    return "plus de 100 siècles"


def crack_times(guesses: float) -> dict[str, dict]:
    times = {}
    for name, rate in SCENARIOS.items():
        seconds = guesses / rate
        times[name] = {"seconds": seconds, "display": display_time(seconds)}
    return times
