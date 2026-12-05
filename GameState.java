/**
 * GameState class
 * Holds the mutable state of the player: the current row and column
 * indices on the board, plus the direction the player is facing.
 *
 * Movement is performed one tick at a time via the {@link #move(Board)}
 * method. A move is legal only when the player is actually facing a
 * direction (not {@link Direction#NONE}) and the cell the player would
 * step into is not a wall. If a move is illegal, the player's position
 * does not change.
 *
 * After each successful move, the cell the player now occupies is
 * inspected: pellets add to the score and are cleared, the key is
 * collected (unlocking any locked exit door), and standing on the
 * unlocked exit door completes the level.
 *
 * This class has no dependency on Swing; it operates purely on Board
 * data so it can be unit tested in isolation.
 *
 * @author Arnav Prasad, lab sec 14
 * @version Dec 5, 2026
 */
public class GameState {

    /**
     * The four cardinal directions the player may face, plus NONE to
     * represent that the player is not currently attempting to move.
     */
    public enum Direction {
        /** Moving up: decreases the row index. */
        NORTH,
        /** Moving down: increases the row index. */
        SOUTH,
        /** Moving right: increases the column index. */
        EAST,
        /** Moving left: decreases the column index. */
        WEST,
        /** No movement. */
        NONE
    }

    // The player's current row index on the board
    private int playerRow;

    // The player's current column index on the board
    private int playerCol;

    // The direction the player is currently facing (defaults to no movement)
    private Direction direction;

    // The running score: +10 for every pellet collected
    private int score;

    // Whether the player has collected the key
    private boolean hasKey;

    // Whether the player has reached the unlocked exit door
    private boolean levelComplete;

    /**
     * Creates a GameState with the player at the given starting position
     * and a direction of {@link Direction#NONE}.
     *
     * @param playerRow the starting row index
     * @param playerCol the starting column index
     */
    public GameState(int playerRow, int playerCol) {
        this.playerRow = playerRow;
        this.playerCol = playerCol;
        this.direction = Direction.NONE;
        this.score = 0;
        this.hasKey = false;
        this.levelComplete = false;
    }

    /**
     * Gets the player's current row index.
     *
     * @return the current row index
     */
    public int getPlayerRow() {
        return playerRow;
    }

    /**
     * Gets the player's current column index.
     *
     * @return the current column index
     */
    public int getPlayerCol() {
        return playerCol;
    }

    /**
     * Accessor method for the player's current direction.
     *
     * @return the current direction
     */
    public Direction getDirection() {
        return direction;
    }

    /**
     * Mutator method for the player's current direction.
     * The direction must not be null; use {@link Direction#NONE} to
     * indicate no movement.
     *
     * @param direction the new direction to face
     * @throws IllegalArgumentException if direction is null
     */
    public void setDirection(Direction direction) {
        if (direction == null) {
            throw new IllegalArgumentException("Direction must not be null");
        }
        this.direction = direction;
    }

    /**
     * Gets the current score.
     *
     * @return the running point total
     */
    public int getScore() {
        return score;
    }

    /**
     * Reports whether the player has collected the key.
     *
     * @return true if the key has been collected
     */
    public boolean hasKey() {
        return hasKey;
    }

    /**
     * Reports whether the player has reached the unlocked exit door.
     *
     * @return true if the level is complete
     */
    public boolean isLevelComplete() {
        return levelComplete;
    }

    /**
     * Moves the player one tick in the current direction if the move
     * is legal. A move is legal when:
     *   1. The player is facing an actual direction (not NONE), and
     *   2. The cell the player would step into is not a wall.
     *
     * Board treats out-of-bounds cells as walls, so this check also
     * keeps the player inside the grid. If the move is illegal, the
     * player's position is left unchanged.
     *
     * After a successful move, the cell the player now occupies is
     * inspected: a pellet adds 10 to the score and is cleared; the key
     * is collected, clearing its cell and unlocking the exit door; and
     * standing on an unlocked exit door completes the level.
     *
     * @param board the board used to check for walls and to inspect cells
     * @return true if the player moved, false if the move was illegal
     * @throws IllegalArgumentException if board is null
     */
    public boolean move(Board board) {
        if (board == null) {
            throw new IllegalArgumentException("Board must not be null");
        }

        // No movement requested this tick
        if (direction == Direction.NONE) {
            return false;
        }

        // Compute the target cell based on the current direction
        int targetRow = playerRow;
        int targetCol = playerCol;
        switch (direction) {
            case NORTH:
                targetRow = playerRow - 1;
                break;
            case SOUTH:
                targetRow = playerRow + 1;
                break;
            case EAST:
                targetCol = playerCol + 1;
                break;
            case WEST:
                targetCol = playerCol - 1;
                break;
            default:
                // Unreachable: NONE handled above, all enum values covered
                return false;
        }

        // If the target cell is a wall (or off the board), do not move
        if (board.isWall(targetRow, targetCol)) {
            return false;
        }

        // The move is legal; apply it
        playerRow = targetRow;
        playerCol = targetCol;

        // Inspect the cell the player is now standing on
        char cell = board.getCell(playerRow, playerCol);
        if (cell == '.') {
            score += 10;
            board.setCell(playerRow, playerCol, ' ');
        } else if (cell == 'K') {
            hasKey = true;
            board.setCell(playerRow, playerCol, ' ');
            board.unlockExit();
        } else if (cell == 'e') {
            levelComplete = true;
        }

        return true;
    }
}
