import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

/**
 * Pathfinder class
 * Computes the shortest route across a {@link Board} from one cell to
 * another using a breadth-first search. Because the search expands
 * level-by-level, the first time the target cell is reached it is via a
 * shortest path; when several shortest paths exist, the one that is found
 * first depends only on the fixed order in which the neighbours of every
 * cell are explored, which here is NORTH, then EAST, then SOUTH, then WEST.
 *
 * <p>A cell may be walked through when {@link Board#isWall(int, int)}
 * reports it as not a wall. That rule deliberately lets a route pass over
 * the key ('K') and over the unlocked exit ('e') while forbidding walls
 * ('#') and the locked exit door ('E'). The enemies (wolves and robots) are
 * not stored in the board grid - their 'X'/'O'/'H' spawn markers are cleared
 * to ordinary floor during {@link Board} construction - so an enemy never
 * blocks a cell here either, matching the requirement that a path may go
 * through enemies.
 *
 * <p>This class exposes two entry points:
 * <ul>
 *   <li>{@link #nextStep(Board, int, int, int, int)} returns the single
 *       {@link GameState.Direction} the mover should take to begin the
 *       shortest route, or {@code null} when the start equals the target or
 *       when no route exists.</li>
 *   <li>{@link #fullPath(Board, int, int, int, int)} returns the entire
 *       ordered list of directions of that shortest route.</li>
 * </ul>
 *
 * <p>Like {@link GameState} and {@link Enemy}, this class has no dependency
 * on Swing; it operates purely on {@link Board} data so it can be unit
 * tested in isolation.
 *
 * @author Arnav Prasad, lab sec 14
 * @version Dec 10, 2026
 */
public class Pathfinder {

    // The four cardinal steps in the required exploration order:
    // NORTH, EAST, SOUTH, WEST. Each entry pairs a GameState.Direction with
    // its (rowDelta, colDelta). Keeping them in this array is what makes
    // ties resolve toward the first direction found in this order.
    private static final GameState.Direction[] ORDER = {
        GameState.Direction.NORTH,
        GameState.Direction.EAST,
        GameState.Direction.SOUTH,
        GameState.Direction.WEST
    };

    private static final int[] DR = { -1, 0, 1, 0 };
    private static final int[] DC = { 0, 1, 0, -1 };

    /*
     * Private constructor: every member is static, so there is no reason to
     * instantiate the class.
     */
    private Pathfinder() {
    }

    /**
     * Finds the first step of the shortest route from the start cell to the
     * target cell using breadth-first search.
     *
     * <p>Neighbours of each cell are explored in the order NORTH, EAST,
     * SOUTH, WEST, so among equally short paths the one discovered first is
     * returned. Walls ('#') and the locked exit door ('E') are impassable;
     * the key ('K'), the unlocked exit ('e'), empty floor (' '), pellets
     * ('.'), and enemy (wolf and robot) positions are all passable.
     *
     * @param board     the board to search
     * @param startRow  the row index of the starting cell
     * @param startCol  the column index of the starting cell
     * @param targetRow the row index of the target cell
     * @param targetCol the column index of the target cell
     * @return the {@link GameState.Direction} of the next step toward the
     *         target, or {@code null} when the start cell equals the target
     *         cell or when no valid path exists
     * @throws IllegalArgumentException if board is null
     */
    public static GameState.Direction nextStep(Board board, int startRow,
            int startCol, int targetRow, int targetCol) {
        List<GameState.Direction> path =
            fullPath(board, startRow, startCol, targetRow, targetCol);
        if (path == null || path.isEmpty()) {
            return null;
        }
        return path.get(0);
    }

