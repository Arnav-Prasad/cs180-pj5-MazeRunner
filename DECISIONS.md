# MazeRunner: Decision Log

**Name:** Arnav Prasad

**Twist:** A hunter will have BFS tracking on the player, meaning it follows the shortest path to the player.

Patrollers follow a fixed path, meaning players can avoid them on that path via timing. Hunters of this twist, however, track the player down and follow them, meaning the player must always be moving. These hunters will not get stuck behind walls. Some tests  include checking if the path it finds is the shortest one, it goes around walls instead of through them, and situations where there is no path to the player. Two steps to build this twist may be writing the BFS search algorithm and connecting it to the hunter in the game loop.

## Decomposition

| # | Step | Oracle |
|---|------|--------|
| 1 | 2D grid representation and player on board | eyes |
| 2 | 150 ms loop and arrow-key movement | eyes |
| 3 | Wall boundary collisions | test + run |
| 4 | Maze objects: pellets (+10 score), key, locked exit door | test + run |
| 5 | Patroller enemy (fixed path), enemy collision, life loss/respawn, and Game Over | test + eyes |
| 6 | Title screen, status bar, Victory/Game Over screens, restart | test + eyes |
| 7 | Levels 2 & 3 with distinct layouts, faster enemy ticks | test + run |
| 8 | Enemy animations and colors, player animations | eyes |
| 9 | Twist, part 1: standalone Pathfinder class using BFS to find shortest path around walls | test |
| 10 | Twist, part 2: integrate BFS Hunter ghost into Level 2 and 3 game loop + full JUnit test suite | run & eyes |