import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

/**
 * JUnit 5 tests for the robot ('H') enemy behavior in {@link GameState}.
 *
 * <p>Each test constructs a Board from a small map, creates a GameState with
 * the player's direction set to {@link GameState.Direction#NONE} (so only the
 * robot moves), and calls {@link GameState#move(Board)} the specified number
 * of ticks. The robot's movement is verified through the positions reported
 * by {@link GameState#getEnemies()}.
 *
 * @author Arnav Prasad, lab sec 14
 * @version Dec 10, 2026
 */
public class RobotTest {

    // ---- Helpers ------------------------------------------------------------

    private static Enemy firstRobot(GameState state) {
        List<Enemy> enemies = state.getEnemies();
        assertFalse(enemies.isEmpty(), "Expected at least one enemy");
        return enemies.get(0);
    }

    // ---- Tests --------------------------------------------------------------

    // 1. H is loaded as a robot: the marker is cleared from the grid and
    //    reported in getEnemyPositions() with type 'H'.
    @Test
    void robotLoadedFromBoard() {
        String[] map = {
            "#####",
            "#P..#",
            "#...#",
            "#..H#",
            "#####"
        };
        Board board = new Board(map);

        // The 'H' marker is cleared to ordinary floor.
        assertEquals('.', board.getCell(3, 3));

        // Exactly one enemy spawn is recorded at (3,3) with type 'H'.
        List<int[]> positions = board.getEnemyPositions();
        assertEquals(1, positions.size());
        int[] entry = positions.get(0);
        assertEquals(3, entry[0]);
        assertEquals(3, entry[1]);
        assertEquals('H', (char) entry[2]);
    }

    // 2. Robot moves only every 2nd tick.
    @Test
    void robotMovesEverySecondTick() {
        String[] map = {
            "#######",
            "#P...H#",
            "#.....#",
            "#.....#",
            "#######"
        };
        Board board = new Board(map);
        GameState state = new GameState(1, 1);
        // Direction stays NONE so the player does not move.

        // Tick 1: robotTick is false (counter 1 % 2 != 0), robot stays at (1,5).
        state.move(board);
        Enemy robot = firstRobot(state);
        assertEquals(1, robot.getRow());
        assertEquals(5, robot.getCol());

        // Tick 2: robotTick is true (counter 2 % 2 == 0), robot steps west to (1,4).
        state.move(board);
        assertEquals(1, robot.getRow());
        assertEquals(4, robot.getCol());

        // Tick 3: robotTick is false (counter 3 % 2 != 0), robot stays at (1,4).
        state.move(board);
        assertEquals(1, robot.getRow());
        assertEquals(4, robot.getCol());

        // Tick 4: robotTick is true (counter 4 % 2 == 0), robot steps west to (1,3).
        state.move(board);
        assertEquals(1, robot.getRow());
        assertEquals(3, robot.getCol());
    }

    // 3. Robot routes around a wall along the BFS shortest path.
    @Test
    void robotRoutesAroundWall() {
        String[] map = {
            "######",
            "#P.#H#",
            "#....#",
            "#....#",
            "######"
        };
        Board board = new Board(map);
        GameState state = new GameState(1, 1);

        // Tick 1: robot does not move (odd tick).
        state.move(board);
        Enemy robot = firstRobot(state);
        assertEquals(1, robot.getRow());
        assertEquals(4, robot.getCol());

        // Tick 2: robot moves. North, east, and west are walls, so the BFS
        // first step is SOUTH to (2,4) to go around the wall at (1,3).
        state.move(board);
        assertEquals(2, robot.getRow());
        assertEquals(4, robot.getCol());
    }

    // 4. Catching the player costs a life and resets positions.
    @Test
    void robotCatchResetsPositions() {
        String[] map = {
            "#####",
            "#PH.#",
            "#...#",
            "#...#",
            "#####"
        };
        Board board = new Board(map);
        GameState state = new GameState(1, 1);

        // Tick 1: robot stays at (1,2) (odd tick).
        state.move(board);

        // Tick 2: robot moves west to (1,1), colliding with the player.
        state.move(board);

        assertEquals(2, state.getLives());
        assertEquals(1, state.getPlayerRow());
        assertEquals(1, state.getPlayerCol());

        // Robot is reset to its spawn position (1,2).
        Enemy robot = firstRobot(state);
        assertEquals(1, robot.getRow());
        assertEquals(2, robot.getCol());
    }

    // 5. Robot stays put when the player is unreachable.
    @Test
    void robotStaysWhenUnreachable() {
        String[] map = {
            "######",
            "#P#H.#",
            "#.#..#",
            "#.#..#",
            "######"
        };
        Board board = new Board(map);
        GameState state = new GameState(1, 1);

        // After several ticks, the wall in column 2 seals the robot off.
        // The robot can never reach the player, so it stays at (1,3) and
        // no lives are lost.
        for (int i = 0; i < 10; i++) {
            state.move(board);
        }

        Enemy robot = firstRobot(state);
        assertEquals(1, robot.getRow());
        assertEquals(3, robot.getCol());
        assertEquals(3, state.getLives());
    }
}
