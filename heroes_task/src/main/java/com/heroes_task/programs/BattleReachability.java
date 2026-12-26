package com.heroes_task.programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Program;
import com.battle.heroes.army.programs.computer.ComputerArcherProgram;
import com.battle.heroes.army.programs.user.UserArcherProgram;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import static com.heroes_task.programs.Battlefield.DEPLOYMENT_COLUMNS;
import static com.heroes_task.programs.Battlefield.HEIGHT;
import static com.heroes_task.programs.Battlefield.WIDTH;

/** Проверка возможного урона по правилам штатных программ без пробных атак. */
final class BattleReachability {
    private static final SuitableForAttackUnitsFinderImpl TARGET_FINDER = new SuitableForAttackUnitsFinderImpl();
    private static final byte FREE = 0;
    private static final byte BLOCKED = 1;
    private static final byte TARGET = 2;

    private BattleReachability() {
    }

    static boolean canDamage(List<Unit> attackers, List<Unit> enemies, boolean isLeftArmyTarget) {
        if (enemies.stream().noneMatch(Unit::isAlive)) {
            return false;
        }
        byte[][] board = new byte[HEIGHT][WIDTH];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (Unit unit : attackers) {
            if (!unit.isAlive()) {
                continue;
            }
            Program program = unit.getProgram();
            boolean ready = program != null && unit.getBaseAttack() > 0;
            if (ready && (program instanceof UserArcherProgram || program instanceof ComputerArcherProgram)) {
                return true;
            }
            int x = unit.getxCoordinate();
            int y = unit.getyCoordinate();
            if (Battlefield.contains(x, y)) {
                board[y][x] = BLOCKED;
                if (ready) {
                    queue.addLast(y * WIDTH + x);
                }
            }
        }
        return !queue.isEmpty() && markTargets(board, enemies, isLeftArmyTarget) && reachesTarget(board, queue);
    }

    private static boolean markTargets(byte[][] board, List<Unit> enemies, boolean isLeftArmyTarget) {
        // Программы ближнего боя выбирают цели лишь в трёх столбцах противника.
        int firstX = isLeftArmyTarget ? 0 : WIDTH - DEPLOYMENT_COLUMNS;
        List<List<Unit>> rows = new ArrayList<>();
        for (int i = 0; i < DEPLOYMENT_COLUMNS; i++) {
            rows.add(new ArrayList<>());
        }
        for (Unit enemy : enemies) {
            int x = enemy.getxCoordinate();
            int y = enemy.getyCoordinate();
            if (enemy.isAlive() && Battlefield.contains(x, y)) {
                board[y][x] = BLOCKED;
                if (x >= firstX && x < firstX + DEPLOYMENT_COLUMNS) {
                    rows.get(x - firstX).add(enemy);
                }
            }
        }
        List<Unit> targets = TARGET_FINDER.getSuitableUnits(rows, isLeftArmyTarget);
        for (Unit target : targets) {
            board[target.getyCoordinate()][target.getxCoordinate()] = TARGET;
        }
        return !targets.isEmpty();
    }

    // Все способные атаковать бойцы уже в очереди. Через их клетки проходить нельзя.
    private static boolean reachesTarget(byte[][] board, ArrayDeque<Integer> queue) {
        while (!queue.isEmpty()) {
            int cell = queue.removeFirst();
            int x = cell % WIDTH;
            int y = cell / WIDTH;
            for (int ny = Math.max(0, y - 1); ny <= Math.min(HEIGHT - 1, y + 1); ny++) {
                for (int nx = Math.max(0, x - 1); nx <= Math.min(WIDTH - 1, x + 1); nx++) {
                    if (board[ny][nx] == TARGET) {
                        return true;
                    }
                    if (board[ny][nx] == FREE) {
                        board[ny][nx] = BLOCKED;
                        queue.addLast(ny * WIDTH + nx);
                    }
                }
            }
        }
        return false;
    }
}
