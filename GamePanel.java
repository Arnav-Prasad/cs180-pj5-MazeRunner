import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.geom.AffineTransform;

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

    // The height, in pixels, of the score HUD strip at the top of the panel
    private static final int HUD_HEIGHT = 40;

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

        // Size the panel to exactly fit the board's grid plus the HUD strip
        setPreferredSize(new Dimension(
            TILE_SIZE * board.getColumns(),
            TILE_SIZE * board.getRows() + HUD_HEIGHT));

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

        // Draw walls, pellets, and special tiles for every cell. The whole
        // grid is shifted down by HUD_HEIGHT so the HUD strip stays visible.
        for (int row = 0; row < board.getRows(); row++) {
            for (int col = 0; col < board.getColumns(); col++) {
                int x = col * TILE_SIZE;
                int y = row * TILE_SIZE + HUD_HEIGHT;
                char cell = board.getCell(row, col);

                // Paint a light purple floor under every tile first, so
                // the background shows through on walkable cells (' ', '.',
                // 'K', and the cells where an 'X'/'O' wolf or the player is
                // drawn). Walls and doors below fill the whole cell and
                // overpaint this base, so they stay unchanged.
                g2d.setColor(new Color(180, 145, 200));
                g2d.fillRect(x, y, TILE_SIZE, TILE_SIZE);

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
                } else if (cell == 'K') {
                    // Gold key, centered in the tile
                    drawKey(g2d, x, y);
                } else if (cell == 'E') {
                    // Locked exit door with a gold padlock
                    drawLockedDoor(g2d, x, y);
                } else if (cell == 'e') {
                    // Unlocked exit door: open dark doorway, no padlock
                    drawUnlockedDoor(g2d, x, y);
                }
            }
        }

        // Light green circle for the player at its current position
        int playerX = gameState.getPlayerCol() * TILE_SIZE;
        int playerY = gameState.getPlayerRow() * TILE_SIZE + HUD_HEIGHT;
        int inset = TILE_SIZE / 8;
        g2d.setColor(new Color(144, 238, 144));
        g2d.fillOval(playerX + inset, playerY + inset,
            TILE_SIZE - 2 * inset, TILE_SIZE - 2 * inset);

        // Draw every patrolling enemy as a wolf. Horizontal ('X') wolves face
        // the direction they are moving (dCol: -1 left, +1 right); vertical
        // ('O') wolves always face right. The leg frame drives the two-frame
        // walk animation and is frozen while the enemy is paused.
        for (Enemy enemy : gameState.getEnemies()) {
            int ex = enemy.getCol() * TILE_SIZE;
            int ey = enemy.getRow() * TILE_SIZE + HUD_HEIGHT;
            boolean facingLeft = enemy.getType() == Enemy.HORIZONTAL
                && enemy.getDirCol() < 0;
            drawWolf(g2d, ex, ey, facingLeft, enemy.getLegFrame());
        }

        // HUD strip across the top of the panel showing the lives and score.
        // Its near-black background contrasts with the blue maze walls.
        g2d.setColor(new Color(20, 20, 30));
        g2d.fillRect(0, 0, getWidth(), HUD_HEIGHT);
        g2d.setFont(new Font("SansSerif", Font.BOLD, 18));
        int textBaseline = HUD_HEIGHT / 2 + 6;

        // Life count to the LEFT of the score: a red heart, then "Lives left: N".
        int heartSize = 16;
        int heartY = HUD_HEIGHT / 2 - heartSize / 2;
        drawHeart(g2d, 10, heartY, heartSize);
        String livesText = "Lives left: " + gameState.getLives();
        int livesTextX = 10 + heartSize + 6;
        g2d.setColor(Color.WHITE);
        g2d.drawString(livesText, livesTextX, textBaseline);

        // Score sits to the right of the life count, using its string width.
        FontMetrics fm = g2d.getFontMetrics();
        int scoreX = livesTextX + fm.stringWidth(livesText) + 24;
        g2d.drawString("Score: " + gameState.getScore(), scoreX, textBaseline);

        // Full-frame "Game Over" overlay while the game-over flag is set.
        if (gameState.isGameOver()) {
            drawGameOver(g2d);
        }
    }

    /*
     * Draws a red heart filling roughly the (size x size) box whose top-left
     * corner is (x, y): two overlapping circles form the lobes and a downward
     * triangle forms the point.
     */
    private void drawHeart(Graphics2D g2d, int x, int y, int size) {
        g2d.setColor(Color.RED);
        int half = size / 2;
        // Two round lobes across the top
        g2d.fillOval(x, y, half + 1, half + 1);
        g2d.fillOval(x + half - 1, y, half + 1, half + 1);
        // Triangular point at the bottom
        Polygon point = new Polygon(
            new int[]{x, x + size, x + size / 2},
            new int[]{y + half, y + half, y + size}, 3);
        g2d.fillPolygon(point);
    }

    /*
     * Draws a temporary full-frame "Game Over" message: a semi-transparent
     * dark wash covering the whole panel with large centered text.
     */
    private void drawGameOver(Graphics2D g2d) {
        int w = getWidth();
        int h = getHeight();
        // Translucent dark wash over the entire frame
        g2d.setColor(new Color(0, 0, 0, 180));
        g2d.fillRect(0, 0, w, h);

        g2d.setColor(Color.RED);
        g2d.setFont(new Font("SansSerif", Font.BOLD, 48));
        FontMetrics fm = g2d.getFontMetrics();
        String msg = "Game Over";
        int textX = (w - fm.stringWidth(msg)) / 2;
        int textY = (h - fm.getHeight()) / 2 + fm.getAscent();
        g2d.drawString(msg, textX, textY);
    }

    /*
     * Draws a wolf centered in the tile whose top-left corner is (x, y).
     * The wolf is always composed facing RIGHT (head and ears on the right,
     * tail on the left); when facingLeft is true the whole drawing is mirrored
     * horizontally about the tile's center so it faces left. legFrame (0 or 1)
     * selects one of two poses for the four legs, producing a walk cycle. The
     * frame only changes when the wolf moves cells, so it stays still while the
     * enemy is paused after a respawn.
     */
    private void drawWolf(Graphics2D g2d, int x, int y,
                          boolean facingLeft, int legFrame) {
        // Mirror about the tile center for a left-facing wolf; restore after.
        AffineTransform original = g2d.getTransform();
        if (facingLeft) {
            double cx = x + TILE_SIZE / 2.0;
            g2d.translate(cx, 0);
            g2d.scale(-1, 1);
            g2d.translate(-cx, 0);
        }

        Color gray = Color.GRAY;

        // Tail: gray blob at the back (left) end of the body
        g2d.setColor(gray);
        g2d.fillOval(x + 2, y + 13, 7, 5);

        // Body: gray oval
        g2d.setColor(gray);
        g2d.fillOval(x + 5, y + 11, 20, 12);

        // Four legs: short gray rectangles. The two front legs and two back
        // legs slide in opposite directions each frame to animate the walk.
        int shift = (legFrame == 0) ? -2 : 2;
        int legY = y + 21;
        int legW = 3;
        int legH = 7;
        g2d.setColor(gray);
        g2d.fillRect(x + 8 - shift, legY, legW, legH);
        g2d.fillRect(x + 12 - shift, legY, legW, legH);
        g2d.fillRect(x + 16 + shift, legY, legW, legH);
        g2d.fillRect(x + 20 + shift, legY, legW, legH);

        // Head: gray circle at the front (right) end, raised above the body
        g2d.setColor(gray);
        g2d.fillOval(x + 20, y + 5, 11, 11);

        // Ears: pink triangles with a gray frame, on top of the head
        Polygon ear1 = new Polygon(
            new int[]{x + 21, x + 23, x + 25},
            new int[]{y + 7, y + 2, y + 7}, 3);
        Polygon ear2 = new Polygon(
            new int[]{x + 25, x + 27, x + 29},
            new int[]{y + 7, y + 2, y + 7}, 3);
        g2d.setColor(Color.PINK);
        g2d.fillPolygon(ear1);
        g2d.fillPolygon(ear2);
        Stroke oldStroke = g2d.getStroke();
        g2d.setColor(gray);
        g2d.setStroke(new BasicStroke(1.2f));
        g2d.drawPolygon(ear1);
        g2d.drawPolygon(ear2);
        g2d.setStroke(oldStroke);

        // Eyes: pure black dots near the front of the head
        g2d.setColor(Color.BLACK);
        g2d.fillOval(x + 24, y + 9, 2, 2);
        g2d.fillOval(x + 27, y + 9, 2, 2);

        if (facingLeft) {
            g2d.setTransform(original);
        }
    }

    /*
     * Draws a gold key centered in the tile whose top-left corner is (x, y).
     * The key consists of a circular ring (the bow) at the top, a straight
     * rectangular shaft, and two small rectangular teeth extending from the
     * lower end of the shaft.
     */
    private void drawKey(Graphics2D g2d, int x, int y) {
        g2d.setColor(new Color(255, 215, 0));

        int centerX = x + TILE_SIZE / 2;
        int centerY = y + TILE_SIZE / 2;
        int ringSize = 9;
        int shaftWidth = 4;
        int shaftLength = 12;
        int toothW = 4;
        int toothH = 3;
        int topY = centerY - (ringSize + shaftLength) / 2;

        // Circular ring at one end of the key
        Stroke oldStroke = g2d.getStroke();
        g2d.setStroke(new BasicStroke(2.5f));
        g2d.drawOval(centerX - ringSize / 2, topY, ringSize, ringSize);
        g2d.setStroke(oldStroke);

        // Straight shaft extending from the ring
        int shaftX = centerX - shaftWidth / 2;
        int shaftY = topY + ringSize - 1;
        g2d.fillRect(shaftX, shaftY, shaftWidth, shaftLength);

        // Two teeth extending from the shaft's far end
        int toothX = shaftX + shaftWidth;
        int bottomToothY = shaftY + shaftLength - toothH;
        int upperToothY = bottomToothY - toothH - 2;
        g2d.fillRect(toothX, bottomToothY, toothW, toothH);
        g2d.fillRect(toothX, upperToothY, toothW, toothH);
    }

    /*
     * Draws a locked exit door filling the tile whose top-left corner is
     * (x, y): a solid brown door face inside a darker door frame, with a
     * gold padlock centered on the door face.
     */
    private void drawLockedDoor(Graphics2D g2d, int x, int y) {
        Color frameColor = new Color(70, 35, 10);
        Color doorColor = new Color(139, 69, 19);
        int frameThickness = 3;

        // Darker frame surrounding the solid brown door
        g2d.setColor(frameColor);
        g2d.fillRect(x, y, TILE_SIZE, TILE_SIZE);
        g2d.setColor(doorColor);
        g2d.fillRect(x + frameThickness, y + frameThickness,
            TILE_SIZE - 2 * frameThickness, TILE_SIZE - 2 * frameThickness);

        // Gold padlock centered on the door: shackle loop over a body
        g2d.setColor(new Color(255, 215, 0));
        int bodyW = 12;
        int bodyH = 9;
        int bodyX = x + (TILE_SIZE - bodyW) / 2;
        int bodyY = y + TILE_SIZE / 2 - 2;
        int shackleW = 7;
        int shackleH = 6;
        int shackleX = x + (TILE_SIZE - shackleW) / 2;
        int shackleY = bodyY - shackleH + 2;
        Stroke oldStroke = g2d.getStroke();
        g2d.setStroke(new BasicStroke(2.0f));
        g2d.drawArc(shackleX, shackleY, shackleW, shackleH, 0, 180);
        g2d.setStroke(oldStroke);
        g2d.fillRect(bodyX, bodyY, bodyW, bodyH);
    }

    /*
     * Draws an unlocked exit door filling the tile whose top-left corner is
     * (x, y): the same dark frame as the locked door, but with an open,
     * dark doorway interior and no padlock so it is clearly passable.
     */
    private void drawUnlockedDoor(Graphics2D g2d, int x, int y) {
        Color frameColor = new Color(70, 35, 10);
        int frameThickness = 3;

        // Same outer frame as the locked door
        g2d.setColor(frameColor);
        g2d.fillRect(x, y, TILE_SIZE, TILE_SIZE);
        // Open doorway: dark interior, no door face and no padlock
        g2d.setColor(new Color(12, 12, 18));
        g2d.fillRect(x + frameThickness, y + frameThickness,
            TILE_SIZE - 2 * frameThickness, TILE_SIZE - 2 * frameThickness);
    }

}
