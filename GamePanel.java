import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;

/**
 * GamePanel class
 * A class that extends JPanel and drives the whole game through a small
 * set of screens: TITLE, PLAYING, VICTORY, and GAME_OVER.
 *
 * The panel stores the current Board plus a mutable GameState holding the
 * player's position, and renders walls, pellets, enemies, and the player in
 * paintComponent while the PLAYING screen is active. A Swing Timer advances
 * the player one cell per tick based on the last key-driven direction, but
 * the tick only runs while the PLAYING screen is showing; the TITLE,
 * VICTORY, and GAME_OVER screens render full-screen layouts instead and
 * ignore movement keys.
 *
 * The screens use no JButton components (which would steal keyboard focus
 * from the panel): their buttons are painted as rounded rectangles in
 * paintComponent, and a MouseListener tests whether a click landed inside
 * the active button's Rectangle. Pressing R works on every screen: it
 * (re)starts Level 1 from the title/playing screens and returns to the title
 * from the end screens.
 *
 * @author Arnav Prasad, lab sec 14
 * @version Dec 8, 2026
 */

class GamePanel extends JPanel {

    /**
     * The high-level screens the panel can display. TITLE shows the game
     * name and a Start button, PLAYING runs the game loop, and VICTORY and
     * GAME_OVER show a full-screen end layout with the final score and a
     * Back to Title button.
     */
    private enum Screen {
        /** The startup screen with the Start Level 1 button. */
        TITLE,
        /** The active maze/game loop. */
        PLAYING,
        /** Full-screen win layout shown when the player reaches the exit. */
        VICTORY,
        /** Full-screen lose layout shown when the lives run out. */
        GAME_OVER
    }

    // The size, in pixels, of a single board tile
    private static final int TILE_SIZE = 32;

    // The delay, in milliseconds, between automatic movement ticks
    private static final int MOVE_DELAY_MS = 150;

    // The height, in pixels, of the score HUD strip at the top of the panel
    private static final int HUD_HEIGHT = 40;

    // The width, in pixels, of the painted buttons on the non-playing screens
    private static final int BUTTON_WIDTH = 220;

    // The height, in pixels, of the painted buttons on the non-playing screens
    private static final int BUTTON_HEIGHT = 50;

    // The board to be drawn; replaced with a fresh board whenever a level is
    // started (LEVEL_1) or advanced to (LEVEL_2/LEVEL_3)
    private Board board;

    // The mutable player state: current position and facing direction
    private GameState gameState;

    // A single timer that advances the player one cell per tick while PLAYING
    private final Timer moveTimer;

    // The screen currently being displayed; the game starts on the title
    private Screen screen;

    // The 1-based number of the level currently being played
    private int currentLevel;

    // The rectangle of the clickable button for the active screen, recorded
    // during painting so the MouseListener can hit-test against it. Null
    // while PLAYING, where there is no button.
    private Rectangle activeButtonRect;

    // The horizontal direction the player sprite faces (true = left, false =
    // right). It mirrors the wolf's facingLeft flag. EAST and vertical movement
    // face right; WEST faces left. Vertical movement keeps the last horizontal
    // facing, defaulting to right (EAST) when there has not been one yet.
    private boolean playerFacingLeft;

    // The two-frame leg animation cycle (0 or 1) for the player's walk. It
    // advances only when the player actually changes cells (move returns true),
    // so the legs stay frozen while the player is idle or blocked.
    private int playerLegFrame;

    // The two-frame eye cycle (0 or 1) for the player: 0 = open, 1 = closed.
    // Like the legs it advances only on a successful move, producing a blink
    // synchronized with the walk.
    private int playerEyeFrame;

