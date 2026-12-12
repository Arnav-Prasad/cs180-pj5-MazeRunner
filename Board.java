import java.util.ArrayList;
import java.util.List;

/**
 * Represents the game board as a grid of characters.
 * Each cell can be a wall (#), pellet (.), player (P), empty space ( ),
 * locked exit door (E), unlocked exit door (e), key (K), a horizontal
 * patroller (X), or a vertical patroller (O).
 * Invalid indices (negative or out of bounds) are treated as walls.
 *
 * The locked exit door "E" acts as a wall until it is unlocked, at which
 * point it becomes the walkable "e". The "K" and "E" cells are optional:
 * a level may be authored without a key or a door.
 *
 * The enemy markers "X" (horizontal patroller), "O" (vertical patroller),
 * "H" (robot chaser), "C" (horizontal charger), and "D" (vertical charger)
 * are not real tiles: like the player "P" they are spawn markers. During
 * construction every "X"/"O"/"H"/"C"/"D" is recorded (so {@link GameState}
 * can build {@link Enemy} objects from the reported positions) and then
 * replaced with ordinary empty floor, exactly as "P" is cleared from the grid.
 *
 * The constructor validates the grid: all rows must be the same length,
 * and exactly one 'P' must be present. The 'P' is replaced with '.' so
 * that drawing code never sees a stale player character.
 */
public class Board {

    private final char[][] grid;
    private final int playerRow;
    private final int playerCol;

    // Enemy spawn positions recorded during construction. Each entry is an
    // int[3] of the form {row, col, typeChar} where typeChar is 'X', 'O', 'H',
    // 'C', or 'D'.
    private final List<int[]> enemyPositions;