    /**
     * Finds the complete shortest route from the start cell to the target
     * cell using breadth-first search, returning it as the ordered list of
     * directions to follow (the first entry is the move out of the start
     * cell).
     *
     * <p>The same passability rules and neighbour ordering described in
     * {@link #nextStep(Board, int, int, int, int)} apply. When the start cell
     * equals the target cell the route needs no moves, so an empty list is
     * returned. When the target is unreachable, {@code null} is returned.
     *
     * @param board     the board to search
     * @param startRow  the row index of the starting cell
     * @param startCol  the column index of the starting cell
     * @param targetRow the row index of the target cell
     * @param targetCol the column index of the target cell
     * @return the ordered list of directions forming the shortest path
     *         (empty when start equals target), or {@code null} when no
     *         valid path exists
     * @throws IllegalArgumentException if board is null
     */
    public static List<GameState.Direction> fullPath(Board board, int startRow,
            int startCol, int targetRow, int targetCol) {
        if (board == null) {
            throw new IllegalArgumentException("Board must not be null");
        }

        int rows = board.getRows();
        int cols = board.getColumns();

        // A start equal to the target is a valid, zero-length route: an
        // empty list (which nextStep maps back to null). This is checked
        // before any bounds test so (r,c)==(r,c) always agrees it is reached.
        if (startRow == targetRow && startCol == targetCol) {
            return new ArrayList<>();
        }

        // The start must sit on a real, walkable cell to leave from, and the
        // target must be a walkable cell to arrive on. Either failing those
        // bounds/wall checks means there is no valid path.
        if (!inBounds(rows, cols, startRow, startCol)
                || board.isWall(startRow, startCol)
                || !inBounds(rows, cols, targetRow, targetCol)
                || board.isWall(targetRow, targetCol)) {
            return null;
        }

        // parentDir[r][c] records the direction that was taken FROM the
        // parent cell to arrive at (r,c). Recording it lets us reconstruct
        // the route by walking back from the target to the start. A null
        // entry doubles as the "not yet visited" marker, so no separate
        // visited array is needed.
        GameState.Direction[][] parentDir =
            new GameState.Direction[rows][cols];
        // The cell (r,c) was reached from (srcR[r][c], srcC[r][c]).
        int[][] srcR = new int[rows][cols];
        int[][] srcC = new int[rows][cols];

        Queue<int[]> frontier = new ArrayDeque<>();
        // Mark the start as visited with a sentinel (NONE) so it is never
        // re-enqueued, then begin the search there.
        parentDir[startRow][startCol] = GameState.Direction.NONE;
        frontier.add(new int[] { startRow, startCol });

        boolean found = false;
        while (!frontier.isEmpty()) {
            int[] cur = frontier.poll();
            int r = cur[0];
            int c = cur[1];

            if (r == targetRow && c == targetCol) {
                found = true;
                break;
            }

            // Explore NORTH, EAST, SOUTH, WEST in order; the first one of
            // these that reaches the target wins any tie with a longer or
            // later-discovered equally short path because BFS visits cells
            // in queue order.
            for (int i = 0; i < ORDER.length; i++) {
                int nr = r + DR[i];
                int nc = c + DC[i];
                if (!inBounds(rows, cols, nr, nc)) {
                    continue;
                }
                if (parentDir[nr][nc] != null) {
                    continue; // already reached by an equal-or-shorter route
                }
                if (board.isWall(nr, nc)) {
                    continue; // walls and locked doors are impassable
                }
                parentDir[nr][nc] = ORDER[i];
                srcR[nr][nc] = r;
                srcC[nr][nc] = c;
                frontier.add(new int[] { nr, nc });
            }
        }

        if (!found) {
            return null;
        }

        // Reconstruct the path from the target back to the start by following
        // the recorded source cells, collecting the direction taken on each
        // hop, then reversing so the list runs start -> target.
        List<GameState.Direction> path = new ArrayList<>();
        int r = targetRow;
        int c = targetCol;
        while (!(r == startRow && c == startCol)) {
            path.add(parentDir[r][c]);
            int prevR = srcR[r][c];
            int prevC = srcC[r][c];
            r = prevR;
            c = prevC;
        }
        java.util.Collections.reverse(path);
        return path;
    }

    /*
     * Reports whether (row, col) lies inside the rows-by-cols grid.
     */
    private static boolean inBounds(int rows, int cols, int row, int col) {
        return row >= 0 && row < rows && col >= 0 && col < cols;
    }
}
