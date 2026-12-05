import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * JUnit 5 tests for the {@link Board} class.
 */
public class BoardTest {

    // Shared 5x5 valid test map used by all valid-board tests.
    private static String[] testMap() {
        return new String[] {
            "#####",
            "#P..#",
            "#.#.#",
            "#...#",
            "#####"
        };
    }

    // 1. Player start position is row 1, column 1.
    @Test
    void playerStartsAtRow1Col1() {
        Board board = new Board(testMap());
        assertArrayEquals(new int[] { 1, 1 }, board.getPlayerStart());
    }

    // 2. Cell (0, 0) and cell (2, 2) are walls.
    @Test
    void wallCellsAreWalls() {
        Board board = new Board(testMap());
        assertTrue(board.isWall(0, 0));
        assertTrue(board.isWall(2, 2));
    }

    // 3. Cell (1, 1) and cell (3, 3) are NOT walls.
    @Test
    void openCellsAreNotWalls() {
        Board board = new Board(testMap());
        assertFalse(board.isWall(1, 1));
        assertFalse(board.isWall(3, 3));
    }

    // 4. A negative row (-1, 1) or negative column (1, -1) counts as a wall.
    @Test
    void negativeIndicesAreWalls() {
        Board board = new Board(testMap());
        assertTrue(board.isWall(-1, 1));
        assertTrue(board.isWall(1, -1));
    }

    // 5. A row or column past the board edge (5, 1) or (1, 5) counts as a wall.
    @Test
    void outOfBoundsIndicesAreWalls() {
        Board board = new Board(testMap());
        assertTrue(board.isWall(5, 1));
        assertTrue(board.isWall(1, 5));
    }

    // 6. Passing a map with no 'P' throws IllegalStateException.
    @Test
    void mapWithNoPlayerThrows() {
        String[] grid = {
            "#####",
            "#...#",
            "#.#.#",
            "#...#",
            "#####"
        };
        assertThrows(IllegalStateException.class, () -> new Board(grid));
    }

    // 7. Passing a map with two 'P' characters throws IllegalStateException.
    @Test
    void mapWithTwoPlayersThrows() {
        String[] grid = {
            "#####",
            "#P..#",
            "#.#.#",
            "#..P#",
            "#####"
        };
        assertThrows(IllegalStateException.class, () -> new Board(grid));
    }

    // 8. Passing a map with uneven row lengths throws IllegalArgumentException.
    @Test
    void mapWithUnevenRowsThrows() {
        String[] grid = {
            "#####",
            "#P..#",
            "#.#.#",
            "#...#",
            "####"
        };
        assertThrows(IllegalArgumentException.class, () -> new Board(grid));
    }
}
