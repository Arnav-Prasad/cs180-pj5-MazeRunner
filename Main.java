import javax.swing.*;

/**
 * Main class
 * Launches the game by invoking the Swing event thread
 * Initializes the Board and GamePanel objects inside a JFrame
 *
 * @author Arnav Prasad, lab sec 14
 * @version Dec 10, 2026
 */

public class Main {

    // Main method for the program
    public static void main(String[] args) {
        // Run the GUI
        createGUI();
    }

    /*
     * Declares the invokeLater()
     * Sets up the JFrame and GamePanel, backed by a Board built from LEVEL_1
     */
    private static void createGUI() {
        SwingUtilities.invokeLater(() -> {
            // Initialize JFrame
            JFrame frame = new JFrame("MazeRunner");

            // Initialize the board and a GamePanel that draws it
            Board board = new Board(Levels.LEVEL_1);
            GamePanel panel = new GamePanel(board);

            // Set up the frame parameters and make visible
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.add(panel);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}

