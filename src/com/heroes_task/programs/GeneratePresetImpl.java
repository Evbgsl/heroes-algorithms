package com.heroes_task.programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;
import com.battle.heroes.army.programs.GeneratePreset;

import java.util.*;

public class GeneratePresetImpl implements GeneratePreset {

    private static final int MAX_PER_TYPE = 11;

    // Зона размещения армии компьютера: 3 колонки слева, высота 21 (0..20)
    private static final int START_X = 0;
    private static final int COLS = 3;
    private static final int HEIGHT = 21;

    // Фиксированный seed, чтобы поведение было воспроизводимым (тесты и отладка)
    private static final long SHUFFLE_SEED = 123L;

    @Override
    public Army generate(List<Unit> unitList, int maxPoints) {
        if (unitList == null || unitList.isEmpty() || maxPoints <= 0) {
            return new Army(Collections.emptyList());
        }

        // Копируем, чтобы не мутировать исходный список
        List<Unit> templates = new ArrayList<>(unitList);

        // Сортируем "по эффективности":
        // 1) attack/cost desc
        // 2) health/cost desc
        templates.sort((a, b) -> {
            int aCost = Math.max(1, a.getCost());
            int bCost = Math.max(1, b.getCost());

            int cmp = Double.compare((double) b.getBaseAttack() / bCost, (double) a.getBaseAttack() / aCost);
            if (cmp != 0) return cmp;

            return Double.compare((double) b.getHealth() / bCost, (double) a.getHealth() / aCost);
        });

        List<Edge> slots = buildSlots();
        Collections.shuffle(slots, new Random(SHUFFLE_SEED));
        int slotIdx = 0;

        List<Unit> result = new ArrayList<>();
        Map<String, Integer> countByType = new HashMap<>();
        int spentPoints = 0;

        // Идея набора: ходим по типам "по кругу", добавляя по 1 юниту, пока возможно.
        boolean added;
        do {
            added = false;

            for (Unit template : templates) {
                String type = baseType(template.getUnitType());
                int used = countByType.getOrDefault(type, 0);

                if (used >= MAX_PER_TYPE) continue;

                int cost = template.getCost();
                if (spentPoints + cost > maxPoints) continue;

                // Нет свободных клеток в зоне размещения
                if (slotIdx >= slots.size()) {
                    return new Army(result);
                }

                Edge pos = slots.get(slotIdx++);
                Unit unit = cloneUnit(template, used + 1, pos.getX(), pos.getY());

                result.add(unit);
                spentPoints += cost;
                countByType.put(type, used + 1);
                added = true;
            }
        } while (added);

        return new Army(result);
    }

    private List<Edge> buildSlots() {
        List<Edge> slots = new ArrayList<>(COLS * HEIGHT);
        for (int x = START_X; x < START_X + COLS; x++) {
            for (int y = 0; y < HEIGHT; y++) {
                slots.add(new Edge(x, y));
            }
        }
        return slots;
    }

    /**
     * Создаёт нового юнита на основе шаблона, задавая имя и координаты.
     * ВАЖНО: unitType должен быть "чистым" (без суффиксов), чтобы UI/текстуры не ломались.
     */
    private Unit cloneUnit(Unit t, int index, int x, int y) {
        String base = baseType(t.getUnitType());

        String name = base + " " + index; // UI ожидает индекс в имени
        String type = base;

        Map<String, Double> map1 = safeCopyMap(tryGetAnyMap(t, true));
        Map<String, Double> map2 = safeCopyMap(tryGetAnyMap(t, false));

        return new Unit(
                name,
                type,
                t.getHealth(),
                t.getBaseAttack(),
                t.getCost(),
                normalizeAttackType(t.getAttackType()),
                map1,
                map2,
                x,
                y
        );
    }

    private String normalizeAttackType(String s) {
        if (s == null) return "";
        return s.trim().replace(' ', '_');
    }

    private String baseType(String unitType) {
        if (unitType == null) return "";
        int i = unitType.indexOf('_');
        return (i >= 0) ? unitType.substring(0, i) : unitType;
    }

    private Map<String, Double> safeCopyMap(Map<String, Double> src) {
        if (src == null || src.isEmpty()) return Map.of();
        return new HashMap<>(src);
    }

    /**
     * В библиотеке могут быть разные имена геттеров на карты модификаторов.
     * Если не нашли ничего подходящего, возвращаем null -> дальше станет Map.of().
     */
    @SuppressWarnings("unchecked")
    private Map<String, Double> tryGetAnyMap(Unit t, boolean first) {
        try {
            String[] candidates = first
                    ? new String[]{"getAttackBonuses", "getAttackModifiers", "getBuffs", "getAttackMap"}
                    : new String[]{"getDefenceBonuses", "getDefenceModifiers", "getDebuffs", "getDefenceMap"};

            for (String m : candidates) {
                try {
                    Object v = t.getClass().getMethod(m).invoke(t);
                    if (v instanceof Map) return (Map<String, Double>) v;
                } catch (NoSuchMethodException ignored) {
                    // пробуем следующий
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
