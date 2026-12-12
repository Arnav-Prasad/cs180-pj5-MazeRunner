/**
 * Enemy class
 * An enemy that advances one tile per move. A patrolling enemy ('X'/'O')
 * travels along a single row or column, reversing direction whenever the next
 * cell would be a wall; a robot chaser ('H') instead steps one tile along a
 * shortest route toward the player computed by {@link Pathfinder}; and a
 * charger ('C'/'D') stands still at its spawn, sweeping its line of sight
 * along a fixed axis, and only lunges when it spots the player down that axis.
 *
 * The enemy type determines how it moves:
 *   'X' is a horizontal patroller: it moves along its row (column changes).
 *   'O' is a vertical patroller:   it moves along its column (row changes).
 *   'H' is a robot chaser:         it follows the player along a BFS route.
 *   'C' is a horizontal charger:   it watches its row, lunging along it.
 *   'D' is a vertical charger:     it watches its column, lunging along it.
 *
 * An enemy is constructed from the position that {@link Board} reports after
 * it has replaced the 'X'/'O'/'H'/'C'/'D' marker with ordinary floor, so the
 * board's grid never contains an enemy character once the game is running.
 * The enemy keeps both its current and starting positions so {@link GameState}
 * can return it (and the player) to a known state on a collision.
 *
 * This class has no dependency on Swing; it operates purely on {@link Board}
 * data and advances exactly one tile per call to {@link #move(Board)} (for
 * patrollers) or {@link #moveTowards(Board, int, int)} (for robots), each
 * driven once per 150&nbsp;ms tick by the caller.
 *
 * @author Arnav Prasad, lab sec 14
 * @version Dec 7, 2026
 */
public class Enemy {

    /** Character marking a horizontal patroller in the level layout. */
    public static final char HORIZONTAL = 'X';

    /** Character marking a vertical patroller in the level layout. */
    public static final char VERTICAL = 'O';

    /**
     * Character marking a robot chaser in the level layout. Unlike the 'X'/'O'
     * patrollers, an 'H' robot does not walk a fixed axis: each time it is
     * allowed to move it asks {@link Pathfinder} for the next step of a
     * shortest route from its own cell to the player's current cell, and steps
     * one tile that way (or stays put when no route exists).
     */
    public static final char ROBOT = 'H';

    /**
     * Character marking a horizontal charger in the level layout. A charger
     * stands still at its spawn and sweeps a fixed line of sight along its
     * row, reversing that facing on a 20-tick timer. It only moves when it
     * spots the player down that line (with no wall between), charging two
     * cells per tick (one at a time) toward the first wall, and it returns to
     * its spawn once the player leaves its row or its sight is blocked. A
     * horizontal charger initially looks EAST.
     */
    public static final char HORIZONTAL_CHARGER = 'C';

    /**
     * Character marking a vertical charger in the level layout. Behaves exactly
     * like {@link #HORIZONTAL_CHARGER} but watches its column instead of its
     * row, and initially looks SOUTH.
     */
    public static final char VERTICAL_CHARGER = 'D';

    /** Number of ticks a charger (idle at its spawn) waits before turning around. */
    public static final int CHARGER_TURN_TICKS = 20;

    // The enemy's orientation marker ('X', 'O', 'H', 'C', or 'D')
    private final char type;

    // The enemy's current row and column indices
    private int row;
    private int col;

    // The enemy's starting position, captured at construction for respawn
    private final int startRow;
    private final int startCol;

    // The per-step direction. A horizontal patroller changes columns, a
    // vertical patroller changes rows. Both start moving in the positive axis.
    private int dRow;
    private int dCol;

    // The two-frame leg animation cycle (0 or 1). It advances only when the
    // enemy actually changes cells (inside move), so when the enemy is frozen
    // during the post-collision respawn pause, move() is not called and the
    // legs naturally stay on the same frame, pausing the walk cycle.
    private int legFrame;

    // ---- Charger ('C'/'D') state -------------------------------------------
    // Whether this enemy is a charger. Cached from the type for clarity.
    private final boolean charger;

