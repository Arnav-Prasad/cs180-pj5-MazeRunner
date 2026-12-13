import java.util.ArrayList;
import java.util.List;

/**
 * GameState class
 * Holds the mutable state of the player: the current row and column
 * indices on the board, plus the direction the player is facing. It also
 * owns the running score, the remaining lives, the game-over flag, and the
 * list of enemies (patrolling 'X'/'O' wolves and chasing 'H' robots).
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
 * On each tick the enemies that are due to move also advance one tile:
 * patrolling wolves step along their axis via {@link Enemy#move(Board)} on the
 * level's move interval, while 'H' robots step toward the player via
 * {@link Enemy#moveTowards(Board, int, int)} every other tick.
 * A collision is detected either when a player and an enemy end a tick on
 * the same cell, or when they swap cells during the same tick. A collision
 * decrements the remaining lives, returns the player and every enemy to their
 * respective start positions, and freezes all enemy movement for a fixed
 * number of ticks (a brief invulnerability window). When the lives drop to
 * zero the game-over flag is set. The board itself is never reset by a
 * collision; the player and every enemy return to their starting positions.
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

    // How many ticks pass between robot moves: an 'H' robot chases the player
    // one tile every second tick, independently of the level's patroller
    // interval.
    private static final int ROBOT_MOVE_INTERVAL = 2;

    // How many single-cell steps a charger ('C'/'D') takes each tick: it moves
    // two cells per tick, one at a time, with a collision check after every
    // step. This is independent of the patroller interval and the robot cadence.
    private static final int CHARGER_STEPS_PER_TICK = 2;

    // The number of the last level; reaching its exit shows the victory screen
    private static final int FINAL_LEVEL = 3;

    // The player's starting row index (the cell to return to after a collision).
    // Not final because loading a new level replaces it with the new start.
    private int startRow;

    // The player's starting column index (the cell to return to after a collision).
    // Not final because loading a new level replaces it with the new start.
    private int startCol;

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

    // Whether the player has won by moving onto the open exit ('e'). Tracked
    // separately from levelComplete so the screen layer (GamePanel) can react
    // to a victory without changing the existing move() rules.
    private boolean victory;

    // The number of lives remaining (starts at STARTING_LIVES)
    private int lives;

    // Whether the player has run out of lives
    private boolean gameOver;

    // The patrolling enemies; populated lazily from the board on first tick
    private List<Enemy> enemies;

    // Number of remaining ticks that enemy movement is frozen after a collision
    private int freezeTicks;

    // The level currently loaded (0 until loadNextLevel is called). Tests that
    // use the (int, int) constructor never load a level, so this stays 0.
    private int currentLevel;

    // How many ticks each enemy move is spaced out over. Defaults to 1 (a wolf
    // steps every tick) so that EnemyTest, which never loads a level, sees the
    // original behavior. Loading level 1 sets this to 2; levels 2 and 3 set 1.
    private int enemyMoveInterval;

    // Counts ticks since the last enemy advance, used to implement the interval
    private int enemyTickCounter;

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
        this.victory = false;
        this.lives = STARTING_LIVES;
        this.gameOver = false;
        this.enemies = null;
        this.freezeTicks = 0;
        this.currentLevel = 0;
        this.enemyMoveInterval = 1;
        this.enemyTickCounter = 0;
    }

    /**
     * Loads the given level into this game state, advancing to the next
     * level of the game. The board argument must already contain the new
     * level's layout; this method resets the per-level state so the player
     * begins fresh on it:
     * <ul>
     *   <li>the player's current and start positions are reset to the
     *       board's player start marker;</li>
     *   <li>the key flag and level-complete flag are cleared;</li>
     *   <li>the enemy list is cleared so it is rebuilt (lazily) from the new
     *       board, and the post-collision freeze and tick counter are reset;</li>
     *   <li>the enemy move interval is set for the level: 2 on level 1 (wolves
     *       move every second tick) and 1 on levels 2 and 3 (every tick).</li>
     * </ul>
     *
     * <p>The running score and remaining lives are intentionally preserved
     * across levels. Calling this method also marks a level as loaded, so
     * only then does stepping onto an unlocked exit on a non-final level
     * advance the game rather than trigger the victory screen (see
     * {@link #movePlayer(Board)}).
     *
     * @param board the newly loaded level's board
     * @param levelNumber the 1-based level number being loaded
     * @throws IllegalArgumentException if board is null
     */
    public void loadNextLevel(Board board, int levelNumber) {
        if (board == null) {
            throw new IllegalArgumentException("Board must not be null");
        }
        this.currentLevel = levelNumber;

        // Reset the player to the new level's start marker.
        int[] start = board.getPlayerStart();
        this.startRow = start[0];
        this.startCol = start[1];
        this.playerRow = start[0];
        this.playerCol = start[1];
        this.direction = Direction.NONE;

        // Clear per-level flags and the lazily built enemy list.
        this.hasKey = false;
        this.levelComplete = false;
        this.victory = false;
        this.enemies = null;
        this.freezeTicks = 0;
        this.enemyTickCounter = 0;

        // Wolves move every 2nd tick on level 1, every tick on levels 2 and 3.
        this.enemyMoveInterval = (levelNumber == 1) ? 2 : 1;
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
     * Reports whether the player has won by moving onto the open exit
     * ('e'). This is set at the same moment {@link #isLevelComplete()}
     * becomes true but is tracked as its own flag so the view layer can
     * switch to a victory screen.
     *
     * @return true if the player has reached the open exit
     */
    public boolean isVictory() {
        return victory;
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
     * legal), then advances the enemies due to move this tick (wolves on the
     * level's interval, robots every other tick) and checks for collisions.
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

        // Advance the per-tick counter used to space out enemy movement for
        // levels whose wolves move only on every Nth tick.
        enemyTickCounter++;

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
            // Patrollers ('X'/'O') step on the level's move interval; robots
            // ('H') step once every ROBOT_MOVE_INTERVAL ticks. An enemy whose
            // own cadence does not fall on this tick is simply skipped.
            final boolean patrollerTick =
                enemyTickCounter % enemyMoveInterval == 0;
            final boolean robotTick =
                enemyTickCounter % ROBOT_MOVE_INTERVAL == 0;
            for (Enemy enemy : enemies) {
                if (enemy.isCharger()) {
                    // A charger ignores the patroller interval and the robot
                    // cadence: it acts every tick, moving up to
                    // CHARGER_STEPS_PER_TICK cells one at a time (2 per tick)
                    // and checking for a collision after every individual step.
                    // stepCharger itself keeps the charger still while idle
                    // (running only its turn timer) and while returning.
                    for (int step = 0; step < CHARGER_STEPS_PER_TICK; step++) {
                        final int stepPrevRow = enemy.getRow();
                        final int stepPrevCol = enemy.getCol();
                        boolean stepped = enemy.stepCharger(
                            board, playerRow, playerCol);
                        if (collides(enemy.getRow(), enemy.getCol(),
                                stepPrevRow, stepPrevCol,
                                playerRow, playerCol,
                                prevPlayerRow, prevPlayerCol)) {
                            handleCollision();
                            break;
                        }
                        // The charger did not change cells (idle at its spawn,
                        // or blocked by a wall), so no further steps this tick.
                        if (!stepped) {
                            break;
                        }
                        // While returning to its spawn the charger moves only
                        // one cell per tick (unlike the two-cell charge), so a
                        // single completed step ends this tick's movement.
                        if (enemy.isReturning()) {
                            break;
                        }
                    }
                } else {
                    final boolean isRobot = enemy.getType() == Enemy.ROBOT;
                    if (isRobot ? !robotTick : !patrollerTick) {
                        continue;
                    }
                    final int enemyPrevRow = enemy.getRow();
                    final int enemyPrevCol = enemy.getCol();
                    if (isRobot) {
                        // Chase the player: one tile along the shortest route
                        // reported by the Pathfinder from the robot's cell to
                        // the player's current cell. When no route exists
                        // (nextStep returns null) the robot remains in place.
                        enemy.moveTowards(board, playerRow, playerCol);
                    } else {
                        enemy.move(board);
                    }

                    if (collides(enemy.getRow(), enemy.getCol(),
                            enemyPrevRow, enemyPrevCol,
                            playerRow, playerCol,
                            prevPlayerRow, prevPlayerCol)) {
                        // The robot acts exactly like the wolves on a
                        // collision: handleCollision returns the player to its
                        // start, calls resetToStart on every enemy (the robot
                        // included, so it returns to its original 'H' spawn),
                        // and freezes all enemy movement for the pause.
                        handleCollision();
                        break;
                    }
                }
            }

            // Catch the positional case that the per-enemy loop above can
            // miss: an enemy that did not move this tick (a patroller
            // between its interval steps, or a robot between its chase
            // steps) can already occupy the cell the player just moved
            // onto. Sharing the player's cell after a tick is a catch
            // regardless of who moved, so scan every enemy once here. The
            // scan is skipped when this tick already resolved a collision
            // (handleCollision set freezeTicks) and, because it lives in
            // the non-frozen branch, is also skipped during the 7-tick
            // post-collision invulnerability window.
            if (freezeTicks == 0) {
                for (Enemy enemy : enemies) {
                    if (enemy.getRow() == playerRow
                            && enemy.getCol() == playerCol) {
                        handleCollision();
                        break;
                    }
                }
            }
        }

        return playerMoved;
    }

    /*
     * Decides whether an enemy that just moved to (enemyRow, enemyCol) from
     * (enemyPrevRow, enemyPrevCol) collides with the player, who is now at
     * (playerRow, playerCol) having started the tick at (prevPlayerRow,
     * prevPlayerCol). A collision is either a shared cell or a one-tick swap
     * of cells. This mirrors the original inline check so patrollers, robots,
     * and every charger step use the same rule.
     */
    private boolean collides(int enemyRow, int enemyCol,
                             int enemyPrevRow, int enemyPrevCol,
                             int playerRow, int playerCol,
                             int prevPlayerRow, int prevPlayerCol) {
        boolean sameCell = enemyRow == playerRow && enemyCol == playerCol;
        boolean swap = enemyRow == prevPlayerRow && enemyCol == prevPlayerCol
            && playerRow == enemyPrevRow && playerCol == enemyPrevCol;
        return sameCell || swap;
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
            // Reaching the exit is only a victory on the final level. On
            // earlier levels the level is merely completed, and GamePanel
            // advances to the next level. When no level has been loaded
            // (currentLevel == 0, e.g. the unit tests) this stays false,
            // which is fine because those tests only check levelComplete.
            victory = (currentLevel >= FINAL_LEVEL);
        }

        return true;
    }

    /*
     * Resolves a player/enemy collision: decrement lives, return the player
     * to its start position, and freeze enemy movement for COLLISION_PAUSE_TICKS
     * ticks (not real time). When the lives reach zero the game-over flag is
     * set. The board grid is left untouched.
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
