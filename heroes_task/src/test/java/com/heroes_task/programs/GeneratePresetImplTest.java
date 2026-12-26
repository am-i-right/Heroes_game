package com.heroes_task.programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeneratePresetImplTest {
    private static final int CAPACITY = Battlefield.HEIGHT * Battlefield.DEPLOYMENT_COLUMNS;
    private final GeneratePresetImpl generator = new GeneratePresetImpl();

    @Test
    void gameRosterReachesMaximumAttackAndHealthWithin1500Points() {
        List<Unit> roster = List.of(
                new Unit("Archer", "Archer", 10, 2, 20, "Ranged combat", Map.of(), Map.of(), 0, 0),
                melee("Pikeman", 15, 3, 30),
                melee("Swordsman", 20, 4, 40),
                melee("Knight", 30, 5, 50));

        Army army = assertMatchesStableSort(roster, 1500);
        List<Unit> units = army.getUnits();

        assertEquals(42, units.size());
        assertEquals(1500, army.getPoints());
        assertEquals(army.getPoints(), units.stream().mapToInt(Unit::getCost).sum());
        assertEquals(150, units.stream().mapToInt(Unit::getBaseAttack).sum());
        assertEquals(805, units.stream().mapToInt(Unit::getHealth).sum());
        assertEquals(Map.of("Knight", 11L, "Swordsman", 11L, "Pikeman", 11L, "Archer", 9L),
                units.stream().collect(Collectors.groupingBy(Unit::getUnitType, Collectors.counting())));
        assertTrue(units.stream().allMatch(Unit::isAlive));
        assertTrue(units.stream().filter(u -> u.getUnitType().equals("Archer"))
                .allMatch(u -> u.getxCoordinate() == 0));
        assertTrue(units.stream().filter(u -> !u.getUnitType().equals("Archer"))
                .allMatch(u -> u.getxCoordinate() > 0));
    }

    @Test
    void selectionMatchesStableSortAroundBlockBoundaries() {
        for (int size : List.of(CAPACITY - 1, CAPACITY, CAPACITY + 1, 4 * CAPACITY + 5)) {
            List<Unit> roster = IntStream.range(0, size)
                    .mapToObj(i -> melee("Type" + (i % 9), 10 + i % 23, 1 + i % 7, 3 + i % 11))
                    .toList();
            for (int budget : List.of(0, 7, 100, 1000)) {
                assertMatchesStableSort(roster, budget);
            }
        }
    }

    @Test
    void oneRecruitCanComeFromTheLastOfThousandsOfTemplates() {
        List<Unit> roster = IntStream.rangeClosed(1, 5_000)
                .mapToObj(i -> melee("Type" + i, 10, i, 5))
                .toList();

        Army army = assertMatchesStableSort(roster, 5);

        assertEquals(1, army.getUnits().size());
        assertEquals("Type5000", army.getUnits().get(0).getUnitType());
    }

    @Test
    void exactTiesAcrossBlocksPreferTheEarlierTemplate() {
        List<Unit> roster = new ArrayList<>(Collections.nCopies(CAPACITY - 1, melee("Weak", 5, 1, 5)));
        roster.add(melee("First", 10, 5, 5));
        roster.add(melee("Second", 10, 5, 5));

        Army army = assertMatchesStableSort(roster, 5);

        assertEquals("First", army.getUnits().get(0).getUnitType());
    }

    @Test
    void exhaustedTypesAndUnaffordableTemplatesDoNotHideACheapTail() {
        List<Unit> roster = new ArrayList<>();
        for (int i = 0; i < 2 * CAPACITY; i++) {
            roster.add(i % 2 == 0 ? melee("Limited", 10, 10, 5) : melee("Expensive", 10, 9, 10));
        }
        roster.add(melee("Cheap", 5, 1, 4));

        Army army = assertMatchesStableSort(roster, 11 * 5 + 8);

        assertEquals(13, army.getUnits().size());
        assertEquals("Cheap", army.getUnits().get(12).getUnitType());
        assertEquals(63, army.getPoints());
    }

    @Test
    void attackPerPointComesFirstAndHealthPerPointBreaksTies() {
        Unit tank = melee("Tank", 100, 4, 5);
        Unit heavy = melee("Heavy", 5, 10, 10);
        Unit light = melee("Light", 4, 5, 5);

        Army army = generator.generate(List.of(tank, heavy, light), 10);

        assertEquals(List.of("Light", "Light"), army.getUnits().stream().map(Unit::getUnitType).toList());
    }

    @Test
    void comparesRatiosWhoseCrossProductsDifferByOne() {
        Unit better = melee("A", 1, 2_000_000_000, 2_000_000_001);
        Unit worse = melee("B", 20, 1_999_999_999, 2_000_000_000);

        Army army = generator.generate(List.of(worse, better), Integer.MAX_VALUE);

        assertEquals("A", army.getUnits().get(0).getUnitType());
        assertEquals(better.getCost(), army.getPoints());
    }

    @Test
    void cheaperUnitsUseTheRemainingBudgetWithoutExceedingIt() {
        Army army = generator.generate(List.of(melee("A", 5, 6, 5), melee("B", 5, 3, 3)), 14);

        assertEquals(List.of("A", "A", "B"), army.getUnits().stream().map(Unit::getUnitType).toList());
        assertEquals(13, army.getPoints());
    }

    @Test
    void duplicateTemplatesShareALimitAndEachRecruitHasIndependentState() {
        Unit original = new Unit("Template", "Knight", 30, 5, 50, "Close combat",
                Map.of("Pikeman", 1.5), Map.of("Archer", 0.1), 8, 8);

        Army army = generator.generate(List.of(original, original), 1500);
        Unit first = army.getUnits().get(0);
        Unit second = army.getUnits().get(1);

        assertEquals(11, army.getUnits().size());
        assertEquals(550, army.getPoints());
        assertNotSame(original, first);
        assertNotSame(first, second);
        assertEquals(original.getAttackBonuses(), first.getAttackBonuses());
        assertEquals(original.getDefenceBonuses(), first.getDefenceBonuses());
        assertNotSame(original.getAttackBonuses(), first.getAttackBonuses());
        assertNotSame(first.getDefenceBonuses(), second.getDefenceBonuses());
        assertEquals(8, original.getxCoordinate());
    }

    @Test
    void deploymentStopsAtTheLastAvailableCell() {
        List<Unit> types = IntStream.range(0, 8).mapToObj(i -> melee("Type" + i, 5, 1, 1)).toList();

        Army army = generator.generate(types, 1000);

        assertEquals(63, army.getUnits().size());
        assertEquals(63, army.getPoints());
        assertUniquePlacement(army.getUnits());
    }

    @Test
    void missingOrUnaffordableCandidatesProduceAnEmptyArmy() {
        Unit knight = melee("Knight", 30, 5, 50);
        assertTrue(generator.generate(List.of(), 1500).getUnits().isEmpty());
        assertTrue(generator.generate(List.of(knight), 0).getUnits().isEmpty());
        Army army = generator.generate(List.of(knight, melee("Invalid", 1, 1, 0)), 49);
        assertTrue(army.getUnits().isEmpty());
        assertEquals(0, army.getPoints());
    }

    // Эталон сортирует список целиком и добавляет по одному бойцу.
    private Army assertMatchesStableSort(List<Unit> roster, int budget) {
        List<Unit> sorted = new ArrayList<>(roster);
        sorted.sort((a, b) -> {
            int attack = Long.compare((long) b.getBaseAttack() * a.getCost(),
                    (long) a.getBaseAttack() * b.getCost());
            if (attack != 0) {
                return attack;
            }
            int health = Long.compare((long) b.getHealth() * a.getCost(), (long) a.getHealth() * b.getCost());
            return health != 0 ? health : Integer.compare(b.getBaseAttack(), a.getBaseAttack());
        });
        List<Unit> expected = new ArrayList<>();
        Map<String, Integer> counts = new HashMap<>();
        int remaining = budget;
        for (Unit template : sorted) {
            String type = template.getUnitType();
            while (remaining >= template.getCost() && expected.size() < CAPACITY
                    && counts.getOrDefault(type, 0) < 11) {
                expected.add(template);
                counts.merge(type, 1, Integer::sum);
                remaining -= template.getCost();
            }
        }

        List<Unit> input = new ArrayList<>(roster);
        Army actual = generator.generate(input, budget);
        assertEquals(roster, input);
        assertEquals(budget - remaining, actual.getPoints());
        assertEquals(expected.size(), actual.getUnits().size());
        for (int i = 0; i < expected.size(); i++) {
            Unit template = expected.get(i);
            Unit recruit = actual.getUnits().get(i);
            assertEquals(template.getUnitType(), recruit.getUnitType());
            assertEquals(template.getCost(), recruit.getCost());
            assertEquals(template.getBaseAttack(), recruit.getBaseAttack());
            assertEquals(template.getHealth(), recruit.getHealth());
        }
        assertUniquePlacement(actual.getUnits());
        return actual;
    }

    private void assertUniquePlacement(List<Unit> units) {
        Set<String> names = new HashSet<>();
        Set<Integer> cells = new HashSet<>();
        for (Unit unit : units) {
            int x = unit.getxCoordinate();
            int y = unit.getyCoordinate();
            assertTrue(names.add(unit.getName()));
            assertTrue(x >= 0 && x <= 2 && y >= 0 && y <= 20);
            assertTrue(cells.add(x * 21 + y));
        }
    }

    private Unit melee(String type, int health, int attack, int cost) {
        return new Unit(type, type, health, attack, cost, "Close combat", Map.of(), Map.of(), 0, 0);
    }
}
