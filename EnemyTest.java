import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

/**
 * JUnit 5 tests for the enemy / collision behavior spanning {@link Board},
 * {@link Enemy}, and {@link GameState}.
 *
 * The four maps required by the specification are reproduced verbatim below:
 *
 *   map 1 (features 1, 2, 5, 7):   map 2 (feature 4):
 *     ######                         ###E##
 *     #P..X#                         #P...#
 *     ######                         ###O##
 *                                    ######
 *
 *   map 3 (feature 3):             map 4 (feature 6):
 *     ###                            ####
 *     #P#                            #PX#
 *     #.#                            ####
 *     #.#
 *     #O#
 *     ###
 *
 * @author Arnav Prasad, lab sec 14
 * @version Dec 7, 2026
 */
public class EnemyTest {

    // ---- The four spec maps ------------------------------------------------

    private static String[] map1() {
        return new String[] {
            "######",
            "#P..X#",
            "######"
        };
    }

    private static String[] map2() {
        return new String[] {
            "###E##",
            "#P...#",
            "###O##",
            "######"
        };
    }

    private static String[] map3() {
        return new String[] {
            "###",
            "#P#",
            "#.#",
            "#.#",
            "#O#",
            "###"
        };
    }

    private static String[] map4() {
        return new String[] {
            "####",
            "#PX#",
            "####"
        };
    }

    // Scans the entire grid to confirm a character never appears in it.
    private static boolean gridContains(Board b, char ch) {
        for (int r = 0; r < b.getRows(); r++) {
            for (int c = 0; c < b.getColumns(); c++) {
                if (b.getCell(r, c) == ch) {
                    return true;
                }
            }
        }
        return false;
    }

    // ---- Feature 1: 'X' and 'O' are replaced with '.'; start positions are
    //      reported by the board ---------------------------------------------

    @Test
    void markersReplacedAndStartPositionsReported() {
        // Horizontal 'X' in map 1.
        Board b1 = new Board(map1());
        List<int[]> spawns1 = b1.getEnemyPositions();
        assertEquals(1, spawns1.size(), "map 1 should report exactly one enemy");
        int[] x = spawns1.get(0);
        assertArrayEquals(new int[] {1, 4, 'X'}, x,
            "X spawn descriptor should be {row=1, col=4, 'X'}");
        assertEquals('.', b1.getCell(1, 4),
            "X marker must be replaced by floor '.'");
        assertFalse(gridContains(b1, 'X'), "no stale 'X' may remain in the grid");

        // Vertical 'O' in map 3 (map 1 has no 'O').
        Board b3 = new Board(map3());
        List<int[]> spawns3 = b3.getEnemyPositions();
        assertEquals(1, spawns3.size(), "map 3 should report exactly one enemy");
        int[] o = spawns3.get(0);
        assertArrayEquals(new int[] {4, 1, 'O'}, o,
            "O spawn descriptor should be {row=4, col=1, 'O'}");
        assertEquals('.', b3.getCell(4, 1),
            "O marker must be replaced by floor '.'");
        assertFalse(gridContains(b3, 'O'), "no stale 'O' may remain in the grid");
    }

    // ---- Feature 2: 'X' moves along its row and turns at a wall ------------

    @Test
    void horizontalPatrollerMovesAlongRowAndTurnsAtWall() {
        Board b1 = new Board(map1());
        Enemy e = new Enemy(1, 4, Enemy.HORIZONTAL); // just left of the east wall

        // Step 1: next cell (1,5) is a wall, so it turns and moves west to (1,3).
        e.move(b1);
        assertEquals(1, e.getRow(), "X must stay on its row");
        assertEquals(3, e.getCol(), "X should reverse away from the east wall");

        // Continue west toward the player's column.
        e.move(b1);
        assertEquals(2, e.getCol());
        e.move(b1);
        assertEquals(1, e.getCol());

        // Next cell (1,0) is a wall, so it turns again and moves back east.
        e.move(b1);
        assertEquals(1, e.getRow(), "X must always remain on row 1");
        assertEquals(2, e.getCol(), "X should reverse away from the west wall");
    }

    // ---- Feature 3: 'O' moves along its column and turns around at a wall --

    @Test
    void verticalPatrollerMovesAlongColumnAndTurnsAtWall() {
        Board b3 = new Board(map3());
        Enemy e = new Enemy(4, 1, Enemy.VERTICAL); // just above the south wall

        // Step 1: next cell (5,1) is a wall, so it turns and moves north.
        e.move(b3);
        assertEquals(1, e.getCol(), "O must stay on its column");
        assertEquals(3, e.getRow(), "O should reverse away from the south wall");

        // Continue north up the column.
        e.move(b3);
        assertEquals(2, e.getRow());
        e.move(b3);
        assertEquals(1, e.getRow());

        // Next cell (0,1) is a wall, so it turns around and heads south again.
        e.move(b3);
        assertEquals(1, e.getCol(), "O must always remain on column 1");
        assertEquals(2, e.getRow(), "O should reverse away from the north wall");
    }

