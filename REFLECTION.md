Read Levels.java, Enemy.java, GameState.java, GamePanel.java, Main.java, and Board.java. Without editing any existing files, create EnemyTest.java and ensure these features work as intended using JUnit 5 tests:  

1. "X" and "O" are replaced with "." Their start positions are reported accordingly. 
2. "X" moves along its row and turns at a wall 
3. "O" moves along its column and turns around at a wall. 
4. A patroller turns around at "E" 
5. Lives go from 3 to 2 when a collision occurs, the player returns to the start position, and the enemies return to their respective start positions. 
6. The player and enemies swapping cells in one tick counts as a collision 
7. The game over flag is marked true after three collisions (0 lives)  


Test these using these maps accordingly: 
map 1, should be used for test 1, 2, 5, and 7 
######
#P..X#
######

map 2, should be used for test 4
###E##
#P...#
###O##
###### 

map 3: should be used for test 3
#P#
#.#
#.#
#O#

map 4, should be used for test 6
####
#PX#
####

After manually editing Test 8 and deleting the Thread.sleep() call, I prompted Zoo with:

Read Main.java, GamePanel.java, GameState.java, Board.java, Levels.java, Enemy.java, EnemyTest.java, GameStateTest.java, and BoardLogicTest.java. ONLY edit GameState.java and Enemy.java.

Two JUnit 5 tests fail. Here are the failure message:
Failures (2):
  JUnit Jupiter:EnemyTest:collisionCostsALifeAndResetsPositions()
    MethodSource [className = 'EnemyTest', methodName = 'collisionCostsALifeAndResetsPositions', methodParameterTypes = '']
    => org.opentest4j.AssertionFailedError: enemy must return to its start col ==> expected: <4> but was: <2>
       org.junit.jupiter.api.AssertionFailureBuilder.build(AssertionFailureBuilder.java:151)
       org.junit.jupiter.api.AssertionFailureBuilder.buildAndThrow(AssertionFailureBuilder.java:132)
       org.junit.jupiter.api.AssertEquals.failNotEqual(AssertEquals.java:197)
       org.junit.jupiter.api.AssertEquals.assertEquals(AssertEquals.java:150)
       org.junit.jupiter.api.Assertions.assertEquals(Assertions.java:563)
       EnemyTest.collisionCostsALifeAndResetsPositions(EnemyTest.java:213)
       java.base/java.lang.reflect.Method.invoke(Method.java:583)
       java.base/java.util.ArrayList.forEach(ArrayList.java:1612)
       java.base/java.util.ArrayList.forEach(ArrayList.java:1612)
  JUnit Jupiter:EnemyTest:gameOverAfterThreeCollisions()
    MethodSource [className = 'EnemyTest', methodName = 'gameOverAfterThreeCollisions', methodParameterTypes = '']
    => org.opentest4j.AssertionFailedError: three collisions should leave 0 lives ==> expected: <0> but was: <2>
       org.junit.jupiter.api.AssertionFailureBuilder.build(AssertionFailureBuilder.java:151)
       org.junit.jupiter.api.AssertionFailureBuilder.buildAndThrow(AssertionFailureBuilder.java:132)
       org.junit.jupiter.api.AssertEquals.failNotEqual(AssertEquals.java:197)
       org.junit.jupiter.api.AssertEquals.assertEquals(AssertEquals.java:150)
       org.junit.jupiter.api.Assertions.assertEquals(Assertions.java:563)
       EnemyTest.gameOverAfterThreeCollisions(EnemyTest.java:256)
       java.base/java.lang.reflect.Method.invoke(Method.java:583)
       java.base/java.util.ArrayList.forEach(ArrayList.java:1612)
       java.base/java.util.ArrayList.forEach(ArrayList.java:1612)

Diagnose the failure. The intended behavior is that all enemies return to their respective starting position after a player-enemy collision. They should pause movement for 7 ticks, measured in ticks and not real time.

Do NOT modify any test files. All 26 tests must pass. Do not modify getEnemies() in GameState.java.