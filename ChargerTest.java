import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

/**
 * JUnit 5 tests for the charger ('C'/'D') enemy behavior spanning
 * {@link Board}, {@link Enemy}, and {@link GameState}.
 *
 * <p>Each test constructs a Board from a small map, creates a GameState with
 * the player at the map's 'P' marker, and drives the game one tick at a time
 * with {@link GameState#move(Board)}. A charger ignores the patroller
 * interval and the robot cadence: every tick it takes up to two single-cell
 * steps via {@link Enemy#stepCharger(Board, int, int)}, with a collision
 * check after each step, and it only leaves its spawn when the player lies
 * on its swept axis, in the direction it faces, with no wall in between.
 *
 * @author Arnav Prasad, lab sec 14
 * @version Dec 12, 2026
 */
public class ChargerTest {

    // ---- Helpers ------------------------------------------------------------

    // Returns the charger at the given index of the (lazily built) enemy list.
    private static Enemy charger(GameState state, int index) {
        List<Enemy> enemies = state.getEnemies();
        assertTrue(index < enemies.size(),
            "Expected at least " + (index + 1) + " enemy/enemies");
        return enemies.get(index);
    }

    // ---- Tests --------------------------------------------------------------

    // 1. The Charger stays in place when the player is not in line of sight.
    //    The 'C' sits at (1,1) watching its row, but the player is on row 3,
    //    so the charger never spots them: it only sweeps its 20-tick turn
    //    timer and must not leave its spawn.
    @Test
    void chargerStaysPutWhenPlayerNotInLineOfSight() {
        String[] map = {
            "######",
            "#C...#",
            "#....#",
            "#...P#",
            "######"
        };
        Board board = new Board(map);
        GameState state = new GameState(3, 4);
        // Direction stays NONE so the player does not move.

        // 25 ticks: longer than CHARGER_TURN_TICKS, so the charger sweeps both
        // EAST and WEST, yet the player never shares its row.
        for (int i = 0; i < 25; i++) {
            state.move(board);
        }

        Enemy charger = charger(state, 0);
        assertEquals(1, charger.getRow(), "charger must stay on its spawn row");
        assertEquals(1, charger.getCol(), "charger must stay on its spawn col");
        assertFalse(charger.isCharging(), "charger must still be idle at spawn");
        assertEquals(3, state.getLives(), "no collision should have happened");
    }

    // 2. Walls block the charger's line of sight. The horizontal 'C' at (1,1)
    //    faces the player at (1,4) along row 1, but the wall at (1,3) breaks
    //    the sight line; the vertical 'D' at (4,4) shares the player's
    //    column, but the wall at (2,4) blocks it from above. Neither charger
    //    ever sees the player, in either sweep direction.
    @Test
    void wallsBlockChargerLineOfSight() {
        String[] map = {
            "######",
            "#C.#P#",
            "#..###",
            "#....#",
            "#...D#",
            "######"
        };
        Board board = new Board(map);
        GameState state = new GameState(1, 4);
        // Direction stays NONE so the player does not move.

        // 25 ticks: past a full turn cycle for both chargers, so each sweeps
        // both ways along its axis with a wall permanently in the way.
        for (int i = 0; i < 25; i++) {
            state.move(board);
        }

        List<Enemy> enemies = state.getEnemies();
        assertEquals(2, enemies.size(), "board should spawn 'C' and 'D'");
        Enemy horizontal = enemies.get(0); // 'C' scanned first (row-major)
        Enemy vertical = enemies.get(1);   // 'D'

        assertEquals(1, horizontal.getRow());
        assertEquals(1, horizontal.getCol(),
            "horizontal charger must not charge through the wall at (1,3)");
        assertFalse(horizontal.isCharging());

        assertEquals(4, vertical.getRow());
        assertEquals(4, vertical.getCol(),
            "vertical charger must not charge through the wall at (2,4)");
        assertFalse(vertical.isCharging());

        assertEquals(3, state.getLives(), "no collision should have happened");
    }

    // 3. Charger chases the player when in line of sight. The 'C' at (1,1)
    //    faces EAST directly down row 1 at the player at (1,4). It moves two
    //    cells per tick, so one tick brings it to (1,3); a second tick steps
    //    it onto the player, costing a life and resetting everyone.
    @Test
    void chargerChasesAndCatchesPlayerInLineOfSight() {
        String[] map = {
            "#######",
            "#C..P.#",
            "#.....#",
            "#.....#",
            "#######"
        };
        Board board = new Board(map);
        GameState state = new GameState(1, 4);
        // Direction stays NONE so only the charger moves.

        // Tick 1: the charger spots the player and closes the three-cell gap
        // by two steps, landing on (1,3) without touching the player yet.
        state.move(board);
        Enemy charger = charger(state, 0);
        assertEquals(1, charger.getRow());
        assertEquals(3, charger.getCol(),
            "charger should have advanced two cells to (1,3)");
        assertTrue(charger.isCharging(), "charger should be in its charge cycle");
        assertEquals(3, state.getLives(), "the player has not been caught yet");

        // Tick 2: the charger's first step lands on (1,4), the player's cell:
        // a collision. Lives drop 3 -> 2, the player returns to its start,
        // and the charger respawns at (1,1) looking EAST again.
        state.move(board);
        assertEquals(2, state.getLives(), "catch should cost exactly one life");
        assertEquals(1, state.getPlayerRow(), "player must return to its start");
        assertEquals(4, state.getPlayerCol());
        assertEquals(1, charger.getRow(), "charger must return to its spawn");
        assertEquals(1, charger.getCol());
        assertEquals(GameState.Direction.EAST, charger.getFacing(),
            "a respawned horizontal charger looks EAST");
        assertFalse(charger.isCharging(), "charger must be idle after respawn");
    }

    // 4. Charger returns to its spawn after losing sight. The 'C' charges to
    //    (1,3) (tick 1). Stepping SOUTH takes the player off the charger's
    //    row, breaking line of sight, so the charger turns around and walks
    //    back to (1,1), settling idle once it reaches the spawn cell.
    @Test
    void chargerReturnsToSpawnAfterLosingSight() {
        String[] map = {
            "#######",
            "#C..P.#",
            "#.....#",
            "#.....#",
            "#######"
        };
        Board board = new Board(map);
        GameState state = new GameState(1, 4);

        // Tick 1: in line of sight, so the charger charges to (1,3).
        state.move(board);
        Enemy charger = charger(state, 0);
        assertEquals(1, charger.getRow());
        assertEquals(3, charger.getCol());
        assertTrue(charger.isCharging());

        // Tick 2: the player steps SOUTH to (2,4), leaving the charger's row.
        // The charger loses sight, reverses, and begins walking back west.
        state.setDirection(GameState.Direction.SOUTH);
        state.move(board);
        assertEquals(2, state.getPlayerRow());
        assertEquals(4, state.getPlayerCol());
        assertEquals(1, charger.getRow());
        assertEquals(2, charger.getCol());

        state.setDirection(GameState.Direction.NONE);

        // Two more ticks keep the player off the charger's row, so the
        // charger completes its return trip and settles back to idle on its
        // spawn cell without ever touching the player.
        state.move(board);
        state.move(board);

        assertEquals(1, charger.getRow(), "charger should be back at its spawn");
        assertEquals(1, charger.getCol());
        assertFalse(charger.isCharging(),
            "charger must leave its movement cycle at the spawn");
        assertFalse(charger.isReturning());
        assertEquals(3, state.getLives(),
            "returning home must not cost the player any lives");
        
        assertEquals(GameState.Direction.EAST, charger.getFacing(),
            "after returning, the sweep resumes along the same axis");
    }
}
