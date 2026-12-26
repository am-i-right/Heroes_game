package com.heroes_task.programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Program;
import com.battle.heroes.army.programs.computer.ComputerArcherProgram;
import com.battle.heroes.army.programs.computer.ComputerKnightProgram;
import com.battle.heroes.army.programs.user.UserKnightProgram;
import com.battle.heroes.util.GameSpeedUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(10)
class SimulateBattleImplTest {
    private record Turn(Unit attacker, Unit target) {}

    private final GameSpeedUtil speed = new GameSpeedUtil(0);
    private final SuitableForAttackUnitsFinderImpl targets = new SuitableForAttackUnitsFinderImpl();
    private final UnitTargetPathFinderImpl paths = new UnitTargetPathFinderImpl();
    private final List<Turn> log = new ArrayList<>();
    private final SimulateBattleImpl battle = new SimulateBattleImpl((a, t) -> log.add(new Turn(a, t)));

    @Test
    void playerStartsAndLongerQueueFinishesInStableAttackOrder() throws InterruptedException {
        Unit slow = unit("P1", 1);
        Unit strong = unit("P2", 5);
        Unit equal = unit("P3", 5);
        Unit enemy = unit("C1", 20);
        attack(slow, () -> kill(enemy));

        battle.simulate(army(slow, strong, equal), army(enemy));

        assertEquals(List.of(new Turn(strong, null), new Turn(enemy, null),
                new Turn(equal, null), new Turn(slow, enemy)), log);
    }

    @Test
    void killedUnitIsSkippedImmediatelyAndDoesNotCostItsSideATurn() throws InterruptedException {
        Unit first = unit("P1", 9);
        Unit second = unit("P2", 7);
        Unit dead = unit("dead", 100);
        dead.setAlive(false);
        Unit leader = unit("C1", 8);
        Unit next = unit("C2", 6);
        Unit last = unit("C3", 1);
        attack(first, () -> kill(leader));
        attack(next, () -> kill(second));
        attack(last, () -> kill(first));
        Army player = army(dead, second, first);
        Army computer = army(last, next, leader);

        battle.simulate(player, computer);

        assertEquals(List.of(new Turn(first, leader), new Turn(next, second), new Turn(last, first)), log);
        assertEquals(List.of(dead, second, first), player.getUnits());
        assertEquals(List.of(last, next, leader), computer.getUnits());
    }

    @Test
    void survivorsAreSortedAgainAtTheStartOfEachRound() throws InterruptedException {
        Unit first = unit("P1", 5);
        Unit promoted = unit("P2", 1);
        Unit enemy = unit("C", 2);
        attack(first, () -> {
            promoted.setBaseAttack(10);
            enemy.setHealth(enemy.getHealth() - 1);
            return enemy;
        });
        attack(promoted, () -> {
            enemy.setHealth(enemy.getHealth() - 1);
            return enemy.getHealth() == 7 ? kill(enemy) : enemy;
        });

        battle.simulate(army(promoted, first), army(enemy));

        assertEquals(List.of(new Turn(first, enemy), new Turn(enemy, null),
                new Turn(promoted, enemy), new Turn(promoted, enemy)), log);
    }

    @Test
    void battleContinuesWhileEvenOneSideCanDealDamage() throws InterruptedException {
        Unit blocked = unit("P", 5);
        Unit attacker = unit("C", 2);
        attack(blocked, () -> blocked);
        attack(attacker, () -> {
            blocked.setHealth(blocked.getHealth() - attacker.getBaseAttack());
            blocked.setAlive(blocked.getHealth() > 0);
            return blocked;
        });

        battle.simulate(army(blocked), army(attacker));

        assertEquals(10, log.size());
        assertEquals(new Turn(blocked, blocked), log.get(0));
        assertEquals(new Turn(attacker, blocked), log.get(9));
        assertFalse(blocked.isAlive());
    }

    @Test
    void simultaneousDeathsStopBattleBeforeAnyExtraAttack() throws InterruptedException {
        Unit first = unit("P1", 10);
        Unit reserve = unit("P2", 9);
        Unit enemy = unit("C", 6);
        attack(first, () -> {
            kill(first);
            return kill(enemy);
        });

        battle.simulate(army(first, reserve), army(enemy));

        assertEquals(List.of(new Turn(first, enemy)), log);
        assertFalse(first.isAlive());
        assertFalse(enemy.isAlive());
    }

    @Test
    void deathOfLastAttackerPreventsReplyEvenWhenTargetSurvives() throws InterruptedException {
        Unit first = unit("P", 1);
        Unit enemy = unit("C", 2);
        attack(first, () -> {
            kill(first);
            return enemy;
        });

        battle.simulate(army(first), army(enemy));

        assertEquals(List.of(new Turn(first, enemy)), log);
    }

    @Test
    void emptyOrDefeatedArmyNeverStartsAFight() throws InterruptedException {
        Unit survivor = unit("P", 1);
        Unit dead = kill(unit("C", 1));
        battle.simulate(army(), army(survivor));
        battle.simulate(army(survivor), army(dead));
        assertTrue(log.isEmpty());
    }

    @Test
    void logsMissesAndEndsStalemateAfterOneFullRound() throws InterruptedException {
        Unit player = knightAt(24, 10);
        Unit computer = knightAt(2, 10);
        Army right = army(player);
        Army left = behindWall(computer);
        player.setProgram(new UserKnightProgram(player, right, left, speed, targets, paths));
        computer.setProgram(new ComputerKnightProgram(computer, left, right, speed, targets, paths));

        battle.simulate(right, left);

        assertEquals(List.of(new Turn(player, player), new Turn(computer, null)), log);
        assertEquals(30, player.getHealth());
        assertEquals(30, computer.getHealth());
    }

