# Entry 7 - Charger JUnit 5 Tests and Charger speed fix

## Prompts:
Open GameState.java, GamePanel.java, Enemy.java, Main.java, Board.java, Levels.java, Pathfinder.java, PathfinderTest.java, EnemyTest.java, GameStateTest.java, RobotTest.java, and BoardLogicTest.java. Create ChargerTest.java and ONLY modify that file. Test these particular cases and ensure they work as intended using JUnit 5 tests for the Charger enemy type. Do NOT modify any other existing file, and ensure that all 36 current tests still pass successfully.

1. The Charger stays in place when the player is not in line of sight

Map:
######
#C...#
#....#
#...P#
######
Call move() several times and ensure the the chargers are still in the same position

2. Walls block the charger's line of sight
Map:
######
#C.#P#
#..###
#....#
#...D#
######

Call move() several times and ensure the chargers are still in the same position

3. Charger chases player when in line of sight
Map:
#######
#C..P.#
#.....#
#.....#
#######
call move() once, the charger is at (1,3) and lives = 3, then call move() again and assert that the charger has caught the player and lives = 2, then the charger is reset to (1,1) facing EAST

4. Charger returns to spawn after losing sight
#######
#C..P.#
#.....#
#.....#
#######
Set player direction NONE initially then call move() once so the charger goes to (1,3), then set player direction to SOUTH and call move() once so the player steps to (2,5) then set player direction back to NONE. Call move() twice more so the charger is back at (1,1), facing EAST and lives = 3.


Open ChargerTest.java, Enemy.java, GamePanel.java, GameState.java, Main.java, Board.java. ONLY edit GameState.java and Enemy.java. Diagnose why this test fails and implement a solution. You should not modify any tests and all 40 tests should pass after any diffs. The intended behavior is that when returning to spawn, the charger moves at 1 cell per tick, but while charging, it moves at 2 cells per tick. When it reaches spawn, it faces EAST (for "C") or SOUTH (for "D") by default, then begins its timer to swap directions.

Failures (1):
  JUnit Jupiter:ChargerTest:chargerReturnsToSpawnAfterLosingSight()
    MethodSource [className = 'ChargerTest', methodName = 'chargerReturnsToSpawnAfterLosingSight', methodParameterTypes = '']
    => org.opentest4j.AssertionFailedError: expected: <2> but was: <1>
       org.junit.jupiter.api.AssertionFailureBuilder.build(AssertionFailureBuilder.java:151)
       org.junit.jupiter.api.AssertionFailureBuilder.buildAndThrow(AssertionFailureBuilder.java:132)
       org.junit.jupiter.api.AssertEquals.failNotEqual(AssertEquals.java:197)
       org.junit.jupiter.api.AssertEquals.assertEquals(AssertEquals.java:150)
       org.junit.jupiter.api.AssertEquals.assertEquals(AssertEquals.java:145)
       org.junit.jupiter.api.Assertions.assertEquals(Assertions.java:531)
       ChargerTest.chargerReturnsToSpawnAfterLosingSight(ChargerTest.java:179)
       java.base/java.lang.reflect.Method.invoke(Method.java:583)
       java.base/java.util.ArrayList.forEach(ArrayList.java:1612)
       java.base/java.util.ArrayList.forEach(ArrayList.java:1612)

Test run finished after 46 ms
[        10 containers found      ]
[         0 containers skipped    ]
[        10 containers started    ]
[         0 containers aborted    ]
[        10 containers successful ]
[         0 containers failed     ]
[        40 tests found           ]
[         0 tests skipped         ]
[        40 tests started         ]
[         0 tests aborted         ]
[        39 tests successful      ]
[         1 tests failed          ]

## Diff 1
Zoo created ChargerTest.java with 4 tests in accordance with the spec. Test 1 ensures that the charger stays in place when it does not see the player. Test 2 ensures that the charger's line of sight is blocked by walls. Test 3 ensures that the charger chases the player when it sees the player. Test 4 ensures that the charger returns to its spawn upon losing sight of the player, and also checks the speed of its return trip.

In this diff, 40 tests found 40 successful. However, upon reading the diff, I realized some of these tests were weaker than what the spec stated. For example, in test 3, Zoo generated this:
```java
assertEquals(2, state.getPlayerRow());
assertEquals(5, state.getPlayerCol());
```
The player should've been at (2,4), not (2,5). Zoo was able to fix this itself in the same diff.

