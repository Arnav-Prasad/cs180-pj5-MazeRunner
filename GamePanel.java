import javax.swing.*;
import java.awt.*;

/**
 * GamePanel class
 * A class that extends JPanel and draws a Board maze.
 * The panel stores an immutable Board reference (no mutable player position)
 * and renders walls, pellets, and the player's starting position in paintComponent.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class GamePanel extends JPanel {

    // The size, in pixels, of a single board tile
    private static final int TILE_SIZE = 32;

    // The board to be drawn; Board is immutable, so no position state lives here
    private final Board board;

    public GamePanel(Board board) {
        this.board = board;
        setFocusable(true);
        setBackground(Color.GRAY);

        // Size the panel to exactly fit the board's grid
        setPreferredSize(new Dimension(
            TILE_SIZE * board.getColumns(),
            TILE_SIZE * board.getRows()));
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

        // Light green circle for the player at its starting position
        int[] start = board.getPlayerStart();
        int playerX = start[1] * TILE_SIZE;
        int playerY = start[0] * TILE_SIZE;
        int inset = TILE_SIZE / 8;
        g2d.setColor(new Color(144, 238, 144));
        g2d.fillOval(playerX + inset, playerY + inset,
            TILE_SIZE - 2 * inset, TILE_SIZE - 2 * inset);
    }

}
