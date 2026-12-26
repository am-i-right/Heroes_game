package com.heroes_task.programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.SuitableForAttackUnitsFinder;

import java.util.ArrayList;
import java.util.List;

public class SuitableForAttackUnitsFinderImpl implements SuitableForAttackUnitsFinder {

    @Override
    public List<Unit> getSuitableUnits(List<List<Unit>> unitsByRow, boolean isLeftArmyTarget) {
        // На горизонтали 27 клеток. Бит x отмечает прикрытую клетку (x, y).
        int[] coveredByY = new int[Battlefield.HEIGHT];
        List<Unit> targets = new ArrayList<>();
        for (List<Unit> row : unitsByRow) {
            for (Unit unit : row) {
                if (unit == null || !unit.isAlive()) {
                    continue;
                }
                int x = unit.getxCoordinate();
                int y = unit.getyCoordinate();
                if (Battlefield.contains(x, y)) {
                    // Слева юнит прикрывает соседа за собой в x − 1, справа — в x + 1.
                    int position = 1 << x;
                    coveredByY[y] |= isLeftArmyTarget ? position >>> 1 : position << 1;
                    targets.add(unit);
                }
            }
        }

        targets.removeIf(unit -> (coveredByY[unit.getyCoordinate()] & (1 << unit.getxCoordinate())) != 0);
        return targets;
    }
}
