package com.heroes_task.programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;
import com.battle.heroes.army.programs.GeneratePreset;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;

public class GeneratePresetImpl implements GeneratePreset {
    private static final int TYPE_LIMIT = 11;
    private static final List<Edge> POSITIONS = deploymentOrder();

    @Override
    public Army generate(List<Unit> unitList, int maxPoints) {
        Army army = new Army();
        if (unitList == null || maxPoints <= 0) {
            return army;
        }

        List<Queue<Unit>> blocks = sortedBlocks(unitList, maxPoints);
        Map<String, Integer> counts = new HashMap<>();
        int remaining = maxPoints;
        int front = 0;
        int rear = POSITIONS.size() - 1;
        while (remaining > 0 && front <= rear) {
            Unit template = nextCandidate(blocks, remaining, counts);
            if (template == null) {
                break;
            }
            String type = template.getUnitType();
            int previous = counts.getOrDefault(type, 0);
            int count = Math.min(TYPE_LIMIT - previous, remaining / template.getCost());
            count = Math.min(count, rear - front + 1);
            boolean ranged = "Ranged combat".equals(template.getAttackType());
            for (int i = 1; i <= count; i++) {
                Edge cell = POSITIONS.get(ranged ? rear-- : front++);
                army.getUnits().add(recruit(template, previous + i, cell));
            }
            counts.put(type, previous + count);
            remaining -= count * template.getCost();
        }
        army.setPoints(maxPoints - remaining);
        return army;
    }

    private static List<Queue<Unit>> sortedBlocks(List<Unit> unitList, int maxPoints) {
        List<Unit> candidates = new ArrayList<>();
        for (Unit template : unitList) {
            if (template != null && template.getCost() > 0 && template.getCost() <= maxPoints) {
                candidates.add(template);
            }
        }
        List<Queue<Unit>> blocks = new ArrayList<>();
        int size = POSITIONS.size();
        for (int start = 0; start < candidates.size(); start += size) {
            List<Unit> block = candidates.subList(start, Math.min(start + size, candidates.size()));
            block.sort(GeneratePresetImpl::compareEfficiency);
            blocks.add(new ArrayDeque<>(block));
        }
        return blocks;
    }

    private static Unit nextCandidate(List<Queue<Unit>> blocks, int remaining, Map<String, Integer> counts) {
        if (blocks.size() == 1) {
            return blocks.get(0).poll();
        }
        Queue<Unit> best = null;
        for (Queue<Unit> block : blocks) {
            // Бюджет и свободные места для каждого типа только убывают.
            Unit head = block.peek();
            while (head != null && (head.getCost() > remaining
                    || counts.getOrDefault(head.getUnitType(), 0) >= TYPE_LIMIT)) {
                block.remove();
                head = block.peek();
            }
            // При равенстве сохраняем первый блок в исходном порядке.
            if (head != null && (best == null || compareEfficiency(head, best.element()) < 0)) {
                best = block;
            }
        }
        return best == null ? null : best.remove();
    }

    // Сравниваем дроби без округления. Произведение двух int помещается в long.
    private static int compareEfficiency(Unit a, Unit b) {
        int attack = Long.compare((long) b.getBaseAttack() * a.getCost(),
                (long) a.getBaseAttack() * b.getCost());
        if (attack != 0) {
            return attack;
        }
        int health = Long.compare((long) b.getHealth() * a.getCost(), (long) a.getHealth() * b.getCost());
        return health != 0 ? health : Integer.compare(b.getBaseAttack(), a.getBaseAttack());
    }

    private static Unit recruit(Unit template, int number, Edge cell) {
        String type = template.getUnitType();
        return new Unit(type + " " + number, type, template.getHealth(), template.getBaseAttack(),
                template.getCost(), template.getAttackType(), copyBonuses(template.getAttackBonuses()),
                copyBonuses(template.getDefenceBonuses()), cell.getX(), cell.getY());
    }

    private static Map<String, Double> copyBonuses(Map<String, Double> bonuses) {
        return bonuses == null ? new HashMap<>() : new HashMap<>(bonuses);
    }

    private static List<Edge> deploymentOrder() {
        int front = Battlefield.DEPLOYMENT_COLUMNS - 1;
        List<Edge> cells = new ArrayList<>();
        // Оставляем проход в каждой тройке клеток, чтобы второй ряд мог выйти по диагонали.
        for (int y = 0; y < Battlefield.HEIGHT; y++) {
            if (y % 3 != 1) {
                cells.add(new Edge(front, y));
            }
            cells.add(new Edge(front - 1, y));
        }
        for (int y = 1; y < Battlefield.HEIGHT; y += 3) {
            cells.add(new Edge(front, y));
        }
        // Стрелки занимают клетки с конца списка, за спинами бойцов ближнего боя.
        for (int y = Battlefield.HEIGHT - 1; y >= 0; y--) {
            cells.add(new Edge(0, y));
        }
        return List.copyOf(cells);
    }
}
