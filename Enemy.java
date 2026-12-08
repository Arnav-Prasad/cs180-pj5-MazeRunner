/**
 * Enemy class
 * A patrolling enemy that moves one tile per tick along a single row or
 * column, reversing direction whenever the next cell would be a wall.
 *
 * The enemy type determines its orientation:
 *   'X' is a horizontal patroller: it moves along its row (column changes).
 *   'O' is a vertical patroller:   it moves along its column (row changes).
 *
 * An enemy is constructed from the position that {@link Board} reports after
 * it has replaced the 'X'/'O' marker with ordinary floor, so the board's grid
 * never contains an enemy character once the game is running. The enemy keeps
 * both its current and starting positions so {@link GameState} can return it
 * (and the player) to a known state on a collision.
 *
 * This class has no dependency on Swing; it operates purely on {@link Board}
 * data and advances exactly one tile per call to {@link #move(Board)}, which
 * the caller invokes once per 150&nbsp;ms tick.
 *
 * @author Arnav Prasad, lab sec 14
 * @version Dec 7, 2026
 */
public class Enemy {

    /** Character marking a horizontal patroller in the level layout. */
    public static final char HORIZONTAL = 'X';

    /** Character marking a vertical patroller in the level layout. */
    public static final char VERTICAL = 'O';

    // The enemy's orientation marker ('X' or 'O')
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
     * A horizontal ('X') enemy travels along its row; a vertical ('O') enemy
     * travels along its column. The enemy begins moving in the positive
     * direction along its axis.
     *
     * @param row  the starting row index
     * @param col  the starting column index
     * @param type {@link #HORIZONTAL} ('X') or {@link #VERTICAL} ('O')
     * @throws IllegalArgumentException if type is neither 'X' nor 'O'
     */
    public Enemy(int row, int col, char type) {
        if (type != HORIZONTAL && type != VERTICAL) {
            throw new IllegalArgumentException(
                "Enemy type must be 'X' or 'O', got: " + type);
        }
        this.type = type;
        this.row = row;
        this.col = col;
        this.startRow = row;
        this.startCol = col;
        if (type == HORIZONTAL) {
            this.dRow = 0;
            this.dCol = 1;
        } else {
            this.dRow = 1;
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
        } else {
            this.dRow = 1;
            this.dCol = 0;
        }
        // Restart the walk cycle so a respawned wolf begins on the first leg
        // frame, consistent with a freshly constructed enemy.
        this.legFrame = 0;
    }

    /**
     * Returns the enemy's type marker.
     *
     * @return 'X' for horizontal, 'O' for vertical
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
