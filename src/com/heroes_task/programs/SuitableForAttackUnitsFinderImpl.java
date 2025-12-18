package com.heroes_task.programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.SuitableForAttackUnitsFinder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SuitableForAttackUnitsFinderImpl implements SuitableForAttackUnitsFinder {

    @Override
    public List<Unit> getSuitableUnits(List<List<Unit>> unitsByRow, boolean isLeftArmyTarget) {
        List<Unit> result = new ArrayList<>();
        if (unitsByRow == null || unitsByRow.isEmpty()) return result;

        // Если атакуем левую армию: прикрытие "слева" (y-1), иначе "справа" (y+1)
        int dy = isLeftArmyTarget ? -1 : +1;

        for (List<Unit> row : unitsByRow) {
            if (row == null || row.isEmpty()) continue;

            // Занятые клетки считаем только по ЖИВЫМ юнитам
            Set<Long> occupied = new HashSet<>(row.size() * 2);
            for (Unit u : row) {
                if (u == null || !u.isAlive()) continue;
                occupied.add(pack(u.getxCoordinate(), u.getyCoordinate()));
            }

            // Юнит подходит, если клетка "прикрытия" свободна
            for (Unit u : row) {
                if (u == null || !u.isAlive()) continue;

                int x = u.getxCoordinate();
                int y = u.getyCoordinate();
                int coverY = y + dy;

                if (!occupied.contains(pack(x, coverY))) {
                    result.add(u);
                }
            }
        }

        return result;
    }

    private long pack(int x, int y) {
        return (((long) x) << 32) ^ (y & 0xffffffffL);
    }
}
