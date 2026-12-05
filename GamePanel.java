import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;

/**
 * GamePanel class
 * A class that extends JPanel and draws a Board maze.
 * The panel stores an immutable Board reference plus a mutable GameState
 * holding the player's current position, and renders walls, pellets, and
 * the player's current position in paintComponent. A Swing Timer advances
 * the player one cell per tick based on the last key-driven direction.
 *
 * @author Arnav Prasad, lab sec 14
 * @version Dec 5, 2026
 */

class GamePanel extends JPanel {

    // The size, in pixels, of a single board tile
    private static final int TILE_SIZE = 32;

    // The delay, in milliseconds, between automatic movement ticks
    private static final int MOVE_DELAY_MS = 150;

    // The board to be drawn; Board is immutable, so no position state lives here
    private final Board board;

    // The mutable player state: current position and facing direction
    private final GameState gameState;

    // A single timer that advances the player one cell per tick
    private final Timer moveTimer;

    public GamePanel(Board board) {
        this.board = board;
        // Seed the player's live position from the board's start marker
        int[] start = board.getPlayerStart();
        this.gameState = new GameState(start[0], start[1]);
        setFocusable(true);
        setBackground(Color.GRAY);

        // Size the panel to exactly fit the board's grid
        setPreferredSize(new Dimension(
            TILE_SIZE * board.getColumns(),
            TILE_SIZE * board.getRows()));

        // Single timer: on each tick, move one step and redraw
        this.moveTimer = new Timer(MOVE_DELAY_MS, e -> {
            gameState.move(board);
            repaint();
        });
        moveTimer.start();

        // Keyboard handling for discrete press (move + restart) and
        // release (clear stale direction) events
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                handleKeyPress(e.getKeyCode());
            }

            @Override
            public void keyReleased(KeyEvent e) {
                handleKeyRelease(e.getKeyCode());
            }
        });
    }

    /*
     * Maps a key code to the direction it represents.
     * W/UP -> NORTH, A/LEFT -> WEST, S/DOWN -> SOUTH, D/RIGHT -> EAST.
     * Any other key maps to Direction.NONE.
     */
    private GameState.Direction directionFor(int keyCode) {
        switch (keyCode) {
            case KeyEvent.VK_W:
            case KeyEvent.VK_UP:
                return GameState.Direction.NORTH;
            case KeyEvent.VK_A:
            case KeyEvent.VK_LEFT:
                return GameState.Direction.WEST;
            case KeyEvent.VK_S:
            case KeyEvent.VK_DOWN:
                return GameState.Direction.SOUTH;
            case KeyEvent.VK_D:
            case KeyEvent.VK_RIGHT:
                return GameState.Direction.EAST;
            default:
                return GameState.Direction.NONE;
        }
    }

    /*
     * Handles a key press. If the key maps to a movement direction and that
     * direction is not already active, set it, take one immediate step,
     * repaint, and restart the timer so a held key does not double-step.
     * Auto-repeat presses of the already-active direction are ignored.
     */
    private void handleKeyPress(int keyCode) {
        GameState.Direction dir = directionFor(keyCode);
        if (dir == GameState.Direction.NONE) {
            return;
        }
        // Ignore repeated events for the direction already being held
        if (gameState.getDirection() == dir) {
            return;
        }
        gameState.setDirection(dir);
        gameState.move(board);
        repaint();
        moveTimer.restart();
    }

    /*
     * Handles a key release. Only clear the direction back to NONE when the
     * released key is the one currently driving movement, so releasing an
     * older key while holding a newer direction does not stop the player.
     */
    private void handleKeyRelease(int keyCode) {
        GameState.Direction dir = directionFor(keyCode);
        if (gameState.getDirection() == dir) {
            gameState.setDirection(GameState.Direction.NONE);
        }
    }

    // Method that draws the board every time repaint is called
    protected void paintComponent(Graphics g) {
        // This super call is required! It fills the gray background.
        super.paintComponent(g);

        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(
            RenderingHints.KEY_ANTIALIASING,
            RenderingHints.VALUE_ANTIALIAS_ON);

        // Draw walls and pellets for every cell
        for (int row = 0; row < board.getRows(); row++) {
            for (int col = 0; col < board.getColumns(); col++) {
                int x = col * TILE_SIZE;
                int y = row * TILE_SIZE;
                char cell = board.getCell(row, col);

                if (cell == '#') {
                    // Medium blue rectangle for a wall
                    g2d.setColor(new Color(0, 0, 205));
                    g2d.fillRect(x, y, TILE_SIZE, TILE_SIZE);
                } else if (cell == '.') {
                    // Small yellow dot for a pellet, centered in the tile
                    int dotSize = TILE_SIZE / 6;
                    int dotOffset = (TILE_SIZE - dotSize) / 2;
                    g2d.setColor(Color.YELLOW);
                    g2d.fillOval(x + dotOffset, y + dotOffset, dotSize, dotSize);
                }
            }
        }

        // Light green circle for the player at its current position
        int playerX = gameState.getPlayerCol() * TILE_SIZE;
        int playerY = gameState.getPlayerRow() * TILE_SIZE;
        int inset = TILE_SIZE / 8;
        g2d.setColor(new Color(144, 238, 144));
        g2d.fillOval(playerX + inset, playerY + inset,
            TILE_SIZE - 2 * inset, TILE_SIZE - 2 * inset);
    }

}