    public GamePanel(Board board) {
        this.board = board;
        // Seed the player's live position from the board's start marker
        int[] start = board.getPlayerStart();
        this.gameState = new GameState(start[0], start[1]);
        this.screen = Screen.TITLE;
        setFocusable(true);

        // Size the panel to exactly fit the board's grid plus the HUD strip
        setPreferredSize(new Dimension(
            TILE_SIZE * board.getColumns(),
            TILE_SIZE * board.getRows() + HUD_HEIGHT));

        // Single timer: on each tick, move one step and redraw, but only
        // while the PLAYING screen is showing.
        this.moveTimer = new Timer(MOVE_DELAY_MS, e -> {
            if (screen == Screen.PLAYING) {
                advanceTick();
            }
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

        // Mouse handling for the painted buttons. No JButton components are
        // used anywhere so the panel never loses keyboard focus; clicks are
        // hit-tested against the active button's rectangle instead.
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                handleClick(e.getPoint());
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
     * Handles a key press. R works on every screen: it returns to the title
     * screen from the end screens, and (re)starts Level 1 otherwise. Movement
     * keys are ignored unless the PLAYING screen is showing; there, if the
     * key maps to a movement direction that is not already active, set it,
     * take one immediate step, and restart the timer so a held key does not
     * double-step. Auto-repeat presses of the already-active direction are
     * ignored.
     */
    private void handleKeyPress(int keyCode) {
        if (keyCode == KeyEvent.VK_R) {
            if (screen == Screen.VICTORY || screen == Screen.GAME_OVER) {
                backToTitle();
            } else {
                startGame();
            }
            return;
        }
        if (screen != Screen.PLAYING) {
            return;
        }
        // N skips the current level without reaching the exit. On the final
        // level it shows the victory screen; otherwise it advances one level.
        if (keyCode == KeyEvent.VK_N) {
            skipCurrentLevel();
            return;
        }
        GameState.Direction dir = directionFor(keyCode);
        if (dir == GameState.Direction.NONE) {
            return;
        }
        // Ignore repeated events for the direction already being held
        if (gameState.getDirection() == dir) {
            return;
        }
        gameState.setDirection(dir);
        advanceTick();
        moveTimer.restart();
    }

    /*
     * Handles a key release. Only clear the direction back to NONE when the
     * released key is the one currently driving movement, so releasing an
     * older key while holding a newer direction does not stop the player.
     * Releases are ignored on every screen except PLAYING.
     */
    private void handleKeyRelease(int keyCode) {
        if (screen != Screen.PLAYING) {
            return;
        }
        GameState.Direction dir = directionFor(keyCode);
        if (gameState.getDirection() == dir) {
            gameState.setDirection(GameState.Direction.NONE);
        }
    }

    /*
     * Handles a mouse click. If the click landed inside the active screen's
     * painted button, activate that button: Start Level 1 begins the game,
     * and Back to Title returns to the title screen. Either action re-claims
     * keyboard focus for the panel.
     */
    private void handleClick(Point p) {
        if (activeButtonRect == null || !activeButtonRect.contains(p)) {
            return;
        }
        if (screen == Screen.TITLE) {
            startGame();
        } else if (screen == Screen.VICTORY || screen == Screen.GAME_OVER) {
            backToTitle();
        }
    }

    /*
     * Starts (or restarts) Level 1 from scratch: a new GameState (a fresh
     * score and lives), the LEVEL_1 board loaded through
     * {@link GameState#loadNextLevel(Board, int)}, the PLAYING screen, a
     * fresh timer cycle, and keyboard focus back on the panel.
     */
    private void startGame() {
        this.board = new Board(Levels.LEVEL_1);
        int[] start = board.getPlayerStart();
        this.gameState = new GameState(start[0], start[1]);
        this.currentLevel = 1;
        // Re-seed the per-level state (start position, key, enemies, flags,
        // and the level-1 wolf move interval) through the load method.
        this.gameState.loadNextLevel(board, currentLevel);
        resetPlayerSprite();
        this.screen = Screen.PLAYING;
        this.activeButtonRect = null;
        moveTimer.restart();
        requestFocusInWindow();
        repaint();
    }

    /*
     * Loads and begins the level numbered newLevel: builds the matching board,
     * resets the player's start position, key, enemies, and the level-complete
     * flag via GameState.loadNextLevel while preserving score and lives, then
     * shows the PLAYING screen with a fresh timer cycle.
     */
    private void advanceToLevel(int newLevel) {
        String[] layout;
        if (newLevel == 2) {
            layout = Levels.LEVEL_2;
        } else if (newLevel == 3) {
            layout = Levels.LEVEL_3;
        } else {
            layout = Levels.LEVEL_1;
        }
        this.board = new Board(layout);
        this.currentLevel = newLevel;
        this.gameState.loadNextLevel(board, newLevel);
        resetPlayerSprite();
        this.screen = Screen.PLAYING;
        this.activeButtonRect = null;
        moveTimer.restart();
        requestFocusInWindow();
        repaint();
    }

    /*
     * Skips the current level (the N keybind) without standing on its exit.
     * On the final level this shows the victory screen; on earlier levels it
     * advances to the next level, keeping the score and lives.
     */
    private void skipCurrentLevel() {
        if (currentLevel >= 3) {
            screen = Screen.VICTORY;
            activeButtonRect = null;
            requestFocusInWindow();
            repaint();
        } else {
            advanceToLevel(currentLevel + 1);
        }
    }

    /*
     * Returns to the title screen and re-claims keyboard focus so the panel
     * is ready when the next game starts.
     */
    private void backToTitle() {
        this.screen = Screen.TITLE;
        this.activeButtonRect = null;
        requestFocusInWindow();
        repaint();
    }

    /*
     * Restores the player sprite's animation and facing to a fresh state:
     * facing right (EAST), the first leg frame, and open eyes. Called whenever
     * a level starts or advances so the new level's player begins cleanly.
     */
    private void resetPlayerSprite() {
        this.playerFacingLeft = false;
        this.playerLegFrame = 0;
        this.playerEyeFrame = 0;
    }

    /*
     * Updates the player's facing and walk/blink animation after a tick.
     *
     * Facing: WEST turns the sprite left and EAST turns it right. NORTH and
     * SOUTH do not change facing, so the sprite keeps its last horizontal
     * facing and defaults to EAST (right) when none has been set yet.
     *
     * Animation: only when the player actually changed cells (moved is true,
     * i.e. {@link GameState#move(Board)} returned true) do the legs swap
     * frames and the eyes toggle between open and closed, exactly as the
     * wolves advance their leg cycle only on a real step. Idle or blocked
     * ticks leave both frames frozen.
     */
    private void updatePlayerAnimation(boolean moved) {
        GameState.Direction dir = gameState.getDirection();
        if (dir == GameState.Direction.WEST) {
            playerFacingLeft = true;
        } else if (dir == GameState.Direction.EAST) {
            playerFacingLeft = false;
        }
        if (moved) {
            playerLegFrame = 1 - playerLegFrame;
            playerEyeFrame = 1 - playerEyeFrame;
        }
    }

    /*
     * Advances the game by one tick and repaints, then checks for the
     * screen transitions: reaching the open exit on the final level shows
     * the victory screen, completing an earlier level advances to the next
     * level, and running out of lives shows the game-over screen.
     */
    private void advanceTick() {
        boolean moved = gameState.move(board);
        updatePlayerAnimation(moved);
        if (gameState.isVictory()) {
            screen = Screen.VICTORY;
        } else if (gameState.isLevelComplete()) {
            // Reaching the exit on a non-final level continues the game.
            advanceToLevel(currentLevel + 1);
            return;
        } else if (gameState.getLives() <= 0) {
            screen = Screen.GAME_OVER;
        }
        repaint();
    }

    // Method that draws the active screen every time repaint is called
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(
            RenderingHints.KEY_ANTIALIASING,
            RenderingHints.VALUE_ANTIALIAS_ON);

        switch (screen) {
            case TITLE:
                paintTitle(g2d);
                break;
            case PLAYING:
                paintPlaying(g2d);
                break;
            case VICTORY:
                paintEndScreen(g2d, "YOU WIN", new Color(80, 220, 120));
                break;
            case GAME_OVER:
                paintEndScreen(g2d, "GAME OVER", Color.RED);
                break;
            default:
                break;
        }
    }

    /*
     * Paints the title screen: a dark background, the game name at the top,
     * the goal and controls lines, and a centered clickable
     * "Start Level 1" button.
     */
    private void paintTitle(Graphics2D g2d) {
        int w = getWidth();
        int h = getHeight();
        // Dark background covering the whole panel
        g2d.setColor(new Color(20, 20, 30));
        g2d.fillRect(0, 0, w, h);

        // Game name near the top
        g2d.setColor(Color.WHITE);
        g2d.setFont(new Font("SansSerif", Font.BOLD, 44));
        drawCenteredString(g2d, "MazeRunner", w / 2, h / 4);

        // Goal line under the name
        g2d.setFont(new Font("SansSerif", Font.PLAIN, 15));
        drawCenteredString(g2d,
            "Grab the key, unlock the exit, avoid the enemies",
            w / 2, h / 4 + 36);

        // Controls line: R works on every screen
        g2d.setColor(new Color(200, 200, 200));
        drawCenteredString(g2d,
            "Move: Arrow Keys or WASD | Restart: R | Skip Level: N",
            w / 2, h / 4 + 64);

        // Centered clickable Start button
        Rectangle button = new Rectangle(
            (w - BUTTON_WIDTH) / 2, h / 2 + 10,
            BUTTON_WIDTH, BUTTON_HEIGHT);
        drawButton(g2d, button, "Start Level 1");
        activeButtonRect = button;
    }

    /*
     * Paints the end screens (victory and game over share this layout): a
     * full-screen dark background, the large centered message, the final
     * score underneath, and a clickable "Back to Title" button.
     */
    private void paintEndScreen(Graphics2D g2d, String message,
                                Color messageColor) {
        int w = getWidth();
        int h = getHeight();
        // Dark background covering the whole panel
        g2d.setColor(new Color(20, 20, 30));
        g2d.fillRect(0, 0, w, h);

        // Large centered message in the middle of the screen
        g2d.setColor(messageColor);
        g2d.setFont(new Font("SansSerif", Font.BOLD, 48));
        drawCenteredString(g2d, message, w / 2, h / 2 - 20);

        // Final score under the message
        g2d.setColor(Color.WHITE);
        g2d.setFont(new Font("SansSerif", Font.BOLD, 22));
        drawCenteredString(g2d,
            "Final Score: " + gameState.getScore(), w / 2, h / 2 + 24);

        // Centered clickable Back to Title button
        Rectangle button = new Rectangle(
            (w - BUTTON_WIDTH) / 2, h / 2 + 64,
            BUTTON_WIDTH, BUTTON_HEIGHT);
        drawButton(g2d, button, "Back to Title");
        activeButtonRect = button;
    }

    /*
     * Paints the PLAYING screen: the maze grid and HUD status bar. Ends if
     * victory or game over has been reached; the screen switch itself
     * happens in advanceTick.
     */
    private void paintPlaying(Graphics2D g2d) {
        activeButtonRect = null;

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

        // The player character at its current position, facing the direction of
        // its last horizontal movement. The leg frame drives the two-frame walk
        // animation and the eye frame toggles open/closed, both frozen while the
        // player is idle or blocked.
        int playerX = gameState.getPlayerCol() * TILE_SIZE;
        int playerY = gameState.getPlayerRow() * TILE_SIZE + HUD_HEIGHT;
        drawPlayer(g2d, playerX, playerY, playerFacingLeft,
            playerLegFrame, playerEyeFrame);

        // Draw every patrolling enemy. Horizontal ('X') and vertical ('O')
        // wolves face the direction they are moving (dCol: -1 left, +1 right)
        // and use the two-frame walk cycle. 'H' robots are the BFS chaser:
        // they always face forward and use drawRobot, whose legs step and whose
        // body lights alternate on the same cell-by-cell leg frame. 'C'/'D'
        // chargers are the reddish-brown bull: they use drawCharger, which
        // mirrors the bull on its axis by facing direction, animates its legs
        // on the same cell-by-cell leg frame, and reddens its eyes while
        // actively charging.
        for (Enemy enemy : gameState.getEnemies()) {
            int ex = enemy.getCol() * TILE_SIZE;
            int ey = enemy.getRow() * TILE_SIZE + HUD_HEIGHT;
            if (enemy.isCharger()) {
                drawCharger(g2d, ex, ey, enemy.getFacing(),
                    enemy.isCharging(), enemy.getLegFrame());
            } else if (enemy.getType() == Enemy.ROBOT) {
                drawRobot(g2d, ex, ey, enemy.getLegFrame());
            } else {
                boolean facingLeft = enemy.getType() == Enemy.HORIZONTAL
                    && enemy.getDirCol() < 0;
                drawWolf(g2d, ex, ey, facingLeft, enemy.getLegFrame());
            }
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
        String scoreText = "Score: " + gameState.getScore();
        int scoreX = livesTextX + fm.stringWidth(livesText) + 24;
        g2d.drawString(scoreText, scoreX, textBaseline);

        // Level sits to the right of the score, using its string width.
        String levelText = "Level " + currentLevel;
        int levelX = scoreX + fm.stringWidth(scoreText) + 24;
        g2d.drawString(levelText, levelX, textBaseline);
    }

    /*
     * Draws a string horizontally centered about centerX, using its
     * baseline at baselineY, with the current font.
     */
    private void drawCenteredString(Graphics2D g2d, String text,
                                    int centerX, int baselineY) {
        FontMetrics fm = g2d.getFontMetrics();
        g2d.drawString(text, centerX - fm.stringWidth(text) / 2, baselineY);
    }

    /*
     * Draws a painted button: a blue rounded rectangle with a white border
     * and the label centered inside it. Buttons are drawn directly instead
     * of using JButton components so the panel keeps keyboard focus; the
     * caller records the rectangle for mouse hit-testing.
     */
    private void drawButton(Graphics2D g2d, Rectangle rect, String label) {
        g2d.setColor(new Color(70, 130, 220));
        g2d.fillRoundRect(rect.x, rect.y, rect.width, rect.height, 12, 12);
        g2d.setColor(Color.WHITE);
        g2d.drawRoundRect(rect.x, rect.y, rect.width, rect.height, 12, 12);

        g2d.setFont(new Font("SansSerif", Font.BOLD, 20));
        FontMetrics fm = g2d.getFontMetrics();
        int textX = rect.x + (rect.width - fm.stringWidth(label)) / 2;
        int textY = rect.y
            + (rect.height - fm.getHeight()) / 2 + fm.getAscent();
        g2d.drawString(label, textX, textY);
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
     * Draws the player character inside the tile whose top-left corner is
     * (x, y). The figure is always composed facing RIGHT (the exposed pec and
     * the front arm on the right side); when facingLeft is true the whole
     * drawing is mirrored horizontally about the tile's center so it faces
     * left, mirroring the approach used by {@link #drawWolf}.
     *
     * The character is a robed figure: a circular tan face topped with small
     * brown hair and two black eyes (no mouth, eyebrows, or ears), a light-brown
     * robe over a rectangular torso, and bare tan arms and legs. The robe slips
     * off the front pec (drawn as an exposed tan patch) while covering the rest
     * of the torso, and its hem sits just above the knees so the lower legs show.
     * A couple of black spots are scattered over the robe. legFrame (0 or 1)
     * selects one of two leg poses for the walk cycle, and eyeFrame (0 or 1)
     * opens or closes the eyes so a blink is synchronized with each step.
     */
    private void drawPlayer(Graphics2D g2d, int x, int y,
                            boolean facingLeft, int legFrame, int eyeFrame) {
        // Mirror about the tile center for a left-facing player; restore after.
        AffineTransform original = g2d.getTransform();
        if (facingLeft) {
            double cx = x + TILE_SIZE / 2.0;
            g2d.translate(cx, 0);
            g2d.scale(-1, 1);
            g2d.translate(-cx, 0);
        }

        Color skin = new Color(243, 222, 184);   // light tan
        Color robe = new Color(176, 141, 87);     // light brown
        Color hair = new Color(92, 64, 35);       // small brown hair

        // Legs: small tan rectangles below the robe hem (above the knees). The
        // two legs slide in opposite directions each frame to animate the walk.
        int shift = (legFrame == 0) ? -2 : 2;
        int legW = 4;
        int legH = 7;
        int legTop = y + 25;
        g2d.setColor(skin);
        g2d.fillRect(x + 11 + shift, legTop, legW, legH);
        g2d.fillRect(x + 18 - shift, legTop, legW, legH);

        // Body/robe: a light-brown rectangle over the torso, its hem reaching
        // just above the knees.
        g2d.setColor(robe);
        g2d.fillRect(x + 9, y + 14, 14, 13);

        // Exposed pec: the robe is slipped off the front shoulder, so paint a
        // small tan patch over the robe there (the rest stays covered).
        g2d.setColor(skin);
        g2d.fillOval(x + 17, y + 13, 7, 7);

        // Robe spots: a couple of black dots distributed over the fabric.
        g2d.setColor(Color.BLACK);
        g2d.fillOval(x + 12, y + 18, 2, 2);
        g2d.fillOval(x + 15, y + 23, 2, 2);
        g2d.fillOval(x + 11, y + 24, 2, 2);

        // Arms: small bare tan rectangles along each side of the torso (no
        // clothing over the robe).
        g2d.setColor(skin);
        g2d.fillRect(x + 6, y + 16, 3, 8);
        g2d.fillRect(x + 23, y + 16, 3, 8);

        // Head: a circular tan face at the top.
        g2d.setColor(skin);
        g2d.fillOval(x + 9, y + 2, 14, 14);

        // Hair: a small brown cap with a flat top edge across the crown of the
        // head (slightly rounded corners rather than a dome).
        g2d.setColor(hair);
        g2d.fillRoundRect(x + 9, y + 1, 14, 7, 6, 6);

        // Eyes: two black dots near the front (right) of the face when open
        // (eyeFrame 0). On a blink (eyeFrame 1) they disappear entirely.
        if (eyeFrame == 0) {
            g2d.setColor(Color.BLACK);
            g2d.fillOval(x + 17, y + 8, 2, 2);
            g2d.fillOval(x + 20, y + 8, 2, 2);
        }

        if (facingLeft) {
            g2d.setTransform(original);
        }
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
     * Draws a charger ('C'/'D') inside the tile whose top-left corner is
     * (x, y): a darkish reddish-brown bull with an oval body and an oval
     * head, triangular gray horns, two eyes, four rectangular brown legs with
     * gray hooves, and a brown tail tipped with a gray tuft. The figure is
     * always composed facing RIGHT (head and horns on the right, tail on the
     * left), and the whole drawing is mirrored horizontally about the tile's
     * center when it must face the other way, exactly as {@link #drawWolf}
     * does.
     *
     * direction drives the mirroring along the charger's own axis: a
     * horizontal 'C' charger flips between facing right (EAST) and facing left
     * (WEST), while a vertical 'D' charger flips between facing right (NORTH)
     * and facing left (SOUTH); WEST and SOUTH therefore mirror the bull, and
     * any other value (EAST, NORTH, or NONE) keeps it facing right.
     *
     * charging tints the two eyes red (instead of black) while the charger is
     * actively in its charge/return cycle. legFrame (0 or 1) selects one of
     * two leg poses so the legs walk, advancing on every cell the charger
     * changes just like the player, wolves, and robot.
     *
     * Finally, a red facing arrow is drawn over the charger (see
     * {@link #drawDirectionArrow}) pointing along its true {@code direction}.
     * This disambiguates vertical 'D' chargers, whose body only mirrors
     * horizontally and so would otherwise look like they face EAST/WEST even
     * while they move NORTH/SOUTH: NORTH/SOUTH/EAST/WEST now each show a
     * matching up/down/right/left arrow.
     */
    private void drawCharger(Graphics2D g2d, int x, int y,
                             GameState.Direction direction,
                             boolean charging, int legFrame) {
        // A horizontal 'C' charger faces left when heading WEST and a vertical
        // 'D' charger faces left when heading SOUTH; mirror in those cases.
        boolean facingLeft = direction == GameState.Direction.WEST
            || direction == GameState.Direction.SOUTH;

        // Mirror about the tile center for a left-facing charger; restore after.
        AffineTransform original = g2d.getTransform();
        if (facingLeft) {
            double cx = x + TILE_SIZE / 2.0;
            g2d.translate(cx, 0);
            g2d.scale(-1, 1);
            g2d.translate(-cx, 0);
        }

        Color brown = new Color(121, 58, 41);   // darkish reddish brown
        Color gray = Color.GRAY;                 // horns, hooves, tail tuft

        // Tail: a curvy brown strand arcing out of the body's back (left) end.
        // It is drawn as a thick round-capped quad curve whose base starts
        // inside the body oval, so it joins the behind cleanly with no gap,
        // then sweeps down and out before ending in a gray tuft.
        Stroke oldTailStroke = g2d.getStroke();
        g2d.setColor(brown);
        g2d.setStroke(new BasicStroke(3.0f,
            BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2d.draw(new java.awt.geom.QuadCurve2D.Float(
            x + 9, y + 13, x - 1, y + 17, x + 2, y + 24));
        g2d.setStroke(oldTailStroke);
        // Gray tuft at the tail's end
        g2d.setColor(gray);
        g2d.fillOval(x - 1, y + 22, 5, 5);

        // Body: reddish-brown oval.
        g2d.setColor(brown);
        g2d.fillOval(x + 5, y + 11, 20, 13);

        // Legs: four short brown rectangles with gray hooves. The front pair
        // and back pair slide in opposite directions each frame for a walk
        // cycle, mirroring drawWolf's leg animation.
        int shift = (legFrame == 0) ? -2 : 2;
        int legW = 3;
        int legH = 8;
        int legTop = y + 22;
        int hoofH = 2;
        int hoofTop = legTop + legH - hoofH;
        g2d.setColor(brown);
        g2d.fillRect(x + 8 - shift, legTop, legW, legH);    // back-left leg
        g2d.fillRect(x + 12 - shift, legTop, legW, legH);   // back-right leg
        g2d.fillRect(x + 16 + shift, legTop, legW, legH);   // front-left leg
        g2d.fillRect(x + 20 + shift, legTop, legW, legH);   // front-right leg
        g2d.setColor(gray);
        g2d.fillRect(x + 8 - shift, hoofTop, legW, hoofH);
        g2d.fillRect(x + 12 - shift, hoofTop, legW, hoofH);
        g2d.fillRect(x + 16 + shift, hoofTop, legW, hoofH);
        g2d.fillRect(x + 20 + shift, hoofTop, legW, hoofH);

        // Head: reddish-brown oval at the front (right) end, raised above the
        // body like the wolf's head.
        g2d.setColor(brown);
        g2d.fillOval(x + 20, y + 6, 11, 11);

        // Horns: two triangular gray horns poking up from the top of the head.
        Polygon horn1 = new Polygon(
            new int[]{x + 21, x + 23, x + 24},
            new int[]{y + 8, y + 1, y + 8}, 3);
        Polygon horn2 = new Polygon(
            new int[]{x + 26, x + 28, x + 30},
            new int[]{y + 8, y + 1, y + 8}, 3);
        g2d.setColor(gray);
        g2d.fillPolygon(horn1);
        g2d.fillPolygon(horn2);

        // Eyes: two dots near the front of the head. Black while idle, red
        // while the charger is actively charging.
        g2d.setColor(charging ? Color.RED : Color.BLACK);
        g2d.fillOval(x + 23, y + 10, 2, 2);
        g2d.fillOval(x + 27, y + 10, 2, 2);

        if (facingLeft) {
            g2d.setTransform(original);
        }

        // Red facing arrow, drawn in screen space AFTER any body mirror has
        // been undone, so the arrow always points the charger's true direction
        // (NORTH up, SOUTH down, EAST right, WEST left). This is what makes a
        // vertical 'D' charger - whose body still mirrors horizontally on its
        // NORTH/SOUTH axis - tellable apart: its arrow points up or down
        // instead of reading as a left/right-facing animal.
        drawDirectionArrow(g2d, x, y, direction);
    }

    /*
     * Draws a small red arrow at the center of the tile whose top-left corner
     * is (x, y), pointing in the given facing direction: NORTH points up,
     * SOUTH down, EAST right, and WEST left. NONE (and any other value) draws
     * nothing. The arrow is intentionally drawn in plain screen coordinates,
     * independent of any Graphics2D mirror transform active when it is called,
     * so it reliably indicates the entity's true direction.
     */
    private void drawDirectionArrow(Graphics2D g2d, int x, int y,
                                    GameState.Direction direction) {
        if (direction == GameState.Direction.NONE) {
            return;
        }

        int cx = x + TILE_SIZE / 2;
        int cy = y + TILE_SIZE / 2;
        int half = 7;   // shaft half-length from the center
        int head = 5;   // arrowhead half-width and length
        Color oldColor = g2d.getColor();
        Stroke oldStroke = g2d.getStroke();
        g2d.setColor(Color.RED);
        g2d.setStroke(new BasicStroke(2.5f,
            BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        switch (direction) {
            case NORTH: {
                int tipY = cy - half;
                g2d.drawLine(cx, cy + half, cx, tipY);
                Polygon headPoly = new Polygon(
                    new int[]{cx - head, cx + head, cx},
                    new int[]{tipY + head, tipY + head, tipY - 1}, 3);
                g2d.fillPolygon(headPoly);
                break;
            }
            case SOUTH: {
                int tipY = cy + half;
                g2d.drawLine(cx, cy - half, cx, tipY);
                Polygon headPoly = new Polygon(
                    new int[]{cx - head, cx + head, cx},
                    new int[]{tipY - head, tipY - head, tipY + 1}, 3);
                g2d.fillPolygon(headPoly);
                break;
            }
            case WEST: {
                int tipX = cx - half;
                g2d.drawLine(cx + half, cy, tipX, cy);
                Polygon headPoly = new Polygon(
                    new int[]{tipX + head, tipX + head, tipX - 1},
                    new int[]{cy - head, cy + head, cy}, 3);
                g2d.fillPolygon(headPoly);
                break;
            }
            case EAST: {
                int tipX = cx + half;
                g2d.drawLine(cx - half, cy, tipX, cy);
                Polygon headPoly = new Polygon(
                    new int[]{tipX - head, tipX - head, tipX + 1},
                    new int[]{cy - head, cy + head, cy}, 3);
                g2d.fillPolygon(headPoly);
                break;
            }
            default:
                break;
        }

        g2d.setStroke(oldStroke);
        g2d.setColor(oldColor);
    }

    /*
     * Draws the BFS robot centered in the tile whose top-left corner is
     * (x, y). It always faces forward (no mirroring). The figure has a square
     * head and square body, rectangular arms and legs, circular shoulder and
     * knee joints, a thin antenna topped by a circular light on the crown,
     * semicircular ears that barely peek from the sides of the head, two
     * circular black eyes, and a straight-line mouth. Three indicator lights
     * sit along the horizontal midline of the body. legFrame (0 or 1) advances
     * every time the robot changes a cell, so it both slides the legs into one
     * of two walking poses and alternates the lights: the cycle starts on the
     * middle light (frame 0), then the left and right together (frame 1), then
     * back to the middle for as long as the robot keeps moving. Lit lights are
     * light yellow; unlit lights are a dark gray. The whole figure is sized to
     * fit within a single TILE_SIZE tile.
     */
    private void drawRobot(Graphics2D g2d, int x, int y, int legFrame) {
        Color shell = new Color(238, 238, 238);   // very light gray, near-white
        Color joint = new Color(205, 205, 210);   // slightly darker joints
        Color edge = new Color(170, 170, 175);    // outline so squares read
        Color unlit = new Color(120, 120, 120);   // dark gray (off) light
        Color lit = new Color(255, 248, 150);     // light yellow (on) light
        Stroke old = g2d.getStroke();
        int centerX = x + TILE_SIZE / 2;

        // Antenna: a thin rod from the crown with a circular light at the top.
        g2d.setColor(shell);
        g2d.fillRect(centerX - 1, y + 4, 2, 4);
        g2d.setColor(lit);
        g2d.fillOval(centerX - 2, y + 1, 4, 4);

        // Ears: semicircles barely coming out of the sides of the head.
        g2d.setColor(shell);
        g2d.fillArc(x + 8, y + 8, 4, 6, 90, 180);   // left ear
        g2d.fillArc(x + 20, y + 8, 4, 6, -90, 180);  // right ear

        // Head: a square face.
        g2d.setColor(shell);
        g2d.fillRect(x + 10, y + 6, 12, 10);
        g2d.setColor(edge);
        g2d.drawRect(x + 10, y + 6, 12, 10);

        // Eyes: two circular black eyes.
        g2d.setColor(Color.BLACK);
        g2d.fillOval(x + 12, y + 9, 3, 3);
        g2d.fillOval(x + 17, y + 9, 3, 3);

        // Mouth: a single straight horizontal line.
        g2d.setStroke(new BasicStroke(1.2f));
        g2d.drawLine(x + 13, y + 13, x + 19, y + 13);
        g2d.setStroke(old);

        // Arms: rectangular, one on each side of the body.
        g2d.setColor(shell);
        g2d.fillRect(x + 6, y + 17, 4, 8);   // left arm
        g2d.fillRect(x + 22, y + 17, 4, 8);  // right arm

        // Shoulder joints: circles capping each arm where it meets the body.
        g2d.setColor(joint);
        g2d.fillOval(x + 7, y + 15, 4, 4);
        g2d.fillOval(x + 21, y + 15, 4, 4);

        // Body: a square torso.
        g2d.setColor(shell);
        g2d.fillRect(x + 10, y + 16, 12, 11);
        g2d.setColor(edge);
        g2d.drawRect(x + 10, y + 16, 12, 11);

        // Legs: rectangular, two poses that swap on each walked cell.
        int shift = (legFrame == 0) ? -2 : 2;
        g2d.setColor(shell);
        g2d.fillRect(x + 11 + shift, y + 27, 4, 5);   // left leg
        g2d.fillRect(x + 17 - shift, y + 27, 4, 5);   // right leg

        // Knee joints: circles near the top of each leg, moving with the legs.
        g2d.setColor(joint);
        g2d.fillOval(x + 11 + shift, y + 28, 4, 4);
        g2d.fillOval(x + 17 - shift, y + 28, 4, 4);

        // Body lights: three circles on the horizontal midline of the torso.
        // The middle is lit at frame 0, the left and right together at frame 1.
        int lightY = y + 20;
        Color left = (legFrame == 0) ? unlit : lit;
        Color mid = (legFrame == 0) ? lit : unlit;
        Color right = (legFrame == 0) ? unlit : lit;
        g2d.setColor(left);
        g2d.fillOval(x + 11, lightY, 3, 3);
        g2d.setColor(mid);
        g2d.fillOval(x + 14, lightY, 3, 3);
        g2d.setColor(right);
        g2d.fillOval(x + 18, lightY, 3, 3);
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
