import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * JUnit 5 tests for the {@link GameState} class.
 *
 * All tests use the single shared map provided below. The player ('P')
 * starts at row 1, column 1:
 *   row 0: "#####"
 *   row 1: "#P..#"
 *   row 2: "#.#.#"
 *   row 3: "#... "   (note: (3,4) is a free space on the right edge)
 *   row 4: "#####"
 */
public class GameStateTest {

    // The one map required by the spec.
    private static String[] testMap() {
        return new String[] {
            "#####",
            "#P..#",
            "#.#.#",
            "#... ",
            "#####"
        };
    }

    // 1. direction = NONE: move returns false and position does not change.
    @Test
    void moveWithNoDirectionDoesNothing() {
        Board board = new Board(testMap());
        GameState state = new GameState(1, 1); // direction defaults to NONE

        assertFalse(state.move(board));
        assertEquals(1, state.getPlayerRow());
        assertEquals(1, state.getPlayerCol());
    }

    // 2. Moving into a free cell changes the position by exactly one.
    @Test
    void moveIntoFreeCellShiftsByOne() {
        Board board = new Board(testMap());
        GameState state = new GameState(1, 1);
        state.setDirection(GameState.Direction.EAST); // (1,2) is '.' free

        assertTrue(state.move(board));
        // Row unchanged, column advanced by exactly one.
        assertEquals(1, state.getPlayerRow());
        assertEquals(2, state.getPlayerCol());
    }

    // 3. Moving into a wall returns false and does not change the position.
    @Test
    void moveIntoWallIsBlocked() {
        Board board = new Board(testMap());
        GameState state = new GameState(1, 1);
        state.setDirection(GameState.Direction.NORTH); // (0,1) is '#' wall

        assertFalse(state.move(board));
        assertEquals(1, state.getPlayerRow());
        assertEquals(1, state.getPlayerCol());
    }

    // 4. The player cannot leave the grid. (3,4) is a free space with no wall
    //    to its east, but (3,5) is off the board, so the move must be refused.
    @Test
    void playerCannotLeaveGrid() {
        Board board = new Board(testMap());
        GameState state = new GameState(3, 4);
        state.setDirection(GameState.Direction.EAST); // (3,5) is out of bounds

        assertFalse(state.move(board));
        assertEquals(3, state.getPlayerRow());
        assertEquals(4, state.getPlayerCol());
    }

    // 5. setDirection(null) throws IllegalArgumentException.
    @Test
    void setDirectionNullThrows() {
        GameState state = new GameState(1, 1);
        assertThrows(IllegalArgumentException.class,
            () -> state.setDirection(null));
    }
}
