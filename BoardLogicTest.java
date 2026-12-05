import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * JUnit 5 tests for the new Board/GameState logic: setCell, pellet scoring,
 * re-walking cleared cells, locked/unlocked exit doors, key collection, and
 * level completion.
 */
public class BoardLogicTest {

    // 1. setCell() changes a pellet to empty, a locked door to unlocked,
    //    and a key to empty.
    @Test
    void setCellChangesCellContents() {
        String[] map = {
            "#####",
            "#P.E#",
            "#.#.#",
            "#.K.#",
            "#####"
        };
        Board board = new Board(map);

        // '.' -> ' '
        board.setCell(1, 2, ' ');
        assertEquals(' ', board.getCell(1, 2),
            "setCell should turn a pellet into empty space");

        // 'E' -> 'e'
        board.setCell(1, 3, 'e');
        assertEquals('e', board.getCell(1, 3),
            "setCell should turn a locked door into an unlocked door");

        // 'K' -> ' '
        board.setCell(3, 2, ' ');
        assertEquals(' ', board.getCell(3, 2),
            "setCell should turn a key into empty space");
    }

    // 2. Standing on a pellet cell increments the score by 10 and clears it.
    @Test
    void pelletAddsTenAndClears() {
        String[] map = {
            "#####",
            "#P..#",
            "#####"
        };
        Board board = new Board(map);
        GameState state = new GameState(1, 1);

        state.setDirection(GameState.Direction.EAST); // onto pellet (1,2)
        assertTrue(state.move(board));
        assertEquals(10, state.getScore(), "Pellet should add 10 points");
        assertEquals(' ', board.getCell(1, 2), "Pellet cell should be cleared");
    }

    // 3. Walking back over an already-cleared cell does not add points.
    @Test
    void walkingBackOverClearedCellAddsNoPoints() {
        String[] map = {
            "######",
            "#P..E#",
            "######"
        };
        Board board = new Board(map);
        GameState state = new GameState(1, 1);

        // East onto the pellet at (1,2): +10 -> 10, cell cleared.
        state.setDirection(GameState.Direction.EAST);
        assertTrue(state.move(board));
        assertEquals(10, state.getScore());

        // East onto the pellet at (1,3): +10 -> 20, cell cleared.
        state.setDirection(GameState.Direction.EAST);
        assertTrue(state.move(board));
        assertEquals(20, state.getScore());

        // West back onto the cleared (1,2): score must stay 20.
        state.setDirection(GameState.Direction.WEST);
        assertTrue(state.move(board));
        assertEquals(20, state.getScore(),
            "Walking back over a cleared cell must not add points");
    }

    // 4. A locked door 'E' blocks movement; an unlocked door 'e' does not.
    @Test
    void lockedDoorBlocksUnlockedDoorDoesNot() {
        String[] map = {
            "####",
            "#PE#",
            "####"
        };
        Board board = new Board(map);
        GameState state = new GameState(1, 1);

        // 'E' at (1,2) is a wall and blocks the move.
        assertTrue(board.isWall(1, 2), "'E' should be treated as a wall");
        state.setDirection(GameState.Direction.EAST);
        assertFalse(state.move(board), "Cannot move into a locked door");
        assertEquals(1, state.getPlayerCol(), "Position must not change");

        // Convert to 'e': no longer a wall, movement allowed.
        board.setCell(1, 2, 'e');
        assertFalse(board.isWall(1, 2), "'e' should not be a wall");
        state.setDirection(GameState.Direction.EAST);
        assertTrue(state.move(board), "Can move into an unlocked door");
        assertEquals(2, state.getPlayerCol());
    }

    // 5. Picking up the key sets hasKey, clears the cell, and unlocks 'E' -> 'e'.
    @Test
    void keyPickupSetsFlagClearsCellAndUnlocksDoor() {
        String[] map = {
            "######",
            "#PK.E#",
            "######"
        };
        Board board = new Board(map);
        GameState state = new GameState(1, 1);

        assertFalse(state.hasKey(), "Key should start uncollected");

        state.setDirection(GameState.Direction.EAST); // onto key (1,2)
        assertTrue(state.move(board));

        assertTrue(state.hasKey(), "hasKey must become true after pickup");
        assertEquals(' ', board.getCell(1, 2), "Key cell should be cleared");
        assertEquals('e', board.getCell(1, 4),
            "Picking up the key should convert 'E' to 'e'");
    }

    // 6. Stepping onto the unlocked exit door 'e' completes the level.
    @Test
    void steppingOnUnlockedDoorCompletesLevel() {
        Board board = new Board(new String[] {
            "#####",
            "#P e#",
            "#####"
        });
        GameState state = new GameState(1, 1);

        // 'e' is at (1,3); walk east over the cleared start and the space.
        state.setDirection(GameState.Direction.EAST);
        assertTrue(state.move(board)); // onto (1,2)
        assertFalse(state.isLevelComplete());

        state.setDirection(GameState.Direction.EAST);
        assertTrue(state.move(board)); // onto 'e' at (1,3)
        assertEquals(3, state.getPlayerCol());
        assertTrue(state.isLevelComplete(),
            "Standing on the unlocked door completes the level");
    }
}
