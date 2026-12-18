"""Keyboard pattern matcher: runs of neighbouring keys on QWERTY and AZERTY."""

from app.analysis.match import Match

# Rows of keys (unshifted char then shifted char) with the column of the first key.
# Each row is offset by half a key, so the key above-left of (c, r) is (c, r - 1).
LAYOUTS = {
    "qwerty": [
        (0, "`~ 1! 2@ 3# 4$ 5% 6^ 7& 8* 9( 0) -_ =+"),
        (1, "qQ wW eE rR tT yY uU iI oO pP [{ ]} \\|"),
        (1, "aA sS dD fF gG hH jJ kK lL ;: '\""),
        (1, "zZ xX cC vV bB nN mM ,< .> /?"),
    ],
    "azerty": [
        (0, "² &1 é2 \"3 '4 (5 -6 è7 _8 ç9 à0 )° =+"),
        (1, "aA zZ eE rR tT yY uU iI oO pP ^¨ $£"),
        (1, "qQ sS dD fF gG hH jJ kK lL mM ù% *µ"),
        (0, "<> wW xX cC vV bB nN ,? ;. :/ !§"),
    ],
}

# Neighbour order: left, upper-left, upper-right, right, lower-right, lower-left.
DIRECTIONS = ((-1, 0), (0, -1), (1, -1), (1, 0), (0, 1), (-1, 1))


def _build_graph(rows: list[tuple[int, str]]) -> dict[str, list[str | None]]:
    keys = {}
    for r, (start, row) in enumerate(rows):
        for k, key in enumerate(row.split(" ")):
            keys[(start + k, r)] = key
    graph: dict[str, list[str | None]] = {}
    for (c, r), key in keys.items():
        neighbours = [keys.get((c + dc, r + dr)) for dc, dr in DIRECTIONS]
        for char in key:
            graph[char] = neighbours
    return graph


GRAPHS = {name: _build_graph(rows) for name, rows in LAYOUTS.items()}

# Starting positions (number of characters) and average number of neighbours.
GRAPH_STATS = {
    name: (len(graph), sum(sum(n is not None for n in adj) for adj in graph.values()) / len(graph))
    for name, graph in GRAPHS.items()
}

# Characters typed with Shift (second char of a two-char key).
SHIFTED = {
    name: {key[1] for _, row in rows for key in row.split(" ") if len(key) == 2}
    for name, rows in LAYOUTS.items()
}


def spatial_matches(password: str) -> list[Match]:
    matches = []
    for name, graph in GRAPHS.items():
        matches.extend(_spatial_for_graph(password, name, graph))
    matches.sort(key=lambda m: (m.i, m.j))
    return matches


def _spatial_for_graph(password: str, name: str, graph) -> list[Match]:
    matches = []
    n = len(password)
    i = 0
    while i < n - 1:
        j = i + 1
        last_direction = None
        turns = 0
        shifted = 1 if password[i] in SHIFTED[name] else 0
        while True:
            found = False
            if j < n:
                cur = password[j]
                for direction, key in enumerate(graph.get(password[j - 1], ())):
                    if key is not None and cur in key:
                        found = True
                        if cur in SHIFTED[name] and key.index(cur) == 1:
                            shifted += 1
                        if direction != last_direction:
                            turns += 1
                            last_direction = direction
                        break
            if found:
                j += 1
                continue
            if j - i > 2:
                matches.append(
                    Match(
                        "spatial",
                        i,
                        j - 1,
                        password[i:j],
                        graph=name,
                        turns=turns,
                        shifted_count=shifted,
                    )
                )
            i = j
            break
    return matches
