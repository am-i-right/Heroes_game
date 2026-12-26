import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.computer.ComputerKnightProgram;
import com.battle.heroes.army.programs.user.UserSwordsmanProgram;
import com.battle.heroes.loader.ClassLoader;
import com.battle.heroes.util.GameSpeedUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Запускается без графики с исходным JAR игры и её загрузчиком плагинов. */
public class GameSmokeTest {
    public static void main(String[] args) throws Exception {
        var generator = ClassLoader.getGeneratePreset();
        var targets = ClassLoader.getSuitableForAttackUnitsFinder();
        var paths = ClassLoader.getUnitTargetPathFinder();
        var battle = ClassLoader.getSimulateBattle();

        Unit template = new Unit("Knight", "Knight", 30, 5, 50, "Close combat",
                Map.of(), Map.of(), 0, 0);
        Army computer = generator.generate(List.of(template), 50);
        Unit knight = computer.getUnits().get(0);
        Unit sword = new Unit("Swordsman 1", "Swordsman", 20, 4, 40, "Close combat",
                Map.of(), Map.of(), 24, 10);
        Army player = new Army(List.of(sword));
        GameSpeedUtil speed = new GameSpeedUtil(0);
        sword.setProgram(new UserSwordsmanProgram(sword, player, computer, speed, targets, paths));
        knight.setProgram(new ComputerKnightProgram(knight, computer, player, speed, targets, paths));

        // Внедряем лог так же, как GameScreen.
        List<Unit> turns = new ArrayList<>();
        PrintBattleLog log = (attacker, target) -> {
            if (target != (attacker == sword ? knight : sword)) {
                throw new AssertionError("Атака не достигла цели");
            }
            turns.add(attacker);
        };
        var field = battle.getClass().getDeclaredField("printBattleLog");
        field.setAccessible(true);
        field.set(battle, log);
        battle.simulate(player, computer);

        if (!turns.equals(List.of(sword, knight, sword, knight, sword, knight, sword, knight))
                || !knight.isAlive() || knight.getHealth() != 14 || sword.isAlive() || sword.getHealth() != 0) {
            throw new AssertionError("Неверный результат поединка или порядок ходов");
        }
        System.out.println("Отработали все четыре интерфейса. За 4 раунда всадник победил с 14 HP.");
    }
}
