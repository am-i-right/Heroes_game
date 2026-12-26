package com.heroes_task.programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.SuitableForAttackUnitsFinder;
import com.battle.heroes.army.programs.computer.ComputerKnightProgram;
import com.battle.heroes.army.programs.user.UserKnightProgram;
import com.battle.heroes.util.GameSpeedUtil;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KnightBattleRegressionTest {
    private final SuitableForAttackUnitsFinderImpl targets = new SuitableForAttackUnitsFinderImpl();
    private final UnitTargetPathFinderImpl paths = new UnitTargetPathFinderImpl();
    private final GameSpeedUtil speed = new GameSpeedUtil(0);
    private final Army computer = formation(false);
    private final Army player = formation(true);
    private final List<Unit> all = Stream.concat(computer.getUnits().stream(), player.getUnits().stream()).toList();
    private int turns;
    private int firstHit;

    @ParameterizedTest
    @ValueSource(ints = {1, 4})
    @Timeout(10)
    void reachableEnemyKeepsBattleGoingAfterEmptyRounds(int emptyRounds) throws InterruptedException {
        int misses = emptyRounds * all.size();
        for (Unit knight : player.getUnits()) {
            knight.setProgram(new UserKnightProgram(knight, player, computer, speed,
                    selectTarget(knight, computer, misses), paths));
        }
        for (Unit knight : computer.getUnits()) {
            knight.setProgram(new ComputerKnightProgram(knight, computer, player, speed,
                    selectTarget(knight, player, misses), paths));
        }

        SimulateBattleImpl battle = new SimulateBattleImpl((attacker, target) -> {
            turns++;
            if (turns <= misses) {
                // На недоступную цель штатные программы двух сторон реагируют по-разному.
                assertEquals(turns % 2 == 1 ? attacker : null, target);
                assertEquals(300, totalHealth());
            } else if (firstHit == 0 && totalHealth() < 300) {
                firstHit = turns;
                assertEquals(295, totalHealth());
            }
        });
        battle.simulate(player, computer);

        assertEquals(misses + 1, firstHit, () -> "Ходов: " + turns + ", живы: "
                + all.stream().filter(Unit::isAlive).count() + ", HP: " + totalHealth());
        assertTrue(player.getUnits().stream().anyMatch(Unit::isAlive)
                ^ computer.getUnits().stream().anyMatch(Unit::isAlive));
    }

    private SuitableForAttackUnitsFinder selectTarget(Unit attacker, Army enemy, int misses) {
        Unit front = enemy.getUnits().get(0);
        Unit corner = enemy.getUnits().get(1);
        return (rows, left) -> {
            List<Unit> allowed = targets.getSuitableUnits(rows, left);
            if (turns < misses) {
                assertTrue(allowed.contains(corner));
                assertTrue(paths.getTargetPath(attacker, corner, all).isEmpty());
                assertTrue(allowed.contains(front));
                Unit allyFront = (left ? player : computer).getUnits().get(0);
                assertFalse(paths.getTargetPath(allyFront, front, all).isEmpty());
                return new ArrayList<>(List.of(corner));
            }
            if (turns < misses + all.size()) {
                assertTrue(allowed.contains(front));
                return new ArrayList<>(List.of(front));
            }
            // Запертому бойцу тоже нужна допустимая цель, даже если он пока не может выйти.
            Unit selected = allowed.stream()
                    .filter(unit -> !paths.getTargetPath(attacker, unit, all).isEmpty())
                    .findFirst().orElse(allowed.get(0));
            return new ArrayList<>(List.of(selected));
        };
    }

    private int totalHealth() {
        return all.stream().mapToInt(Unit::getHealth).sum();
    }

    private static Army formation(boolean right) {
        Army army = new Army();
        int[][] cells = {{2, 0}, {0, 0}, {0, 1}, {1, 1}, {2, 1}};
        for (int[] cell : cells) {
            int x = right ? 26 - cell[0] : cell[0];
            army.getUnits().add(new Unit("Knight " + army.getUnits().size(), "Knight", 30, 5, 50,
                    "Close combat", Map.of(), Map.of(), x, cell[1]));
        }
        return army;
    }
}