    /**
     * Creates a Board from an array of Strings, where each String represents a row.
     * Validates that all rows have equal length and that exactly one 'P' exists.
     *
     * @param grid the rows of the board
     * @throws IllegalArgumentException if grid is null/empty or rows are uneven
     * @throws IllegalStateException    if there is not exactly one 'P' in the grid
     */
    public Board(String[] grid) {
        this.enemyPositions = new ArrayList<>();
        if (grid == null || grid.length == 0) {
            throw new IllegalArgumentException("Grid must not be null or empty");
        }

        int cols = grid[0].length();
        for (int r = 0; r < grid.length; r++) {
            if (grid[r] == null) {
                throw new IllegalArgumentException("Row " + r + " is null");
            }
            if (grid[r].length() != cols) {
                throw new IllegalArgumentException(
                    "Uneven rows: row 0 has length " + cols
                    + " but row " + r + " has length " + grid[r].length());
            }
        }

        // Find the player and validate there is exactly one 'P'
        int foundRow = -1;
        int foundCol = -1;
        int playerCount = 0;
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[r].length(); c++) {
                if (grid[r].charAt(c) == 'P') {
                    playerCount++;
                    if (playerCount > 1) {
                        throw new IllegalStateException(
                            "Multiple players found in grid");
                    }
                    foundRow = r;
                    foundCol = c;
                }
            }
        }
        if (playerCount == 0) {
            throw new IllegalStateException(
                "No player 'P' found in grid");
        }

        // Record every enemy marker ('X'/'O' patrollers, the 'H' robot, and the
        // 'C'/'D' chargers) and later clear it. The cleaned grid below turns
        // each marker into ordinary floor, so drawing code never sees a stale
        // enemy character.
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[r].length(); c++) {
                char ch = grid[r].charAt(c);
                if (ch == 'X' || ch == 'O' || ch == 'H'
                    || ch == 'C' || ch == 'D') {
                    enemyPositions.add(new int[]{r, c, ch});
                }
            }
        }

        // Copy into a mutable char[][] and replace 'P' with '.' so the grid
        // is clean after construction. 'X', 'O', 'H', 'C', and 'D' enemy
        // markers are likewise replaced with ordinary floor so drawing code
        // never sees them.
        char[][] cleaned = new char[grid.length][];
        for (int r = 0; r < grid.length; r++) {
            cleaned[r] = grid[r].toCharArray();
        }
        cleaned[foundRow][foundCol] = '.';
        for (int[] e : enemyPositions) {
            cleaned[e[0]][e[1]] = '.';
        }

        this.grid = cleaned;
        this.playerRow = foundRow;
        this.playerCol = foundCol;
    }

    /**
     * Returns the number of rows in the board.
     *
     * @return the row count
     */
    public int getRows() {
        return grid.length;
    }

    /**
     * Returns the number of columns in the board.
     * All rows are guaranteed to have equal length by the constructor.
     *
     * @return the column count
     */
    public int getColumns() {
        return grid[0].length;
    }

    /**
     * Returns the character at the given (row, col) position.
     * If the position is invalid (out of bounds), returns '#' (wall).
     *
     * @param row the row index
     * @param col the column index
     * @return the character at that cell, or '#' if invalid
     */
    public char getCell(int row, int col) {
        if (row < 0 || row >= grid.length) {
            return '#';
        }
        if (col < 0 || col >= grid[row].length) {
            return '#';
        }
        return grid[row][col];
    }

    /**
     * Changes the contents of the cell at (row, col) to the given value.
     * For example, this can turn a pellet into empty space ('.' to ' ').
     *
     * @param row   the row index
     * @param col   the column index
     * @param value the new character to store in the cell
     * @throws IllegalArgumentException if (row, col) is out of bounds
     */
    public void setCell(int row, int col, char value) {
        if (row < 0 || row >= grid.length
            || col < 0 || col >= grid[row].length) {
            throw new IllegalArgumentException(
                "Cell (" + row + ", " + col + ") is out of bounds");
        }
        grid[row][col] = value;
    }

    /**
     * Checks whether the cell at (row, col) is a wall.
     * Invalid positions and the locked exit door 'E' are treated as walls;
     * the unlocked exit door 'e' is walkable.
     *
     * @param row the row index
     * @param col the column index
     * @return true if the cell is a wall, a locked door, or the position is invalid
     */
    public boolean isWall(int row, int col) {
        char cell = getCell(row, col);
        return cell == '#' || cell == 'E';
    }

    /**
     * Unlocks the exit door by converting the locked door cell 'E' into the
     * walkable unlocked door cell 'e'. If the board has no locked door, this
     * method does nothing.
     */
    public void unlockExit() {
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[r].length; c++) {
                if (grid[r][c] == 'E') {
                    grid[r][c] = 'e';
                    return;
                }
            }
        }
    }

    /**
     * Returns the current location of the exit door, whether it is locked ('E')
     * or unlocked ('e').
     *
     * @return an int array {row, col} for the exit door, or null if there is none
     */
    public int[] getExitDoorLocation() {
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[r].length; c++) {
                if (grid[r][c] == 'E' || grid[r][c] == 'e') {
                    return new int[]{r, c};
                }
            }
        }
        return null;
    }

    /**
     * Returns the current location of the key ('K') on the board.
     *
     * @return an int array {row, col} for the key, or null if there is none
     */
    public int[] getKeyLocation() {
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[r].length; c++) {
                if (grid[r][c] == 'K') {
                    return new int[]{r, c};
                }
            }
        }
        return null;
    }

    /**
     * Returns the initial position of the player.
     * The position is captured during construction; the 'P' is removed from the grid.
     *
     * @return an int array {row, col} where the player started
     */
    public int[] getPlayerStart() {
        return new int[]{playerRow, playerCol};
    }

    /**
     * Reports the spawn positions and types of every enemy that was authored
     * in the level. Each entry is an {@code int[3]} of the form
     * {@code {row, col, typeChar}}, where {@code typeChar} is the character
     * code for 'X' (horizontal patroller), 'O' (vertical patroller), 'H'
     * (robot chaser), 'C' (horizontal charger), or 'D' (vertical charger).
     *
     * <p>These positions are captured during construction; the 'X'/'O'/'H'/
     * 'C'/'D' markers themselves are replaced with empty floor so the grid
     * never shows a stale enemy character. GameState calls this to build its
     * Enemy objects.
     *
     * @return the list of enemy spawn descriptors (never null)
     */
    public List<int[]> getEnemyPositions() {
        return enemyPositions;
    }
}
