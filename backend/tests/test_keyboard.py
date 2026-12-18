from app.analysis.keyboard import GRAPH_STATS, spatial_matches


def runs(pw):
    return [(m.graph, m.i, m.j, m.turns, m.shifted_count) for m in spatial_matches(pw)]


def test_qwerty_row():
    assert ("qwerty", 0, 5, 1, 0) in runs("qwerty")
    assert ("azerty", 2, 5, 1, 0) in runs("qwerty")  # "erty" is shared


def test_azerty_row():
    assert ("azerty", 0, 5, 1, 0) in runs("azerty")


def test_azerty_home_row():
    assert ("azerty", 0, 3, 1, 0) in runs("qsdf")


def test_qwerty_column():
    assert ("qwerty", 0, 3, 1, 0) in runs("1qaz")


def test_turns_counted():
    assert ("qwerty", 0, 4, 2, 0) in runs("qwedc")


def test_shift_counted():
    assert ("qwerty", 0, 5, 1, 1) in runs("Qwerty")


def test_short_runs_ignored():
    assert runs("qw") == []


def test_graph_stats_qwerty_has_94_positions():
    assert GRAPH_STATS["qwerty"][0] == 94
    assert 0 < GRAPH_STATS["qwerty"][1] < 6