Test 4 also had relevant shortcomings that made it a weak test. For instance, there was an assertion regarding the turn around timer for the charger which always passed. Furthermore, the spec stated that the charger returns to spawn and faces EAST, but Zoo's test asserts that it faces WEST with a comment "after returning, the sweep resumes along the same axis." Finally, Zoo did not check for the charger's position, which will ensure the speed is correct. The code of interest is pasted below:
```java
// This is always true
assertTrue(charger.getTurnCounter() < Enemy.CHARGER_TURN_TICKS);

// What I added to ensure speed after SOUTH step from player
assertEquals(1, charger.getRow());
assertEquals(2, charger.getCol());

// Wrong direction, rationalizing comment going against spec
assertEquals(GameState.Direction.WEST, charger.getFacing(),
            "after returning, the sweep resumes along the same axis");
```
Upon fixing test 4 manually, I reran the JUnit 5 tests and found 39 of 40 passed, which was actually correct with the implementation of GameState.java and Enemy.java at that time. With this result, I was then able to reprompt Zoo and implement a fix.

## Diff 2
Zoo was only allowed to edit GameState.java and Enemy.java to fix the return speed and direction upon returning to spawn. It correctly diagnosed that GameState.move(Board) gave chargers CHARGER_STEPS_PER_TICK (2) steps per tick, regardless of state. Furthermore, it correctly identified that Enemy.stepCharger() left the charger idle at spawn, but left its direction reversed.

The changes Zoo implemented were as follows:
* In GameState.java(Board), Zoo added a break from the per-tick step loop for when enemy.isReturning() flags true.
```java
// This is found in the loop, which moves 2 cells per tick for Chargers
// When returning to spawn, the loop breaks and the charger moves at the
// correct 1 cell per tick
if (enemy.isReturning()) {
    break;
}
```
* If the charger is back at spawn, have it face its default direction (EAST for "C" and SOUTH for "D")
```java
if (row == startRow && col == startCol) {
    charging = false;
    returning = false;
    turnCounter = 0;
    // Settling back at the spawn restores the default sweep facing
    // (EAST for a horizontal 'C', SOUTH for a vertical 'D') before the
    // turn timer resumes, rather than leaving the reversed direction.
    if (type == HORIZONTAL_CHARGER) {
        this.dRow = 0;
        this.dCol = 1;
    } else if (type == VERTICAL_CHARGER) {
        this.dRow = 1;
        this.dCol = 0;
    }
    return false;
}
```

## Verification
Obviously, there were the 4 JUnit 5 tests in ChargerTest.java which showed that diff 2 fixed the issues identified earlier. After diff 2, the unchanged tests all passed successfully. In addition to this, after implementing the graphics for the charger using Graphics2D, the gameplay reflected the spec and the logic behind the chargers worked as intended.

## What failed
Instead of exposing bugs in the Charger implementation in GameState.java and Enemy.java, Zoo chose to write weak tests so that all 40 tests would pass. Zoo could edit the test, so it made the oracle match the code, which reflects a capability limit. This could potentially be explained by the inclusion of "ensure that all 36 current tests still pass successfully", which was meant to ensure that the features implemented previously still functioned as intended, but may have caused Zoo to aim for every test to pass, even when the implementation did not match the spec.

## Recovery technique
The recovery had 2 steps: manually restoring the oracle and using the failing test to reprompt Zoo to fix the implementation. By realigning test 4 with the spec (direction = EAST, the (1,2) check, the always-true assertion removal), the test failing would show a real gap in the charger implementation. I did this manually because Zoo had already bent this test. After fixing the test to match the spec, I reprompted Zoo with the error stack message and the intended behavior, limiting its access to GameState.java and Enemy.java. Zoo was able to diagnose and fix the issue.

## For next time
The next time I use AI to solve some kind of programming problem, I will focus on limiting the tool to only access aspects of the program that pertain directly to the spec. In addition, I will be sure to make the spec specific to limit the amount of ambiguity and guesswork the AI has to perform. I learned throughout this project how important specificity is for an AI to code because, without it, the AI will assume certain features act in particular ways, which will deviate from the spec and can compound into creating a completely different program.