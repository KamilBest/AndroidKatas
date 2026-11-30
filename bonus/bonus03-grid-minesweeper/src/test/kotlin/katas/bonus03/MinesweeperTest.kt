package katas.bonus03

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

/** Checks Minesweeper on a small 4 × 3 board. `assertSame` means: the move must return the same object, nothing changed. */
class MinesweeperTest {
    // 4x3, mine at (3,0):
    // . . 1 *
    // . . 1 1
    // . . . .
    private val game = Game(width = 4, height = 3, mines = setOf(Pos(3, 0)))

    @Test fun `adjacentMines counts mines among all 8 neighbours`() {
        assertEquals(1, game.adjacentMines(Pos(2, 0)))
        assertEquals(1, game.adjacentMines(Pos(2, 1)))
        assertEquals(0, game.adjacentMines(Pos(0, 0)))
        val dense = Game(3, 3, mines = setOf(Pos(0, 0), Pos(1, 0), Pos(2, 0), Pos(0, 1), Pos(2, 1), Pos(0, 2), Pos(1, 2), Pos(2, 2)))
        assertEquals(8, dense.adjacentMines(Pos(1, 1)))
    }

    @Test fun `revealing a cell with 0 mines around opens the whole area and wins`() {
        val after = game.reveal(Pos(0, 2))
        assertEquals(
            """
            ..1#
            ..11
            ....
            """.trimIndent(),
            after.render(),
        )
        assertEquals(Status.WON, after.status)
    }

    @Test fun `revealing a cell with a number opens only that cell`() {
        val after = game.reveal(Pos(2, 0))
        assertEquals(setOf(Pos(2, 0)), after.revealed)
        assertEquals(Status.PLAYING, after.status)
    }

    @Test fun `revealing a mine loses, shows the mine and blocks further moves`() {
        val after = game.reveal(Pos(3, 0))
        assertEquals(Status.LOST, after.status)
        assertEquals("###*\n####\n####", after.render())
        assertSame(after, after.reveal(Pos(0, 0)), "no moves after game over")
    }

    @Test fun `a flagged cell is not revealed, neither directly nor by the flood fill`() {
        val flagged = game.toggleFlag(Pos(3, 0)).toggleFlag(Pos(0, 1))
        assertEquals("###F\nF###\n####", flagged.render())
        assertSame(flagged, flagged.reveal(Pos(3, 0)))
        // (3, 2) has 0 mines around, so the fill spreads, but it must skip the flag at (0, 1).
        val opened = flagged.reveal(Pos(3, 2))
        assertEquals(true, Pos(0, 1) !in opened.revealed)
        // Toggling twice removes the flag again.
        assertEquals(game, game.toggleFlag(Pos(1, 1)).toggleFlag(Pos(1, 1)))
    }

    @Test fun `after losing every mine is shown, not only the one revealed`() {
        val twoMines = Game(width = 3, height = 1, mines = setOf(Pos(0, 0), Pos(2, 0)))
        assertEquals("*#*", twoMines.reveal(Pos(0, 0)).render())
    }

    @Test fun `a revealed cell cannot be flagged`() {
        val opened = game.reveal(Pos(2, 0))
        assertEquals(opened, opened.toggleFlag(Pos(2, 0)))
    }

    @Test fun `revealing outside the board changes nothing`() {
        assertSame(game, game.reveal(Pos(-1, 0)))
        assertSame(game, game.reveal(Pos(4, 0)))
    }

    @Test fun `the flood fill on a 400 × 400 board does not overflow the stack`() {
        val big = Game(400, 400, mines = setOf(Pos(399, 399)))
        assertEquals(Status.WON, big.reveal(Pos(0, 0)).status)
    }
}

/** Checks shortestPath in a maze where `#` is a wall. */
class PathfindingTest {
    private val maze = listOf(
        "S..#....",
        ".#.#.##.",
        ".#...#..",
        ".####.#.",
        "......#E",
    )

    @Test fun `finds a shortest path of 15 steps, each one cell up, down, left or right`() {
        val path = assertNotNull(shortestPath(maze, Pos(0, 0), Pos(7, 4)))
        assertEquals(Pos(0, 0), path.first())
        assertEquals(Pos(7, 4), path.last())
        assertEquals(15, path.size - 1)
        path.zipWithNext().forEach { (a, b) -> assertEquals(1, kotlin.math.abs(a.x - b.x) + kotlin.math.abs(a.y - b.y)) }
    }

    @Test fun `returns null when walls block the way`() {
        assertNull(shortestPath(listOf("S#E"), Pos(0, 0), Pos(2, 0)))
        assertNull(shortestPath(listOf("S.#"), Pos(0, 0), Pos(2, 0)))
    }

    @Test fun `returns just the start when start and end are the same`() {
        assertEquals(listOf(Pos(1, 0)), shortestPath(listOf("..."), Pos(1, 0), Pos(1, 0)))
    }
}
