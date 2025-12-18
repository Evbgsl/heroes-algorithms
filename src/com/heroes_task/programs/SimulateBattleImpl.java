package com.heroes_task.programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.SimulateBattle;

import java.util.*;


public class SimulateBattleImpl implements SimulateBattle {

    private PrintBattleLog printBattleLog;

    private enum Side { PLAYER, COMPUTER }

    @Override
    public void simulate(Army playerArmy, Army computerArmy) throws InterruptedException {
        if (playerArmy == null || computerArmy == null) return;

        // Сопоставление "юнит -> чья сторона" (identity, потому что equals() может быть не переопределён)
        IdentityHashMap<Unit, Side> sideOf = new IdentityHashMap<>();
        initSides(sideOf, playerArmy, Side.PLAYER);
        initSides(sideOf, computerArmy, Side.COMPUTER);

        // Счётчики живых: один раз посчитали, дальше обновляем только при факте смерти
        int alivePlayer = countAlive(playerArmy);
        int aliveComputer = countAlive(computerArmy);

        // Чтобы не декрементить живых по два раза
        IdentityHashMap<Unit, Boolean> wasAlive = new IdentityHashMap<>();
        initAliveState(wasAlive, playerArmy);
        initAliveState(wasAlive, computerArmy);

        while (alivePlayer > 0 && aliveComputer > 0) {

            RoundQueues queues = new RoundQueues(playerArmy, computerArmy);

            // Кто ходит первым в раунде: у кого сильнейшая атака среди живых
            Side lastMoved = null;

            while ((queues.hasNext(Side.PLAYER) || queues.hasNext(Side.COMPUTER))
                    && alivePlayer > 0 && aliveComputer > 0) {

                Side nextSide = chooseNextSide(queues, lastMoved);
                Unit attacker = queues.pollNext(nextSide);
                if (attacker == null) {
                    // На всякий случай: если очередь пустая, попробуем другую сторону
                    nextSide = (nextSide == Side.PLAYER) ? Side.COMPUTER : Side.PLAYER;
                    attacker = queues.pollNext(nextSide);
                    if (attacker == null) break;
                }

                lastMoved = nextSide;

                // Ход: атакуем, логируем, обновляем смерти и очереди
                Unit target = doTurn(attacker);
                if (target != null) {
                    // Убираем погибших из очередей СРАЗУ, как требует ТЗ
                    alivePlayer = handlePossibleDeath(attacker, sideOf, wasAlive, alivePlayer, aliveComputer, queues)[0];
                    aliveComputer = handlePossibleDeath(attacker, sideOf, wasAlive, alivePlayer, aliveComputer, queues)[1];

                    alivePlayer = handlePossibleDeath(target, sideOf, wasAlive, alivePlayer, aliveComputer, queues)[0];
                    aliveComputer = handlePossibleDeath(target, sideOf, wasAlive, alivePlayer, aliveComputer, queues)[1];
                } else {
                    // Даже если target == null, атакующий всё равно "походил" (мы его уже вытащили из очереди).
                    // Смерть атакующего (если вдруг) всё равно проверим:
                    int[] ac = handlePossibleDeath(attacker, sideOf, wasAlive, alivePlayer, aliveComputer, queues);
                    alivePlayer = ac[0];
                    aliveComputer = ac[1];
                }
            }
        }
    }

    /**
     * Делает один ход. Возвращает цель атаки или null.
     * Лог печатается после атаки (чтобы отразить изменения).
     */
    private Unit doTurn(Unit unit) throws InterruptedException {
        if (unit == null || !unit.isAlive()) return null;

        Unit target = unit.getProgram().attack();
        if (target == null) return null;

        if (printBattleLog != null) {
            printBattleLog.printBattleLog(unit, target);
        }
        return target;
    }

    private void initSides(IdentityHashMap<Unit, Side> sideOf, Army army, Side side) {
        if (army == null || army.getUnits() == null) return;
        for (Unit u : army.getUnits()) {
            if (u != null) sideOf.put(u, side);
        }
    }

    private int countAlive(Army army) {
        if (army == null || army.getUnits() == null) return 0;
        int c = 0;
        for (Unit u : army.getUnits()) {
            if (u != null && u.isAlive()) c++;
        }
        return c;
    }

    private void initAliveState(IdentityHashMap<Unit, Boolean> wasAlive, Army army) {
        if (army == null || army.getUnits() == null) return;
        for (Unit u : army.getUnits()) {
            if (u != null) wasAlive.put(u, u.isAlive());
        }
    }

