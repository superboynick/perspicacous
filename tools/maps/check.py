"""Validate the six hand-built maps and measure ideal grid routes. No game dependencies."""

from argparse import ArgumentParser
from heapq import heappop, heappush
from pathlib import Path


MAPS = Path(__file__).resolve().parents[2] / "src/main/resources/maps"
FLOOR = ".@SEHWg+"
TILES = FLOOR + "#vc^=%"
AXES = ((0, -1), (1, 0), (0, 1), (-1, 0))
DIAGONALS = ((1, 1), (1, -1), (-1, 1), (-1, -1))


def load(level):
    rows = (MAPS / f"{level:02d}.txt").read_text(encoding="ascii").splitlines()
    if len(rows) < 3 or len(rows[0]) < 3:
        raise ValueError("empty map")
    width = len(rows[0])
    grid = {}
    for y, row in enumerate(rows):
        if len(row) != width:
            raise ValueError(f"row {y} has {len(row)} cells, expected {width}")
        for x, char in enumerate(row):
            border = x in (0, width - 1) or y in (0, len(rows) - 1)
            if char not in TILES or (border and char != "#"):
                raise ValueError(f"bad tile {char!r} at {(x, y)}")
            grid[x, y] = char
    places = {char: [p for p in grid if grid[p] == char] for char in TILES}
    for tile, count in [("@", 1), ("E", 1), ("S", level + 2),
                        ("W", level), ("H", [0, 1, 1, 2, 2, 3][level - 1])]:
        if len(places[tile]) != count:
            raise ValueError(f"expected {count} {tile} tiles")
    start, = places["@"]
    x, y = start
    if "".join(grid.get((x, y - i), "#") for i in range(1, 5)) != "...S":
        raise ValueError("first seal must be four cells ahead")
    for tile in "cv%":
        for x, y in places[tile]:
            if not any(grid[x + dx, y + dy] in FLOOR and grid[x - dx, y - dy] in FLOOR
                       and (tile != "c" or grid[x + dy, y + dx] == grid[x - dy, y - dx] == "#")
                       for dx, dy in AXES[:2]):
                raise ValueError(f"blocked approach to {tile} at {(x, y)}")
    for x, y in places["^"]:
        if not any(grid[x + dx, y + dy] == "=" and grid[x - dx, y - dy] in FLOOR
                   for dx, dy in AXES):
            raise ValueError(f"pad at {(x, y)} needs a run-up opposite its platform")

    # Flood with every obstacle and every special traversal tile closed.
    queue = [start]
    distance = {start: 0}
    for x, y in queue:
        for dx, dy in AXES:
            q = x + dx, y + dy
            if q not in distance and grid[q] in FLOOR:
                distance[q] = distance[x, y] + 1
                queue.append(q)
    missing = [(p, c) for p, c in grid.items() if c in FLOOR and p not in distance]
    if missing:
        raise ValueError(f"unreachable floor {missing}")
    hunters = sorted(distance[p] for p in places["H"])
    if hunters and hunters[0] < 25:
        raise ValueError("hunter closer than 25 walking steps to the start")
    return grid, start, places["S"], places["E"][0], hunters


def route(grid, start, seals, finish, fast=False, shoot=False):
    # Ground baseline visits every seal centre. The fast model permits diagonals
    # and special traversal but only lets a pad or platform feed another platform.
    allowed = FLOOR + ("vc%^=" if fast else "")
    cells = {p for p in grid if grid[p] in allowed}
    edges, bits = {}, {}
    for x, y in cells:
        p = x, y
        edges[p] = []
        for dx, dy in AXES + (DIAGONALS if fast else ()):
            q = x + dx, y + dy
            if q not in cells or (grid[q] == "=" and grid[p] not in "^="):
                continue
            if dx and dy and (grid[x + dx, y] not in FLOOR or grid[x, y + dy] not in FLOOR):
                continue
            edges[p].append((q, 2 ** 0.5 if dx and dy else 1))

        bits[p] = 0
        for i, (sx, sy) in enumerate(seals):
            if p == (sx, sy):
                bits[p] |= 1 << i
            elif shoot and grid[p] in FLOOR and 16 * ((sx - x) ** 2 + (sy - y) ** 2) <= 11 ** 2:
                # Check cells crossed by the short shot, conservatively blocking corners.
                if all(grid[a, b] in FLOOR
                       for a in range(min(x, sx), max(x, sx) + 1)
                       for b in range(min(y, sy), max(y, sy) + 1)):
                    bits[p] |= 1 << i

    # Dijkstra state contains both position and the set of broken seals.
    pending = [(0, start, 0)]
    best = {(start, 0): 0}
    previous = {}
    while pending:
        length, p, mask = heappop(pending)
        if length > best[p, mask]:
            continue
        if p == finish and mask == (1 << len(seals)) - 1:
            path = [(p, mask)]
            while path[-1] in previous:
                path.append(previous[path[-1]])
            return length, path[::-1]
        for q, cost in edges[p]:
            state = q, mask | bits[q]
            if length + cost < best.get(state, float("inf")):
                best[state] = length + cost
                previous[state] = p, mask
                heappush(pending, (length + cost, *state))
    raise ValueError("no route")


def turns(path, grid):
    points = []
    for i, ((x, y), mask) in enumerate(path):
        if 0 < i < len(path) - 1:
            (ax, ay), prev = path[i - 1]
            (bx, by), _ = path[i + 1]
            if mask == prev and grid[x, y] in FLOOR and (ax + bx, ay + by) == (2 * x, 2 * y):
                continue
        points.append(f"{x},{y}" + ("*" if i and mask != path[i - 1][1] else ""))
    return "  ".join(points)


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("levels", nargs="*", type=int, help="level numbers (default 1-6)")
    parser.add_argument("--paths", action="store_true", help="show turns, * marks the seal events")
    args = parser.parse_args()
    for level in args.levels or range(1, 7):
        if not 1 <= level <= 6:
            parser.error("level numbers are 1 to 6")
        grid, start, seals, finish, hunters = load(level)
        print(f"{level:02d}   hunter gaps (cells) {hunters}")
        for label, fast, shoot in [("walk", False, False), ("cut", True, False), ("shot", True, True)]:
            cells, path = route(grid, start, seals, finish, fast, shoot)
            print(f"  {label}  {4 * cells:6.1f} m   {0.4 * cells:5.1f} s")
            if args.paths:
                print("    " + turns(path, grid))


if __name__ == "__main__":
    main()
