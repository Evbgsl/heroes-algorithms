package com.heroes_task.programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;
import com.battle.heroes.army.programs.UnitTargetPathFinder;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;

public class UnitTargetPathFinderImpl implements UnitTargetPathFinder {

    private static final int WIDTH = 27;
    private static final int HEIGHT = 21;

    // 8 направлений (включая диагонали)
    private static final int[] DX = {-1, -1, -1, 0, 0, 1, 1, 1};
    private static final int[] DY = {-1, 0, 1, -1, 1, -1, 0, 1};

    @Override
    public List<Edge> getTargetPath(Unit attackUnit, Unit targetUnit, List<Unit> existingUnitList) {
        if (attackUnit == null || targetUnit == null) return List.of();

        int sx = attackUnit.getxCoordinate();
        int sy = attackUnit.getyCoordinate();
        int tx = targetUnit.getxCoordinate();
        int ty = targetUnit.getyCoordinate();

        if (sx == tx && sy == ty) {
            return List.of(new Edge(sx, sy));
        }

        boolean[][] blocked = new boolean[WIDTH][HEIGHT];
        if (existingUnitList != null) {
            for (Unit u : existingUnitList) {
                if (u == null || !u.isAlive()) continue;

                int x = u.getxCoordinate();
                int y = u.getyCoordinate();
                if (!inBounds(x, y)) continue;

                // Старт и цель не блокируем
                if ((x == sx && y == sy) || (x == tx && y == ty)) continue;

                blocked[x][y] = true;
            }
        }

        int[][] dist = new int[WIDTH][HEIGHT];
        for (int x = 0; x < WIDTH; x++) {
            Arrays.fill(dist[x], -1);
        }

        Edge[][] parent = new Edge[WIDTH][HEIGHT];
        ArrayDeque<Edge> q = new ArrayDeque<>();

        dist[sx][sy] = 0;
        q.add(new Edge(sx, sy));

        while (!q.isEmpty()) {
            Edge cur = q.poll();
            int cx = cur.getX();
            int cy = cur.getY();

            if (cx == tx && cy == ty) break;

            for (int i = 0; i < 8; i++) {
                int nx = cx + DX[i];
                int ny = cy + DY[i];

                if (!inBounds(nx, ny)) continue;
                if (blocked[nx][ny]) continue;
                if (dist[nx][ny] != -1) continue;

                dist[nx][ny] = dist[cx][cy] + 1;
                parent[nx][ny] = cur;
                q.add(new Edge(nx, ny));
            }
        }

        if (dist[tx][ty] == -1) return List.of();

        LinkedList<Edge> path = new LinkedList<>();
        Edge cur = new Edge(tx, ty);
        path.addFirst(cur);

        while (!(cur.getX() == sx && cur.getY() == sy)) {
            Edge p = parent[cur.getX()][cur.getY()];
            if (p == null) return List.of(); // защита от “невозможно, но бывает”
            cur = p;
            path.addFirst(cur);
        }

        return path;
    }

    private boolean inBounds(int x, int y) {
        return x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT;
    }
}
