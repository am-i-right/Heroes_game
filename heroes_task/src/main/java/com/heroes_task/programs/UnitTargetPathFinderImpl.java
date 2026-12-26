package com.heroes_task.programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;
import com.battle.heroes.army.programs.UnitTargetPathFinder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static com.heroes_task.programs.Battlefield.HEIGHT;
import static com.heroes_task.programs.Battlefield.WIDTH;

public class UnitTargetPathFinderImpl implements UnitTargetPathFinder {
    private static final int[][] DIRECTIONS = {
            {-1, -1}, {0, -1}, {1, -1},
            {-1,  0},          {1,  0},
            {-1,  1}, {0,  1}, {1,  1}
    };

    @Override
    public List<Edge> getTargetPath(Unit attackUnit, Unit targetUnit, List<Unit> existingUnitList) {
        int x = attackUnit.getxCoordinate();
        int y = attackUnit.getyCoordinate();
        int targetX = targetUnit.getxCoordinate();
        int targetY = targetUnit.getyCoordinate();
        if (!Battlefield.contains(x, y) || !Battlefield.contains(targetX, targetY)) {
            return List.of();
        }

        boolean[] blocked = new boolean[WIDTH * HEIGHT];
        for (Unit unit : existingUnitList) {
            if (unit.isAlive() && Battlefield.contains(unit.getxCoordinate(), unit.getyCoordinate())) {
                blocked[index(unit.getxCoordinate(), unit.getyCoordinate())] = true;
            }
        }
        int target = index(targetX, targetY);
        blocked[target] = false;

        List<Edge> direct = directPath(x, y, targetX, targetY, blocked);
        return direct.isEmpty() ? breadthFirstSearch(index(x, y), target, blocked) : direct;
    }

    // Каждый шаг уменьшает расстояние Чебышёва ровно на один. Если путь свободен, он кратчайший.
    private static List<Edge> directPath(int x, int y, int targetX, int targetY, boolean[] blocked) {
        List<Edge> path = new ArrayList<>();
        path.add(new Edge(x, y));
        while (x != targetX || y != targetY) {
            x += Integer.compare(targetX, x);
            y += Integer.compare(targetY, y);
            if (blocked[index(x, y)]) {
                return List.of();
            }
            path.add(new Edge(x, y));
        }
        return path;
    }

    private static List<Edge> breadthFirstSearch(int start, int target, boolean[] blocked) {
        int[] parent = new int[WIDTH * HEIGHT];
        int[] queue = new int[WIDTH * HEIGHT];
        int head = 0;
        int tail = 0;
        queue[tail++] = start;
        // Уже поставленные в очередь клетки тоже закрыты для последующих переходов.
        blocked[start] = true;
        while (head < tail) {
            int current = queue[head++];
            for (int[] direction : DIRECTIONS) {
                int x = current % WIDTH + direction[0];
                int y = current / WIDTH + direction[1];
                if (!Battlefield.contains(x, y) || blocked[index(x, y)]) {
                    continue;
                }
                int next = index(x, y);
                parent[next] = current;
                if (next == target) {
                    return restorePath(start, target, parent);
                }
                blocked[next] = true;
                queue[tail++] = next;
            }
        }
        return List.of();
    }

    private static List<Edge> restorePath(int start, int target, int[] parent) {
        List<Edge> path = new ArrayList<>();
        for (int cell = target; cell != start; cell = parent[cell]) {
            path.add(new Edge(cell % WIDTH, cell / WIDTH));
        }
        path.add(new Edge(start % WIDTH, start / WIDTH));
        Collections.reverse(path);
        return path;
    }

    private static int index(int x, int y) {
        return y * WIDTH + x;
    }
}
