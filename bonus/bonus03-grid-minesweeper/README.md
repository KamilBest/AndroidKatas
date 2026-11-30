# bonus03 · Grid game: Minesweeper + BFS

**Difficulty:** medium · **Time:** 60–90 min · **Category:** Algorithms · grids and BFS · **Type:** implement

## Goal
Write the logic of Minesweeper and a shortest path search in a maze. There is no graphics; the game state is an immutable object.

Two classic grid problems:
- **Minesweeper:** a board with hidden mines. Revealing a cell shows either a mine (you lose) or the number of mines around it. Revealing a cell with 0 mines around also opens the whole empty area around it. You win when every cell without a mine is revealed.
- **Shortest path:** in a maze with walls (`#`), find the shortest route between two cells, moving only up, down, left and right.

Both use the same algorithm, breadth-first search (BFS).

- **Code:** `src/main/kotlin/katas/bonus03/Minesweeper.kt` and `Pathfinding.kt`
- **Tests:** `src/test/kotlin/katas/bonus03/MinesweeperTest.kt`
- **Run:** `./gradlew :bonus03-grid-minesweeper:test`

## Task
Positions are `Pos(x, y)`: `x` is the column, `y` is the row, and `(0, 0)` is the top-left corner. A board of width 4 has columns 0–3.

### A. Minesweeper
`Game` is a `data class` with sets of positions: `mines`, `revealed` and `flagged`, plus a `status`. It is immutable: every action returns a **new** `Game` (use `copy(...)`), or the **same object** when nothing changes. The tests check "nothing changes" with `assertSame`, so return `this` in those cases, not an equal copy.

1. **`adjacentMines(pos)`**: count the mines among the 8 neighbours of `pos` (also diagonal). The cell itself doesn't count.

2. **`reveal(pos)`**: open a cell.
   - Return `this` without changes when: the game is already over (`WON` or `LOST`), `pos` is outside the board, or the cell has a flag.
   - The cell is a mine → `status = LOST`. `render()` must then show every mine.
   - The cell has 1 or more mines around → reveal only this cell.
   - The cell has 0 mines around → reveal it and *flood fill*: also reveal its neighbours; for every revealed neighbour that also has 0 mines around, continue from it. The result is the whole empty area plus its border of numbers. Flagged cells are never revealed by the fill.
   - After revealing, if every cell without a mine is revealed, set `status = WON`.
   - Use a queue, not recursion: the test with a 400 × 400 board would overflow the stack with recursion.

3. **`toggleFlag(pos)`**: put a flag on a hidden cell, or remove it if it is already there. On a revealed cell, return `this` without changes.

4. **`render()`**: draw the board as text, one character per cell, rows separated by `\n`, with no `\n` at the end:
   - `#` a hidden cell,
   - `F` a flag,
   - `*` a mine, shown for every mine once the game is `LOST`,
   - `.` a revealed cell with 0 mines around,
   - `1`–`8` a revealed cell with that many mines around.

   Example: a 4 × 3 board with a mine at `(3, 0)`, after revealing `(0, 2)`:
   ```
   ..1#
   ..11
   ....
   ```

### B. Shortest path
5. **`shortestPath(grid, from, to)`**: `grid` is a list of rows; `#` is a wall and every other character is free. Moves go up, down, left and right only.
   - Return the list of positions from `from` to `to`, both included, where each step moves by exactly one cell.
   - The path must be the shortest one.
   - When `from == to`, return a list with that one position.
   - When there is no way through, return `null`.

**Extra (optional):** write one generic function `bfs(start, neighbours)` and use it both for the flood fill and for the path search.

## Background

### Breadth-first search (BFS)
BFS explores a graph (here: a grid of cells) layer by layer. It visits the start, then all cells 1 step away, then all cells 2 steps away, and so on. It needs:
- a **queue** of cells to visit (first in, first out): `ArrayDeque` with `addLast` and `removeFirst`,
- a **visited** set, so each cell is added to the queue only once.

Because cells come out of the queue in order of distance, the first time BFS reaches the target is through a shortest path. With a stack instead of a queue you would get depth-first search, which finds *a* path, not the shortest one.

```kotlin
data class Cell(val row: Int, val col: Int)

fun reachable(start: Cell, isFree: (Cell) -> Boolean): Set<Cell> {
    val visited = mutableSetOf(start)
    val queue = ArrayDeque(listOf(start))
    while (queue.isNotEmpty()) {
        val current = queue.removeFirst()
        for (next in listOf(
            Cell(current.row - 1, current.col), Cell(current.row + 1, current.col),
            Cell(current.row, current.col - 1), Cell(current.row, current.col + 1),
        )) {
            if (isFree(next) && visited.add(next)) queue.addLast(next)   // add() returns false if already there
        }
    }
    return visited
}
```

Read more: [ArrayDeque](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.collections/-array-deque/), [Breadth-first search (Wikipedia)](https://en.wikipedia.org/wiki/Breadth-first_search)

### Rebuilding the path
BFS by itself only tells you that the target is reachable. To get the path, remember for each cell where you came from: when you add `next` to the queue from `current`, store `cameFrom[next] = current`. When you reach the target, walk back through `cameFrom` until you reach the start, then reverse the list.

```kotlin
val path = generateSequence(target) { cameFrom[it] }.toList().reversed()   // start … target
```

### Flood fill
The Minesweeper fill is BFS with one extra rule: every cell taken from the queue is revealed, but its neighbours are added to the queue only if the cell itself has 0 mines around. A cell with a number is revealed and stops the spreading, which is why the empty area gets a border of numbers.

### Why a queue and not recursion
A recursive fill calls itself for every neighbour. On a 400 × 400 board that is up to 160 000 nested calls, and the JVM stack runs out (`StackOverflowError`). A queue keeps the waiting cells on the heap, which has far more room.

### Immutable state with sets
Keeping `revealed` and `flagged` as `Set<Pos>` instead of 2D arrays makes the state easy to copy and compare: `copy(revealed = revealed + newCells)` creates a new `Game`, and the old one stays the same. `pos in mines` is a quick check. For the grid in part B, `grid.getOrNull(y)?.getOrNull(x)` returns `null` outside the grid instead of throwing.

Read more: [Data classes: copying](https://kotlinlang.org/docs/data-classes.html#copying), [Collections overview](https://kotlinlang.org/docs/collections-overview.html)
