import pytest

from app.analysis.crack_times import crack_times, display_time


@pytest.mark.parametrize(
    "seconds, text",
    [
        (0.5, "instantané"),
        (1, "1 seconde"),
        (45, "45 secondes"),
        (90, "2 minutes"),
        (3 * 3600, "3 heures"),
        (86400, "1 jour"),
        (45 * 86400, "1 mois"),
        (2 * 31556952, "2 ans"),
        (250 * 31556952, "3 siècles"),
        (1e6 * 31556952, "plus de 100 siècles"),
    ],
)
def test_display_time(seconds, text):
    assert display_time(seconds) == text


def test_crack_times_use_scenario_rates():
    t = crack_times(1e4)
    assert t["offline_slow"]["seconds"] == 1
    assert t["online_unthrottled"]["display"] == "17 minutes"
    assert set(t) == {"online_throttled", "online_unthrottled", "offline_slow", "offline_fast"}
