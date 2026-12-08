/**
 * Levels class
 * Holds the static maze layouts used to construct a Board.
 * Each level is an array of equal-length strings where:
 *   '#' is a wall, '.' is a pellet, 'P' is the player start, ' ' is empty.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */
public class Levels {

    /**
     * The first maze layout.
     */
    public static final String[] LEVEL_1 = {
        "############",
        "#P.........#",
        "#.###..###O#",
        "#.#.X..K.#.#",
        "#...####...#",
        "#...####...#",
        "#.#.X....#.#",
        "#.###..###.#",
        "#..........E",
        "############"
    };
}
