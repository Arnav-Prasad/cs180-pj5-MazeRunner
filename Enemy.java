/**
 * Enemy class
 * An enemy that advances one tile per move. A patrolling enemy ('X'/'O')
 * travels along a single row or column, reversing direction whenever the next
 * cell would be a wall; a robot chaser ('H') instead steps one tile along a
 * shortest route toward the player computed by {@link Pathfinder}.
 *
 * The enemy type determines how it moves:
 *   'X' is a horizontal patroller: it moves along its row (column changes).
 *   'O' is a vertical patroller:   it moves along its column (row changes).
 *   'H' is a robot chaser:         it follows the player along a BFS route.
 *
 * An enemy is constructed from the position that {@link Board} reports after
 * it has replaced the 'X'/'O'/'H' marker with ordinary floor, so the board's
 * grid never contains an enemy character once the game is running. The enemy
 * keeps both its current and starting positions so {@link GameState} can
 * return it (and the player) to a known state on a collision.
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

    // The enemy's orientation marker ('X', 'O', or 'H')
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

    /**
     * Creates an enemy of the given type at the given starting position.
     * A horizontal ('X') enemy travels along its row and a vertical ('O')
     * enemy along its column, each beginning in the positive direction along
     * its axis. A robot ('H') has no patrol axis: it starts with a zero
     * direction and re-paths toward the player on every moveTowards call.
     *
     * @param row  the starting row index
     * @param col  the starting column index
     * @param type {@link #HORIZONTAL} ('X'), {@link #VERTICAL} ('O'), or
     *             {@link #ROBOT} ('H')
     * @throws IllegalArgumentException if type is not one of 'X', 'O', or 'H'
     */
    public Enemy(int row, int col, char type) {
        if (type != HORIZONTAL && type != VERTICAL && type != ROBOT) {
            throw new IllegalArgumentException(
                "Enemy type must be 'X', 'O', or 'H', got: " + type);
        }
        this.type = type;
        this.row = row;
        this.col = col;
        this.startRow = row;
        this.startCol = col;
        if (type == HORIZONTAL) {
            this.dRow = 0;
            this.dCol = 1;
        } else if (type == VERTICAL) {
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
        } else {
            // Robot: no patrol direction to restore, it will re-path on its
            // next moveTowards() call.
            this.dRow = 0;
            this.dCol = 0;
        }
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
     * Returns the enemy's type marker.
     *
     * @return 'X' for horizontal, 'O' for vertical, or 'H' for robot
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