    // True while the charger is actively moving (either lunging toward a
    // spotted player or walking back to its spawn). When false, the charger is
    // idle at its spawn and the turn timer runs.
    private boolean charging;

    // True while a charging charger is walking back to its spawn after losing
    // sight of the player. While false and charging, it is lunging toward the
    // player. Reset to false whenever the charger returns to idle at spawn.
    private boolean returning;

    // Counts the ticks the idle charger has spent facing its current way.
    // When it reaches CHARGER_TURN_TICKS the charger turns around and the
    // counter resets. Only advances while the charger is idle at its spawn
    // (charging == false), so it is frozen during both a charge and the
    // post-collision pause (GameState only ticks it in the idle branch, which
    // is itself skipped while the freeze is active).
    private int turnCounter;

    /**
     * Creates an enemy of the given type at the given starting position.
     * A horizontal ('X') enemy travels along its row and a vertical ('O')
     * enemy along its column, each beginning in the positive direction along
     * its axis. A robot ('H') has no patrol axis: it starts with a zero
     * direction and re-paths toward the player on every moveTowards call. A
     * charger ('C'/'D') stands still at its spawn and sweeps a fixed line of
     * sight along its axis; a horizontal charger initially looks EAST and a
     * vertical charger initially looks SOUTH.
     *
     * @param row  the starting row index
     * @param col  the starting column index
     * @param type {@link #HORIZONTAL} ('X'), {@link #VERTICAL} ('O'),
     *             {@link #ROBOT} ('H'), {@link #HORIZONTAL_CHARGER} ('C'), or
     *             {@link #VERTICAL_CHARGER} ('D')
     * @throws IllegalArgumentException if type is not one of 'X', 'O', 'H',
     *         'C', or 'D'
     */
    public Enemy(int row, int col, char type) {
        if (type != HORIZONTAL && type != VERTICAL && type != ROBOT
            && type != HORIZONTAL_CHARGER && type != VERTICAL_CHARGER) {
            throw new IllegalArgumentException(
                "Enemy type must be 'X', 'O', 'H', 'C', or 'D', got: " + type);
        }
        this.type = type;
        this.row = row;
        this.col = col;
        this.startRow = row;
        this.startCol = col;
        this.charger = (type == HORIZONTAL_CHARGER
            || type == VERTICAL_CHARGER);
        // A charger begins idle at its spawn: not charging, not returning, and
        // its turn timer starts fresh. These are reset again in resetToStart().
        this.charging = false;
        this.returning = false;
        this.turnCounter = 0;
        if (type == HORIZONTAL) {
            this.dRow = 0;
            this.dCol = 1;
        } else if (type == VERTICAL) {
            this.dRow = 1;
            this.dCol = 0;
        } else if (type == HORIZONTAL_CHARGER) {
            // A horizontal charger initially looks EAST (+column).
            this.dRow = 0;
            this.dCol = 1;
        } else if (type == VERTICAL_CHARGER) {
            // A vertical charger initially looks SOUTH (+row).
            this.dRow = 1;
            this.dCol = 0;
        } else {
            // A robot has no fixed patrol axis; it steps along the route
            // reported by Pathfinder, so its direction starts at zero.
            this.dRow = 0;
            this.dCol = 0;
        }
    }

    /**
     * Advances the enemy by one tile. If the next cell along the enemy's
     * current axis is a wall (per {@link Board#isWall(int, int)}), the enemy
     * reverses direction and moves the other way instead; otherwise it simply
     * steps forward. Because a patroller always has a walkable cell behind it,
     * the reversed step is always legal.
     *
     * @param board the board used to test for walls
     * @throws IllegalArgumentException if board is null
     */
    public void move(Board board) {
        if (board == null) {
            throw new IllegalArgumentException("Board must not be null");
        }
        int nextRow = row + dRow;
        int nextCol = col + dCol;
        if (board.isWall(nextRow, nextCol)) {
            // Reverse and try the opposite cell.
            dRow = -dRow;
            dCol = -dCol;
            nextRow = row + dRow;
            nextCol = col + dCol;
        }
        row = nextRow;
        col = nextCol;
        // The wolf changed cells this tick, so advance the two-frame walk
        // cycle. This is intentionally inside move(): while GameState freezes
        // enemies (post-collision respawn pause) move() is not called, so the
        // legs stay on the current frame and the animation is paused too.
        legFrame = 1 - legFrame;
    }

