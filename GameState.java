import java.util.ArrayList;
import java.util.List;

/**
 * GameState class
 * Holds the mutable state of the player: the current row and column
 * indices on the board, plus the direction the player is facing. It also
 * owns the running score, the remaining lives, the game-over flag, and the
 * list of patrolling enemies.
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
 * Each tick the enemies also advance one tile (via {@link Enemy#move(Board)}).
 * A collision is detected either when a player and an enemy end a tick on
 * the same cell, or when they swap cells during the same tick. A collision
 * decrements the remaining lives, returns the player and every enemy to their
 * respective start positions, and freezes all enemy movement for a fixed
 * number of ticks (a brief invulnerability window). When the lives drop to
 * zero the game-over flag is set. The board itself is never reset by a
 * collision; only the player's position moves.
 *
 * Enemies are created lazily on the first tick from the spawn positions
 * reported by {@link Board#getEnemyPositions()}, so the original
 * {@link #GameState(int, int)} constructor (and its use by {@code GamePanel})
 * continues to work unchanged.
 *
 * This class has no dependency on Swing; it operates purely on Board
 * data so it can be unit tested in isolation.
 *
 * @author Arnav Prasad, lab sec 14
 * @version Dec 7, 2026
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

    // The number of lives the player starts with
    private static final int STARTING_LIVES = 3;

    // How many ticks enemy movement is frozen after a collision
    private static final int COLLISION_PAUSE_TICKS = 7;

    // The player's starting row index (the cell to return to after a collision)
    private final int startRow;

    // The player's starting column index (the cell to return to after a collision)
    private final int startCol;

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

    // The number of lives remaining (starts at STARTING_LIVES)
    private int lives;

    // Whether the player has run out of lives
    private boolean gameOver;

    // The patrolling enemies; populated lazily from the board on first tick
    private List<Enemy> enemies;

    // Number of remaining ticks that enemy movement is frozen after a collision
    private int freezeTicks;

    /**
     * Creates a GameState with the player at the given starting position
     * and a direction of {@link Direction#NONE}. The starting position is
     * remembered so the player can be returned there after a collision.
     *
     * @param playerRow the starting row index
     * @param playerCol the starting column index
     */
    public GameState(int playerRow, int playerCol) {
        this.startRow = playerRow;
        this.startCol = playerCol;
        this.playerRow = playerRow;
        this.playerCol = playerCol;
        this.direction = Direction.NONE;
        this.score = 0;
        this.hasKey = false;
        this.levelComplete = false;
        this.lives = STARTING_LIVES;
        this.gameOver = false;
        this.enemies = null;
        this.freezeTicks = 0;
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
     * Gets the number of lives the player has remaining.
     *
     * @return the current life count
     */
    public int getLives() {
        return lives;
    }

    /**
     * Reports whether the player has run out of lives (a collision reduced
     * the life count to zero).
     *
     * @return true if the game is over
     */
    public boolean isGameOver() {
        return gameOver;
    }

    /**
     * Returns the list of enemies currently patrolling the board. The list
     * is populated lazily from {@link Board#getEnemyPositions()} on the first
     * call to {@link #move(Board)}; before that it is empty. Each enemy
     * tracks its own starting position.
     *
     * @return the list of enemies (never null)
     */
    public List<Enemy> getEnemies() {
        if (enemies == null) {
            return new ArrayList<>();
        }
        return enemies;
    }

    /*
     * Creates the enemy list from the spawn descriptors reported by the
     * board. Each descriptor is an int[3] of the form {row, col, typeChar}.
     * Does nothing if the enemies have already been created.
     */
    private void ensureEnemies(Board board) {
        if (enemies != null) {
            return;
        }
        enemies = new ArrayList<>();
        for (int[] e : board.getEnemyPositions()) {
            enemies.add(new Enemy(e[0], e[1], (char) e[2]));
        }
    }

    /**
     * Advances the game by one tick: it moves the player (if the move is
     * legal), then moves every enemy one tile and checks for collisions.
     *
     * A player move is legal when the player is facing a direction (not
     * {@link Direction#NONE}) and the target cell is not a wall. After a
     * successful move the cell is inspected: a pellet adds 10 to the score
     * and is cleared; the key is collected, clearing its cell and unlocking
     * the exit door; and standing on an unlocked exit door completes the level.
     *
     * A collision occurs when, after this tick, a player and an enemy share a
     * cell, or when the player and an enemy swap cells during the tick. On a
     * collision the life count is decremented, the player and every enemy are
     * returned to their respective start positions, and all enemy movement is
     * frozen for a fixed number of ticks. When the life count reaches zero the
     * game-over flag is set. The board grid is never modified by a collision.
     *
     * @param board the board used to check for walls and to inspect cells
     * @return true if the player moved, false if the player's move was illegal
     * @throws IllegalArgumentException if board is null
     */
    public boolean move(Board board) {
        if (board == null) {
            throw new IllegalArgumentException("Board must not be null");
        }

        ensureEnemies(board);

        // Record the player's position before this tick, for swap detection.
        final int prevPlayerRow = playerRow;
        final int prevPlayerCol = playerCol;

        boolean playerMoved = movePlayer(board);

        if (!enemies.isEmpty() && freezeTicks > 0) {
            // Enemies are paused this tick (post-collision invulnerability
            // window, measured in ticks rather than real time). Consume one
            // tick of the freeze and leave every enemy where it is.
            freezeTicks--;
        } else if (!enemies.isEmpty()) {
            // Move each enemy one tile, remembering where it was for swap
            // detection, then test for a collision with the player.
            for (Enemy enemy : enemies) {
                final int enemyPrevRow = enemy.getRow();
                final int enemyPrevCol = enemy.getCol();
                enemy.move(board);

                boolean sameCell = enemy.getRow() == playerRow
                    && enemy.getCol() == playerCol;
                boolean swap = enemy.getRow() == prevPlayerRow
                    && enemy.getCol() == prevPlayerCol
                    && playerRow == enemyPrevRow
                    && playerCol == enemyPrevCol;

                if (sameCell || swap) {
                    handleCollision();
                    break;
                }
            }
        }

        return playerMoved;
    }

    /*
     * Performs the player's one-cell move for this tick and resolves the
     * contents of the destination cell. Returns true if the player actually
     * moved, false if the move was illegal (NONE direction or a wall).
     */
    private boolean movePlayer(Board board) {
        if (gameOver || levelComplete) {
            return false;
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

    /*
     * Resolves a player/enemy collision: decrement lives, return the player
     * to its start position, and freeze enemy movement for one second. When
     * the lives reach zero the game-over flag is set. The board grid is left
     * untouched.
     */
    private void handleCollision() {
        lives--;
        playerRow = startRow;
        playerCol = startCol;
        // Return every enemy to its own starting position, then freeze enemy
        // movement for a fixed number of ticks (not real time).
        for (Enemy enemy : enemies) {
            enemy.resetToStart();
        }
        freezeTicks = COLLISION_PAUSE_TICKS;
        if (lives <= 0) {
            lives = 0;
            gameOver = true;
        }
    }
}
