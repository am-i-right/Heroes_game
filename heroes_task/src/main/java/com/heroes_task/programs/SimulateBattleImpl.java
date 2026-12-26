package com.heroes_task.programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.SimulateBattle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class SimulateBattleImpl implements SimulateBattle {
    // GameScreen находит это поле по имени через getDeclaredField.
    private PrintBattleLog printBattleLog;

    public SimulateBattleImpl() {
        this((attacker, target) -> {});
    }

    SimulateBattleImpl(PrintBattleLog printBattleLog) {
        this.printBattleLog = printBattleLog;
    }

    @Override
    public void simulate(Army playerArmy, Army computerArmy) throws InterruptedException {
        TurnOrder player = new TurnOrder(playerArmy);
        TurnOrder computer = new TurnOrder(computerArmy);

        while (player.beginRound() && computer.beginRound()) {
            long health = player.totalHealth() + computer.totalHealth();
            int survivors = player.alive + computer.alive;

            while (player.hasTurns() || computer.hasTurns()) {
                takeTurn(player, computer);
                if (player.alive == 0 || computer.alive == 0) {
                    return;
                }
                takeTurn(computer, player);
                if (player.alive == 0 || computer.alive == 0) {
                    return;
                }
            }

            // Промахи по случайным целям ещё не исключают других доступных атак.
            boolean noProgress = survivors == player.alive + computer.alive
                    && health == player.totalHealth() + computer.totalHealth();
            if (noProgress && !BattleReachability.canDamage(player.units, computer.units, true)
                    && !BattleReachability.canDamage(computer.units, player.units, false)) {
                return;
            }
        }
    }

    private void takeTurn(TurnOrder side, TurnOrder enemy) throws InterruptedException {
        if (Thread.interrupted()) {
            throw new InterruptedException();
        }
        Unit attacker = side.nextLivingUnit();
        if (attacker == null || attacker.getProgram() == null) {
            return;
        }
        Unit target = attacker.getProgram().attack();
        printBattleLog.printBattleLog(attacker, target);

        if (!attacker.isAlive()) {
            side.alive--;
        }
        // При недоступной цели некоторые программы возвращают самого атакующего.
        if (target != null && target != attacker && !target.isAlive()) {
            enemy.alive--;
        }
    }

    private static final class TurnOrder {
        private final List<Unit> units;
        private int alive;
        private int next;

        TurnOrder(Army army) {
            // Игра продолжает рисовать погибших. Меняем только свою очередь.
            units = new ArrayList<>(army.getUnits());
        }

        boolean beginRound() {
            units.removeIf(unit -> !unit.isAlive());
            units.sort(Comparator.comparingInt(Unit::getBaseAttack).reversed());
            next = 0;
            alive = units.size();
            return alive > 0;
        }

        boolean hasTurns() {
            return next < units.size();
        }

        Unit nextLivingUnit() {
            // Смерть не отнимает ход у следующего живого бойца той же стороны.
            while (hasTurns()) {
                Unit unit = units.get(next++);
                if (unit.isAlive()) {
                    return unit;
                }
            }
            return null;
        }

        long totalHealth() {
            long sum = 0;
            for (Unit unit : units) {
                sum += unit.getHealth();
            }
            return sum;
        }
    }
}