    /**
     * Returns the enemy to its starting position and restores its initial
     * patrol direction (the positive direction along its axis). Called by
     * {@link GameState} after a player/enemy collision so every enemy respawns
     * exactly where it began.
     */
    public void resetToStart() {
        this.row = startRow;
        this.col = startCol;
        if (type == HORIZONTAL) {
            this.dRow = 0;
            this.dCol = 1;
        } else if (type == VERTICAL) {
            this.dRow = 1;
            this.dCol = 0;
        } else if (type == HORIZONTAL_CHARGER) {
            // Charger respawns idle at its spawn, looking EAST again.
            this.dRow = 0;
            this.dCol = 1;
        } else if (type == VERTICAL_CHARGER) {
            // Charger respawns idle at its spawn, looking SOUTH again.
            this.dRow = 1;
            this.dCol = 0;
        } else {
            // Robot: no patrol direction to restore, it will re-path on its
            // next moveTowards() call.
            this.dRow = 0;
            this.dCol = 0;
        }
        // A charger returns to a fully idle state: not charging, not
        // returning, and its turn timer restarts from zero at the spawn.
        this.charging = false;
        this.returning = false;
        this.turnCounter = 0;
        // Restart the walk cycle so a respawned enemy begins on the first leg
        // frame, consistent with a freshly constructed enemy.
        this.legFrame = 0;
    }

    /**
     * Advances a robot enemy by one tile toward the target cell, following the
     * next step of a shortest route computed by {@link Pathfinder}. The target
     * is normally the player's current cell and the start is the robot's
     * current cell.
     *
     * <p>If {@link Pathfinder#nextStep(Board, int, int, int, int)} reports no
     * step (the robot already shares the target cell, or no route exists), the
     * robot remains in place. The two-frame leg cycle advances only when the
     * robot actually changes cells, mirroring {@link #move(Board)}.
     *
     * <p>This method ignores the {@code type} and may be called on any enemy;
     * it is intended for {@link #ROBOT} enemies. The caller controls how often
     * it is invoked (the robot in this game steps once every two ticks).
     *
     * @param board     the board used to compute the route and test walls
     * @param targetRow the target cell's row index (the player's current row)
     * @param targetCol the target cell's column index (the player's current col)
     * @throws IllegalArgumentException if board is null
     */
    public void moveTowards(Board board, int targetRow, int targetCol) {
        if (board == null) {
            throw new IllegalArgumentException("Board must not be null");
        }
        GameState.Direction step = Pathfinder.nextStep(
            board, row, col, targetRow, targetCol);
        // No step means the robot is already on the target or cannot reach it:
        // remain in place.
        if (step == null) {
            return;
        }
        int nextRow = row;
        int nextCol = col;
        switch (step) {
            case NORTH:
                nextRow = row - 1;
                break;
            case SOUTH:
                nextRow = row + 1;
                break;
            case EAST:
                nextCol = col + 1;
                break;
            case WEST:
                nextCol = col - 1;
                break;
            default:
                return; // NONE or sentinel: do not move
        }
        // The route only crosses walkable cells, but guard anyway so a robot
        // never steps onto a wall or locked door.
        if (board.isWall(nextRow, nextCol)) {
            return;
        }
        row = nextRow;
        col = nextCol;
        legFrame = 1 - legFrame;
    }

    /**
     * Reports whether this enemy is a charger ('C' or 'D'). GameState uses
     * this to give chargers their per-step, line-of-sight driven movement and
     * their after-every-step collision checks instead of the patroller/robot
     * cadence.
     *
     * @return true if this enemy is a horizontal ('C') or vertical ('D') charger
     */
    public boolean isCharger() {
        return charger;
    }