    // ---- Feature 4: a patroller turns around at 'E' ------------------------

    @Test
    void patrollerTurnsAroundAtLockedExitDoor() {
        Board b2 = new Board(map2());
        // 'E' sits at (0,3); the board treats it as a wall.
        assertTrue(b2.isWall(0, 3), "locked exit 'E' must count as a wall");

        Enemy e = new Enemy(2, 1 + 2, Enemy.VERTICAL); // O at (2,3)
        // Step 1: (3,3) is a wall -> reverse north to (1,3).
        e.move(b2);
        assertEquals(1, e.getRow());
        assertEquals(3, e.getCol());

        // Step 2: (0,3) is the 'E' door -> the patroller turns around instead
        // of entering it, returning south to (2,3).
        e.move(b2);
        assertNotEquals(0, e.getRow(), "patroller must not step onto the 'E' door");
        assertEquals(2, e.getRow(), "patroller should turn around at 'E'");
        assertEquals(3, e.getCol(), "vertical patroller stays on its column");
    }

    // ---- Feature 5: collision -> lives 3->2, player and enemies return to
    //      their respective start positions -----------------------------------

    @Test
    void collisionCostsALifeAndResetsPositions() {
        Board b1 = new Board(map1());
        GameState gs = new GameState(1, 1);

        // Move the player one step east to (1,2). The X enemy advances from
        // (1,4) to (1,3). No collision yet.
        gs.setDirection(GameState.Direction.EAST);
        gs.move(b1);
        // Player stepped (1,1) -> (1,2); enemy advanced (1,4) -> (1,3). No hit.
        assertEquals(1, gs.getPlayerRow());
        assertEquals(2, gs.getPlayerCol(), "player reached the middle cell");
        assertEquals(3, gs.getLives(), "no collision should have happened yet");

        // Now stop; the X enemy moves west onto (1,2) -> collision.
        gs.setDirection(GameState.Direction.NONE);
        gs.move(b1);

        assertEquals(2, gs.getLives(), "one collision should drop lives 3 -> 2");
        assertFalse(gs.isGameOver(), "still has lives left");

        // Player returns to its start position.
        assertEquals(1, gs.getPlayerRow(), "player must return to start row");
        assertEquals(1, gs.getPlayerCol(), "player must return to start col");

        // Enemies return to their respective start positions.
        List<Enemy> enemies = gs.getEnemies();
        assertEquals(1, enemies.size());
        Enemy e = enemies.get(0);
        assertEquals(e.getStartRow(), e.getRow(),
            "enemy must return to its start row");
        assertEquals(e.getStartCol(), e.getCol(),
            "enemy must return to its start col");
    }

    // ---- Feature 6: a one-tick swap counts as a collision ------------------

    @Test
    void swappingCellsInOneTickCountsAsCollision() {
        Board b4 = new Board(map4());
        GameState gs = new GameState(1, 1);
        gs.setDirection(GameState.Direction.EAST); // player (1,1) -> (1,2)

        // Player ends on (1,2); enemy X ends on (1,1): they swapped, never
        // shared a cell at the same instant, but this is still a collision.
        gs.move(b4);

        assertEquals(2, gs.getLives(),
            "a one-tick swap must count as a collision");
        assertEquals(1, gs.getPlayerRow(), "player reset to start row after swap");
        assertEquals(1, gs.getPlayerCol(), "player reset to start col after swap");
    }

    // ---- Feature 7: game over after three collisions (0 lives) -------------

    @Test
    void gameOverAfterThreeCollisions() {
        Board b1 = new Board(map1());
        GameState gs = new GameState(1, 1);
        gs.setDirection(GameState.Direction.NONE); // stay at start; the enemy patrols into it

        int guard = 0;
        while (gs.getLives() > 0 && guard < 12) {
            // Loop runs ticks until three collisions occur
            for (int i = 0; i < 10 && gs.getLives() > 0; i++) {
                int before = gs.getLives();
                gs.move(b1);
                if (gs.getLives() < before) {
                    break; // one collision resolved this round
                }
            }
            guard++;
        }

        assertEquals(0, gs.getLives(), "three collisions should leave 0 lives");
        assertTrue(gs.isGameOver(), "game-over flag must be set at 0 lives");
        assertEquals(1, gs.getPlayerRow());
        assertEquals(1, gs.getPlayerCol());
    }

    // Prevent same cell passes through enemies
    @Test
    void sameCell() {
        String[] map = {
            "######",
            "#PX..#",
            "######"
        };
        Board bd = new Board(map);
        GameState gs = new GameState(1, 1);
        assertEquals(3, gs.getLives());
        gs.loadNextLevel(bd, 1);
        gs.setDirection((GameState.Direction.EAST));
        gs.move(bd);
        assertEquals(2, gs.getLives());
        assertEquals(1, gs.getPlayerCol());
        assertEquals(1, gs.getPlayerRow());
    }
}
