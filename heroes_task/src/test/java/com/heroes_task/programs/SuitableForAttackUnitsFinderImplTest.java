package com.heroes_task.programs;

import com.battle.heroes.army.Unit;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SuitableForAttackUnitsFinderImplTest {
    private final SuitableForAttackUnitsFinderImpl finder = new SuitableForAttackUnitsFinderImpl();

    @Test
    void leftArmyIsAttackedFromTheRightOnEachHorizontalLine() {
        Unit back = unit(0, 0);
        Unit middle = unit(1, 0);
        Unit front = unit(2, 0);
        Unit exposed = unit(0, 20);
        List<List<Unit>> rows = List.of(List.of(exposed, back), List.of(middle), List.of(front));

        assertEquals(List.of(exposed, front), finder.getSuitableUnits(rows, true));
    }

    @Test
    void rightArmyIsAttackedFromTheLeftOnEachHorizontalLine() {
        Unit front = unit(24, 5);
        Unit middle = unit(25, 5);
        Unit back = unit(26, 5);
        Unit exposed = unit(25, 6);
        List<List<Unit>> rows = List.of(List.of(front), List.of(middle, exposed), List.of(back));

        assertEquals(List.of(front, exposed), finder.getSuitableUnits(rows, false));
    }

    @Test
    void gapExposesBothUnitsAndTheGameCanShuffleTheResult() {
        Unit back = unit(0, 9);
        Unit front = unit(2, 9);
        List<List<Unit>> rows = List.of(List.of(back), List.of(), List.of(front));

        List<Unit> targets = finder.getSuitableUnits(rows, true);

        // Игровые программы вызывают Collections.shuffle. Проверяем перестановку без случайности.
        Collections.swap(targets, 0, 1);
        assertEquals(List.of(front, back), targets);
    }

    @Test
    void fallenUnitsNeitherBlockNorBecomeTargets() {
        Unit dead = unit(25, 8);
        dead.setAlive(false);
        Unit back = unit(26, 8);
        List<List<Unit>> rows = List.of(List.of(), List.of(dead), List.of(back));

        assertEquals(List.of(back), finder.getSuitableUnits(rows, false));
        back.setAlive(false);
        assertTrue(finder.getSuitableUnits(rows, false).isEmpty());
    }

    @Test
    void emptyFormationHasNoTargets() {
        assertTrue(finder.getSuitableUnits(List.of(), true).isEmpty());
        assertTrue(finder.getSuitableUnits(List.of(List.of(), List.of(), List.of()), false).isEmpty());
    }

    private Unit unit(int x, int y) {
        return new Unit("Unit " + x + "," + y, "Knight", 10, 5, 1, "Melee", Map.of(), Map.of(), x, y);
    }
}
