package com.heroes_task.programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnitTargetPathFinderImplTest {
    private static final int WIDTH = 27;
    private static final int HEIGHT = 21;
    private final UnitTargetPathFinderImpl finder = new UnitTargetPathFinderImpl();

    @Test
    void includesEndpointsAndUsesDiagonalsAsInSpecification() {
        Unit start = unit(1, 2);
        Unit target = unit(0, 0);
        List<Edge> path = finder.getTargetPath(start, target, List.of(start, target));

        assertEquals(3, path.size());
        assertCell(path.get(0), 1, 2);
        assertCell(path.get(1), 0, 1);
        assertCell(path.get(2), 0, 0);
    }

    @Test
    void sameCellHasNoSteps() {
        Unit start = unit(26, 20);
        List<Edge> path = finder.getTargetPath(start, start, List.of(start));

        assertEquals(1, path.size());
        assertCell(path.get(0), 26, 20);
    }

    @Test
    void rejectsEndpointsOutsideBoard() {
        assertTrue(finder.getTargetPath(unit(-1, 0), unit(0, 0), List.of()).isEmpty());
        assertTrue(finder.getTargetPath(unit(0, 0), unit(27, 0), List.of()).isEmpty());
        assertTrue(finder.getTargetPath(unit(0, 0), unit(0, 21), List.of()).isEmpty());
    }

    @Test
    void wallBlocksMovementUntilOneUnitDies() {
        Unit start = unit(0, 0);
        Unit target = unit(4, 0);
        List<Unit> units = new ArrayList<>(List.of(start, target));
        for (int y = 0; y < HEIGHT; y++) {
            units.add(unit(2, y));
        }
        assertTrue(finder.getTargetPath(start, target, units).isEmpty());

        units.get(units.size() - 1).setAlive(false);
        List<Edge> detour = finder.getTargetPath(start, target, units);
        assertEquals(41, detour.size());
        assertCell(detour.get(20), 2, 20);
    }

    @Test
    void matchesDijkstraOnRandomBoards() {
        Random random = new Random(2026);
        for (int trial = 0; trial < 100; trial++) {
            Unit start = unit(random.nextInt(WIDTH), random.nextInt(HEIGHT));
            Unit target = unit(random.nextInt(WIDTH), random.nextInt(HEIGHT));
            List<Unit> units = new ArrayList<>(List.of(start, target));
            boolean[][] blocked = new boolean[WIDTH][HEIGHT];
            for (int x = 0; x < WIDTH; x++) {
                for (int y = 0; y < HEIGHT; y++) {
                    if (!at(start, x, y) && !at(target, x, y) && random.nextInt(100) < trial) {
                        units.add(unit(x, y));
                        blocked[x][y] = true;
                    }
                }
            }

            List<Edge> path = finder.getTargetPath(start, target, units);
            assertEquals(shortestDistance(start, target, blocked) + 1, path.size(), "Поле " + trial);
            if (!path.isEmpty()) {
                assertCell(path.get(0), start.getxCoordinate(), start.getyCoordinate());
                assertCell(path.get(path.size() - 1), target.getxCoordinate(), target.getyCoordinate());
                for (int i = 1; i < path.size(); i++) {
                    Edge from = path.get(i - 1);
                    Edge to = path.get(i);
                    assertFalse(blocked[to.getX()][to.getY()]);
                    int dx = Math.abs(to.getX() - from.getX());
                    int dy = Math.abs(to.getY() - from.getY());
                    assertEquals(1, Math.max(dx, dy));
                }
            }
        }
    }

    private static int shortestDistance(Unit start, Unit target, boolean[][] blocked) {
        record Step(int x, int y, int distance) {}
        PriorityQueue<Step> pending = new PriorityQueue<>(Comparator.comparingInt(Step::distance));
        boolean[][] settled = new boolean[WIDTH][HEIGHT];
        pending.add(new Step(start.getxCoordinate(), start.getyCoordinate(), 0));
        while (!pending.isEmpty()) {
            Step step = pending.remove();
            if (at(target, step.x(), step.y())) {
                return step.distance();
            }
            if (settled[step.x()][step.y()]) {
                continue;
            }
            settled[step.x()][step.y()] = true;
            for (int x = Math.max(0, step.x() - 1); x <= Math.min(WIDTH - 1, step.x() + 1); x++) {
                for (int y = Math.max(0, step.y() - 1); y <= Math.min(HEIGHT - 1, step.y() + 1); y++) {
                    if (!blocked[x][y] && !settled[x][y]) {
                        pending.add(new Step(x, y, step.distance() + 1));
                    }
                }
            }
        }
        return -1;
    }

    private static Unit unit(int x, int y) {
        return new Unit("Unit " + x + " " + y, "Knight", 10, 5, 20, "melee", Map.of(), Map.of(), x, y);
    }

    private static boolean at(Unit unit, int x, int y) {
        return unit.getxCoordinate() == x && unit.getyCoordinate() == y;
    }

    private static void assertCell(Edge cell, int x, int y) {
        assertEquals(x, cell.getX());
        assertEquals(y, cell.getY());
    }
}