    /**
     * Returns the direction the charger is currently facing. While idle at its
     * spawn this is the sweep direction; while charging it is the direction
     * toward the player it last spotted; while returning it points back toward
     * the spawn. Non-chargers report their patrol heading (or NONE for a robot).
     *
     * @return the current facing as a {@link GameState.Direction}
     */
    public GameState.Direction getFacing() {
        if (dRow == -1) {
            return GameState.Direction.NORTH;
        }
        if (dRow == 1) {
            return GameState.Direction.SOUTH;
        }
        if (dCol == -1) {
            return GameState.Direction.WEST;
        }
        if (dCol == 1) {
            return GameState.Direction.EAST;
        }
        return GameState.Direction.NONE;
    }

    /**
     * Reports whether a charger is currently in a movement cycle (either
     * lunging toward a spotted player or returning to its spawn). While false,
     * the charger is idle at its spawn and its 20-tick turn timer is running.
     * Always false for non-charger enemies.
     *
     * @return true if the charger is charging or returning, false otherwise
     */
    public boolean isCharging() {
        return charging;
    }

    /**
     * Reports whether the charger is currently walking back to its spawn after
     * losing line of sight with the player.
     *
     * @return true if the charger is on its return leg, false otherwise
     */
    public boolean isReturning() {
        return returning;
    }

    /**
     * Returns the charger's turn-timer tick count (how many idle ticks it has
     * faced its current way, in 0..CHARGER_TURN_TICKS-1). Informational; only
     * meaningful for chargers.
     *
     * @return the current turn-counter value
     */
    public int getTurnCounter() {
        return turnCounter;
    }

    /**
     * Reports whether a charger currently has line of sight to the player: the
     * player must lie on the charger's axis (its row for a 'C', its column for
     * a 'D'), in the direction the charger is facing, with no wall cell in
     * between. The player's own cell is not required to be empty of walls
     * (only the cells strictly between the charger and the player are checked).
     *
     * @param board     the board used to test for walls
     * @param playerRow the player's current row index
     * @param playerCol the player's current column index
     * @return true if the charger sees the player ahead of it along its facing
     * @throws IllegalArgumentException if board is null
     */
    public boolean seesPlayer(Board board, int playerRow, int playerCol) {
        if (board == null) {
            throw new IllegalArgumentException("Board must not be null");
        }
        if (type == HORIZONTAL_CHARGER) {
            if (playerRow != row) {
                return false;
            }
            int delta = playerCol - col;
            // Player must be ahead in the facing direction, not on this cell
            // and not behind the charger.
            if ((dCol > 0 && delta <= 0) || (dCol < 0 && delta >= 0)) {
                return false;
            }
            for (int c = col + dCol; c != playerCol; c += dCol) {
                if (board.isWall(row, c)) {
                    return false;
                }
            }
            return true;
        }
        if (type == VERTICAL_CHARGER) {
            if (playerCol != col) {
                return false;
            }
            int delta = playerRow - row;
            if ((dRow > 0 && delta <= 0) || (dRow < 0 && delta >= 0)) {
                return false;
            }
            for (int r = row + dRow; r != playerRow; r += dRow) {
                if (board.isWall(r, col)) {
                    return false;
                }
            }
            return true;
        }
        // Only chargers use a line of sight.
        return false;
    }

