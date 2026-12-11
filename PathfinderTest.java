import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

/**
 * JUnit 5 tests for the {@link Pathfinder} class.
 *
 * <p>Each test uses one of the five maps from the specification. In every map
 * the {@code 'R'} marks the start cell the pathfinder leaves from and the
 * {@code 'P'} marks the target it must reach. The board is built directly from
 * these strings: {@link Board} clears the {@code 'P'} marker to ordinary floor
 * and records its location, while the {@code 'R'} character is not a wall, so
 * it stays as a walkable cell the search can begin on. The start coordinates
 * for the {@code 'R'} and target coordinates for the {@code 'P'} are located by
 * scanning the raw layout so the numbers stay tied to the drawn maps.
 *
 * <p>The neighbour exploration order is NORTH, EAST, SOUTH, WEST, which is what
 * resolves ties (see map 5).
 *
 * @author Arnav Prasad, lab sec 14
 * @version Dec 10, 2026
 */
public class PathfinderTest {

    // ---- The five spec maps -------------------------------------------------

    // Map 1: start and target share one open row.
    private static String[] map1() {
        return new String[] {
            "#####",
            "#P.R#",
            "#####"
        };
    }

    // Map 2: a wall sits between the two cells; the route must go around it.
    private static String[] map2() {
        return new String[] {
            "#####",
            "#P#R#",
            "#...#",
            "#####"
        };
    }

    // Map 3: the target's corridor is sealed off from the start's corridor.
    private static String[] map3() {
        return new String[] {
            "#####",
            "#P#R#",
            "#.#.#",
            "#####"
        };
    }

    // Map 4: the start sits on the same cell as the target (R == P position).
    private static String[] map4() {
        return new String[] {
            "####",
            "#P.#",
            "####"
        };
    }

    // Map 5: two equally short routes exist; the fixed order must pick NORTH.
    private static String[] map5() {
        return new String[] {
            "#######",
            "#P....#",
            "#.###.#",
            "#.###.#",
            "#.###.#",
            "#....R#",
            "#######"
        };
    }

    // ---- Helpers ------------------------------------------------------------

    // {row, col} of the first occurrence of ch in the layout, or {-1, -1}.
    private static int[] find(String[] layout, char ch) {
        for (int r = 0; r < layout.length; r++) {
            for (int c = 0; c < layout[r].length(); c++) {
                if (layout[r].charAt(c) == ch) {
                    return new int[] { r, c };
                }
            }
        }
        return new int[] { -1, -1 };
    }

    // ---- Tests --------------------------------------------------------------

    // 1. Start and target in the same open row: a straight horizontal route.
    @Test
    void sameOpenRowShortestPath() {
        String[] layout = map1();
        Board board = new Board(layout);
        int[] start = find(layout, 'R');
        int[] target = find(layout, 'P');

        GameState.Direction step = Pathfinder.nextStep(board,
            start[0], start[1], target[0], target[1]);
        assertEquals(GameState.Direction.WEST, step);

        List<GameState.Direction> path = Pathfinder.fullPath(board,
            start[0], start[1], target[0], target[1]);
        assertNotNull(path);
        assertEquals(2, path.size());
        assertEquals(List.of(GameState.Direction.WEST,
            GameState.Direction.WEST), path);
    }

    // 2. A wall blocks the direct line, so the path is routed around it.
    @Test
    void routesAroundWall() {
        String[] layout = map2();
        Board board = new Board(layout);
        int[] start = find(layout, 'R');
        int[] target = find(layout, 'P');

        GameState.Direction step = Pathfinder.nextStep(board,
            start[0], start[1], target[0], target[1]);
        assertEquals(GameState.Direction.SOUTH, step);

        List<GameState.Direction> path = Pathfinder.fullPath(board,
            start[0], start[1], target[0], target[1]);
        assertNotNull(path);
        assertEquals(4, path.size());
        assertEquals(List.of(GameState.Direction.SOUTH,
            GameState.Direction.WEST,
            GameState.Direction.WEST,
            GameState.Direction.NORTH), path);
    }

    // 3. The target is sealed off, so no path exists (both entry points null).
    @Test
    void returnsNullWhenNoPath() {
        String[] layout = map3();
        Board board = new Board(layout);
        int[] start = find(layout, 'R');
        int[] target = find(layout, 'P');

        assertNull(Pathfinder.nextStep(board,
            start[0], start[1], target[0], target[1]));
        assertNull(Pathfinder.fullPath(board,
            start[0], start[1], target[0], target[1]));
    }

    // 4. Start equals target: zero-length route, so nextStep is null but the
    //    full path is an empty (size 0) list, not null.
    @Test
    void startEqualsTargetReturnsEmptyPath() {
        String[] layout = map4();
        Board board = new Board(layout);
        int[] pos = find(layout, 'P'); // R shares the P cell here

        assertNull(Pathfinder.nextStep(board, pos[0], pos[1], pos[0], pos[1]));
        List<GameState.Direction> path = Pathfinder.fullPath(board,
            pos[0], pos[1], pos[0], pos[1]);
        assertNotNull(path);
        assertEquals(0, path.size());
    }

    // 5. Two equally short routes: the fixed NORTH-first order wins, so the
    //    first step is NORTH and the route runs up the right column.
    @Test
    void tiesFollowExplorationOrder() {
        String[] layout = map5();
        Board board = new Board(layout);
        int[] start = find(layout, 'R');
        int[] target = find(layout, 'P');

        GameState.Direction step = Pathfinder.nextStep(board,
            start[0], start[1], target[0], target[1]);
        assertEquals(GameState.Direction.NORTH, step);

        List<GameState.Direction> path = Pathfinder.fullPath(board,
            start[0], start[1], target[0], target[1]);
        assertNotNull(path);
        assertEquals(8, path.size());
        assertEquals(List.of(GameState.Direction.NORTH,
            GameState.Direction.NORTH,
            GameState.Direction.NORTH,
            GameState.Direction.NORTH,
            GameState.Direction.WEST,
            GameState.Direction.WEST,
            GameState.Direction.WEST,
            GameState.Direction.WEST), path);
    }
}
