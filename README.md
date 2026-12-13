# Maze Runner

A three-level, grid-based arcade maze game built in Java Swing. Navigate 15x21 mazes to collect pellets for points, grab the key, unlock the exit door, and escape three distinct enemy types.

## Setup

To play the game, run `java Main.java`
To run the 41 tests, run
```
javac -cp junit-platform-console-standalone-1.14.3.jar *.java
java -jar junit-platform-console-standalone-1.14.3.jar execute -cp . --scan-class-path
```

## Gameplay & Objective

Each level challenges you to clear the maze with **3 starting lives**:
1. **Collect Pellets:** Earn points as you navigate through the corridors.
2. **Grab the Key:** Unlocks the exit door.
3. **Reach the Exit:** Advances to the next stage (or triggers the Victory screen after Level 3).
4. **Survive Enemy Encounters:** Getting caught by any enemy costs 1 life and resets the player and enemies to their starting positions. Enemies are paused for about 1 second upon a collision. Losing all 3 lives ends the run.

### Controls

| Input | Action |
| :--- | :--- |
| **`W` / `Up Arrow`** | Move North |
| **`A` / `Left Arrow`** | Move West |
| **`S` / `Down Arrow`** | Move South |
| **`D` / `Right Arrow`** | Move East |
| **Release Keys** | Stop in place (useful for timing patroller cycles) |
| **`R`** | Reset game / Return to Title screen |
| **`N`** | Skip Level / Go to Victory Screen |
| **Mouse Click** | Click on-screen buttons (`Start`, `Back to Title`) |

## Levels & Enemies

All three stages run on normalized **15x21** grids with escalating mazes and enemy AI:

* **Patroller:** Moves back and forth along a horizontal/vertical corridor, reversing direction upon hitting a wall, advancing every game tick (`150 ms`).
* **Charger:** Stays in place, turning around every 3 seconds. Once a player is in its line of sight, it charges at the player, advancing 2 cells every game tick (`150 ms`). It returns to its original position once it no longer sees the player, advancing every game tick (`150 ms`).
* **BFS Hunter Robot:** Uses Breadth-First Search (`Pathfinder`) to compute the shortest route around walls toward the player's current cell, advancing every second game tick (`300 ms`).