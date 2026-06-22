package com.example.blackboard_system.navigator.planner;

import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.common.MapCellFlag;
import com.example.blackboard_system.domain.MapState;

public final class MapPlanningRules {

    private MapPlanningRules() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static boolean inBounds(MapState mapState, int x, int y) {
        return mapState != null
                && x >= 0
                && y >= 0
                && x < mapState.getWidth()
                && y < mapState.getHeight();
    }

    public static boolean isObstacle(MapState mapState, int x, int y) {
        if (!inBounds(mapState, x, y)) {
            return true;
        }
        Integer flag = flagAt(mapState, x, y);
        return flag != null && MapCellFlag.hasFlag(flag, MapCellFlag.OBSTACLE);
    }

    public static boolean isBlockedForPlanning(MapState mapState, int x, int y, GridPosition goal) {
        if (isObstacle(mapState, x, y)) {
            return true;
        }
        if (samePosition(x, y, goal)) {
            return false;
        }
        Integer flag = flagAt(mapState, x, y);
        return flag != null && MapCellFlag.isUnknown(flag);
    }

    public static double elevationAt(MapState mapState, int x, int y) {
        if (!inBounds(mapState, x, y) || mapState.getElevation() == null) {
            return 0.0;
        }
        double[][] elevation = mapState.getElevation();
        if (x >= elevation.length || elevation[x] == null || y >= elevation[x].length) {
            return 0.0;
        }
        return elevation[x][y];
    }

    private static Integer flagAt(MapState mapState, int x, int y) {
        if (mapState == null || mapState.getFlags() == null || !inBounds(mapState, x, y)) {
            return null;
        }
        int[][] flags = mapState.getFlags();
        if (x >= flags.length || flags[x] == null || y >= flags[x].length) {
            return null;
        }
        return flags[x][y];
    }

    private static boolean samePosition(int x, int y, GridPosition position) {
        return position != null && x == position.getX() && y == position.getY();
    }
}
