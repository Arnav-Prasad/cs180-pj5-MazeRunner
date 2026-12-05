/**
 * Represents the game board as a grid of characters.
 * Each cell can be a wall (#), pellet (.), player (P), or empty space ( ).
 * Invalid indices (negative or out of bounds) are treated as walls.
 *
 * The constructor validates the grid: all rows must be the same length,
 * and exactly one 'P' must be present. The 'P' is replaced with '.' so
 * that drawing code never sees a stale player character.
 */
public class Board {

    private final String[] grid;
    private final int playerRow;
    private final int playerCol;

    /**
     * Creates a Board from an array of Strings, where each String represents a row.
     * Validates that all rows have equal length and that exactly one 'P' exists.
     *
     * @param grid the rows of the board
     * @throws IllegalArgumentException if grid is null/empty or rows are uneven
     * @throws IllegalStateException    if there is not exactly one 'P' in the grid
     */
    public Board(String[] grid) {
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

        // Replace 'P' with '.' so the grid is clean after construction
        String[] cleaned = new String[grid.length];
        for (int r = 0; r < grid.length; r++) {
            if (r == foundRow) {
                StringBuilder sb = new StringBuilder(grid[r]);
                sb.setCharAt(foundCol, '.');
                cleaned[r] = sb.toString();
            } else {
                cleaned[r] = grid[r];
            }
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
        return grid[0].length();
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
        if (col < 0 || col >= grid[row].length()) {
            return '#';
        }
        return grid[row].charAt(col);
    }

    /**
     * Checks whether the cell at (row, col) is a wall.
     * Invalid positions are treated as walls.
     *
     * @param row the row index
     * @param col the column index
     * @return true if the cell is a wall or the position is invalid
     */
    public boolean isWall(int row, int col) {
        return getCell(row, col) == '#';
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
}