    @Test
    void meleeProgramsHaveNoTargetsOutsideDeploymentColumns() throws InterruptedException {
        Unit player = knightAt(14, 10);
        Unit computer = knightAt(13, 10);
        Army right = army(player);
        Army left = army(computer);
        player.setProgram(new UserKnightProgram(player, right, left, speed, targets, paths));
        computer.setProgram(new ComputerKnightProgram(computer, left, right, speed, targets, paths));

        battle.simulate(right, left);

        assertEquals(List.of(new Turn(player, null), new Turn(computer, null)), log);
    }

    @Test
    void onlyArcherCanDamageAcrossAnUnbrokenWall() throws InterruptedException {
        Unit player = knightAt(24, 10);
        Unit archer = new Unit("Archer 1", "Archer", 10, 2, 20, "Ranged combat",
                Map.of(), Map.of(), 0, 10);
        Army right = army(player);
        Army left = behindWall(archer);
        player.setProgram(new UserKnightProgram(player, right, left, speed, targets, paths));
        archer.setProgram(new ComputerArcherProgram(archer, left, right, speed));

        assertFalse(BattleReachability.canDamage(right.getUnits(), left.getUnits(), true));
        assertTrue(BattleReachability.canDamage(left.getUnits(), right.getUnits(), false));
        battle.simulate(right, left);

        assertFalse(player.isAlive());
        assertEquals(10, archer.getHealth());
        assertEquals(30, log.size());
        assertEquals(new Turn(archer, player), log.get(29));
    }

    @Test
    void secondSourceCanAttackDiagonallyOnlyAfterCoverDies() {
        Unit trapped = knightAt(26, 0);
        Unit adjacent = knightAt(0, 1);
        Unit covered = knightAt(1, 0);
        Unit cover = knightAt(2, 0);
        Army right = army(trapped, adjacent, knightAt(25, 0), knightAt(25, 1), knightAt(26, 1),
                knightAt(1, 1), knightAt(2, 1), knightAt(3, 1), knightAt(3, 0));
        Army left = army(covered, cover);
        for (Unit source : List.of(trapped, adjacent)) {
            source.setProgram(new UserKnightProgram(source, right, left, speed, targets, paths));
        }

        assertFalse(BattleReachability.canDamage(right.getUnits(), left.getUnits(), true));
        cover.setAlive(false);
        assertTrue(BattleReachability.canDamage(right.getUnits(), left.getUnits(), true));
        adjacent.setBaseAttack(0);
        assertFalse(BattleReachability.canDamage(right.getUnits(), left.getUnits(), true));
    }

    @Test
    void repeatedMissesCanBeInterruptedEvenWhenProgramDoesNotSleep() {
        Unit player = knightAt(24, 0);
        Unit computer = knightAt(2, 0);
        attack(player, () -> {
            if (log.size() == 2) {
                Thread.currentThread().interrupt();
            }
            return null;
        });
        attack(computer, () -> null);

        assertThrows(InterruptedException.class, () -> battle.simulate(army(player), army(computer)));
        assertEquals(List.of(new Turn(player, null), new Turn(computer, null), new Turn(player, null)), log);
    }

    @Test
    void attacksWithNoDamageDoNotLoopForever() throws InterruptedException {
        Unit player = unit("P", 0);
        Unit computer = unit("C", 0);
        attack(player, () -> computer);
        attack(computer, () -> player);

        battle.simulate(army(player), army(computer));

        assertEquals(List.of(new Turn(player, computer), new Turn(computer, player)), log);
    }

    @Test
    void interruptedAttackIsPropagatedAndNotLogged() {
        Unit player = unit("P", 1);
        InterruptedException interrupted = new InterruptedException();
        player.setProgram(new Program(player, null, null, null) {
            @Override
            public Unit attack() throws InterruptedException {
                throw interrupted;
            }
        });

        assertSame(interrupted, assertThrows(InterruptedException.class,
                () -> battle.simulate(army(player), army(unit("C", 1)))));
        assertTrue(log.isEmpty());
    }

    @Test
    void largeBattleWithCasualtiesBeforeTheirTurns() throws InterruptedException {
        int size = 20_000;
        Army player = new Army();
        Army computer = new Army();
        for (int i = 0; i < size; i++) {
            Unit fighter = unit("P" + i, size - i);
            Unit victim = unit("C" + i, size - i);
            attack(fighter, () -> kill(victim));
            player.getUnits().add(fighter);
            computer.getUnits().add(victim);
        }
        battle.simulate(player, computer);
        assertEquals(2 * size - 1, log.size());
        assertTrue(computer.getUnits().stream().noneMatch(Unit::isAlive));
    }

    private static Unit knightAt(int x, int y) {
        return new Unit("Knight " + x + "," + y, "Knight", 30, 5, 50, "Close combat",
                Map.of(), Map.of(), x, y);
    }

    private static Army behindWall(Unit fighter) {
        Army army = new Army();
        army.getUnits().add(fighter);
        for (int y = 0; y < Battlefield.HEIGHT; y++) {
            // Бойцы без программы занимают клетки, но не могут атаковать.
            army.getUnits().add(knightAt(13, y));
        }
        return army;
    }

    private static Army army(Unit... units) {
        return new Army(List.of(units));
    }

    private static Unit unit(String name, int strength) {
        Unit fighter = new Unit(name, "Knight", 10, strength, 1, "Close combat", Map.of(), Map.of(), 0, 0);
        attack(fighter, () -> null);
        return fighter;
    }

    private static Unit kill(Unit target) {
        target.setAlive(false);
        return target;
    }

    private static void attack(Unit fighter, Supplier<Unit> action) {
        fighter.setProgram(new Program(fighter, null, null, null) {
            @Override
            public Unit attack() {
                return action.get();
            }
        });
    }
}