    /**
     * Advances a charger by a single cell, implementing its stand-and-charge
     * behavior for one step. GameState calls this up to twice per tick (2 cells
     * per tick) and checks collisions after every call.
     *
     * <p>When the charger is idle at its spawn, it does not move; instead it
     * either begins charging (if it sees the player ahead) or ticks its 20-tick
     * turn timer, reversing its facing when the timer elapses. When charging,
     * it steps one cell toward the player while it still sees them; the moment
     * the player leaves its line of sight it turns around and starts returning.
     * When returning, it steps one cell back toward its spawn, but re-charges
     * if it spots the player again, and settles back to idle once it reaches
     * the spawn cell.
     *
     * @param board     the board used to test for walls and line of sight
     * @param playerRow the player's current row index
     * @param playerCol the player's current column index
     * @return true if the charger changed cells on this call (so the caller
     *         should check for a collision), false if it stayed put
     * @throws IllegalArgumentException if board is null
     */
    public boolean stepCharger(Board board, int playerRow, int playerCol) {
        if (board == null) {
            throw new IllegalArgumentException("Board must not be null");
        }
        if (!charger) {
            return false;
        }

        boolean sees = seesPlayer(board, playerRow, playerCol);

        // IDLE: stands still at the spawn. Start a charge if it sees the
        // player; otherwise run the turn timer (only active while at spawn).
        if (!charging) {
            if (sees) {
                charging = true;
                returning = false;
                return stepForward(board);
            }
            turnCounter++;
            if (turnCounter >= CHARGER_TURN_TICKS) {
                turnCounter = 0;
                dRow = -dRow;
                dCol = -dCol;
            }
            return false;
        }

        // CHARGING: step toward the player while it remains in line of sight.
        if (!returning) {
            if (sees) {
                return stepForward(board);
            }
            // Lost the player: turn around and start walking back to spawn.
            dRow = -dRow;
            dCol = -dCol;
            returning = true;
            return stepForward(board);
        }

        // RETURNING: re-charge if the player is spotted again ahead; settle
        // to idle at the spawn; otherwise keep stepping back toward the spawn.
        if (sees) {
            returning = false;
            return stepForward(board);
        }
        if (row == startRow && col == startCol) {
            charging = false;
            returning = false;
            turnCounter = 0;
            // Settling back at the spawn restores the default sweep facing
            // (EAST for a horizontal 'C', SOUTH for a vertical 'D') before the
            // turn timer resumes, rather than leaving the reversed direction.
            if (type == HORIZONTAL_CHARGER) {
                this.dRow = 0;
                this.dCol = 1;
            } else if (type == VERTICAL_CHARGER) {
                this.dRow = 1;
                this.dCol = 0;
            }
            return false;
        }
        return stepForward(board);
    }

    /*
     * Moves the enemy one cell along its current facing, unless that cell is a
     * wall (or off the board), in which case it stays put. Advances the
     * two-frame leg cycle only on a real step. Returns true if it moved.
     */
    private boolean stepForward(Board board) {
        int nextRow = row + dRow;
        int nextCol = col + dCol;
        if (board.isWall(nextRow, nextCol)) {
            return false;
        }
        row = nextRow;
        col = nextCol;
        legFrame = 1 - legFrame;
        return true;
    }

    /**
     * Returns the enemy's type marker.
     *
     * @return 'X' for horizontal, 'O' for vertical, 'H' for robot, 'C' for
     *         horizontal charger, or 'D' for vertical charger
     */
    public char getType() {
        return type;
    }

    /**
     * Gets the enemy's current per-step row direction.
     * A horizontal patroller reports 0 (it changes columns), while a vertical
     * patroller reports 1 or -1 depending on which way along its column it is
     * currently moving.
     *
     * @return -1, 0, or 1 for the row direction
     */
    public int getDirRow() {
        return dRow;
    }

    /**
     * Gets the enemy's current per-step column direction.
     * A vertical patroller reports 0 (it changes rows), while a horizontal
     * patroller reports 1 (moving right/east) or -1 (moving left/west)
     * depending on which way along its row it is currently moving.
     *
     * @return -1, 0, or 1 for the column direction
     */
    public int getDirCol() {
        return dCol;
    }

    /**
     * Gets the current leg animation frame of the walk cycle.
     *
     * @return 0 or 1, the two-frame leg cycle used for the walk animation
     */
    public int getLegFrame() {
        return legFrame;
    }

    /**
     * Gets the enemy's current row index.
     *
     * @return the current row index
     */
    public int getRow() {
        return row;
    }

    /**
     * Gets the enemy's current column index.
     *
     * @return the current column index
     */
    public int getCol() {
        return col;
    }

    /**
     * Gets the enemy's starting row index (captured at construction).
     *
     * @return the starting row index
     */
    public int getStartRow() {
        return startRow;
    }

    /**
     * Gets the enemy's starting column index (captured at construction).
     *
     * @return the starting column index
     */
    public int getStartCol() {
        return startCol;
    }
}