    /**
     * Если unit перешёл из alive -> dead, обновляем счётчики и удаляем из очередей.
     * Возвращает массив: [alivePlayer, aliveComputer].
     */
    private int[] handlePossibleDeath(
            Unit unit,
            IdentityHashMap<Unit, Side> sideOf,
            IdentityHashMap<Unit, Boolean> wasAlive,
            int alivePlayer,
            int aliveComputer,
            RoundQueues queues
    ) {
        if (unit == null) return new int[]{alivePlayer, aliveComputer};

        Boolean prevAlive = wasAlive.get(unit);
        boolean nowAlive = unit.isAlive();

        // Если не знаем (юнит не из списков) или он уже считался мёртвым, ничего не делаем
        if (prevAlive == null || !prevAlive) return new int[]{alivePlayer, aliveComputer};

        if (!nowAlive) {
            // Зафиксировали смерть один раз
            wasAlive.put(unit, false);

            Side s = sideOf.get(unit);
            if (s == Side.PLAYER) alivePlayer--;
            else if (s == Side.COMPUTER) aliveComputer--;

            // "Исключаются из очередей в момент смерти"
            queues.removeIfPresent(unit);
        }

        return new int[]{alivePlayer, aliveComputer};
    }

    /**
     * Выбор следующей стороны:
     * - если одна очередь пуста, ходит другая
     * - иначе стараемся чередовать ходы (после PLAYER -> COMPUTER и наоборот)
     * - но если у "следующей по очереди" очередь пуста, ходит доступная
     * - старт раунда (lastMoved == null): у кого сильнее текущий топ по атаке
     */
    private Side chooseNextSide(RoundQueues queues, Side lastMoved) {
        boolean p = queues.hasNext(Side.PLAYER);
        boolean c = queues.hasNext(Side.COMPUTER);

        if (p && !c) return Side.PLAYER;
        if (!p && c) return Side.COMPUTER;
        if (!p) return Side.PLAYER; // оба пусты, неважно

        if (lastMoved == null) {
            int topP = queues.peekTopAttack(Side.PLAYER);
            int topC = queues.peekTopAttack(Side.COMPUTER);
            return (topC >= topP) ? Side.COMPUTER : Side.PLAYER;
        }

        Side desired = (lastMoved == Side.PLAYER) ? Side.COMPUTER : Side.PLAYER;
        return queues.hasNext(desired) ? desired : lastMoved;
    }

    /**
     * Очереди раунда: TreeSet даёт
     * - взять сильнейшего: O(1) (first())
     * - удалить по смерти: O(log n)
     */
    private static final class RoundQueues {

        private final NavigableSet<Unit> playerQ;
        private final NavigableSet<Unit> computerQ;

        private static final Comparator<Unit> BY_ATTACK_DESC_THEN_ID = (a, b) -> {
            // больше атака -> раньше
            int cmp = Integer.compare(b.getBaseAttack(), a.getBaseAttack());
            if (cmp != 0) return cmp;
            // tie-breaker, чтобы TreeSet не сжирал "равных" по атаке юнитов
            return Integer.compare(System.identityHashCode(a), System.identityHashCode(b));
        };

        RoundQueues(Army playerArmy, Army computerArmy) {
            playerQ = new TreeSet<>(BY_ATTACK_DESC_THEN_ID);
            computerQ = new TreeSet<>(BY_ATTACK_DESC_THEN_ID);

            addAlive(playerQ, playerArmy);
            addAlive(computerQ, computerArmy);
        }

        private void addAlive(NavigableSet<Unit> q, Army army) {
            if (army == null || army.getUnits() == null) return;
            for (Unit u : army.getUnits()) {
                if (u != null && u.isAlive()) q.add(u);
            }
        }

        boolean hasNext(Side side) {
            return (side == Side.PLAYER) ? !playerQ.isEmpty() : !computerQ.isEmpty();
        }

        Unit pollNext(Side side) {
            NavigableSet<Unit> q = (side == Side.PLAYER) ? playerQ : computerQ;
            if (q.isEmpty()) return null;

            Unit u = q.pollFirst();
            // Если вдруг он уже мёртв (например, умер ранее в этом же раунде), пропускаем
            while (u != null && !u.isAlive()) {
                if (q.isEmpty()) return null;
                u = q.pollFirst();
            }
            return u;
        }

        int peekTopAttack(Side side) {
            NavigableSet<Unit> q = (side == Side.PLAYER) ? playerQ : computerQ;
            Unit top = q.isEmpty() ? null : q.first();
            return (top == null) ? Integer.MIN_VALUE : top.getBaseAttack();
        }

        void removeIfPresent(Unit unit) {
            if (unit == null) return;
            playerQ.remove(unit);
            computerQ.remove(unit);
        }
    }

    // Если в проекте есть DI/сеттер, оставляем возможность инжектить логгер
    public void setPrintBattleLog(PrintBattleLog printBattleLog) {
        this.printBattleLog = printBattleLog;
    }
}
