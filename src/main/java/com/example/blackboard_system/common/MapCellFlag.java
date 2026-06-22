package com.example.blackboard_system.common;

public final class MapCellFlag {

    public static final int UNKNOWN = 0;
    public static final int EXPLORED = 1 << 0;
    public static final int OBSTACLE = 1 << 1;
    public static final int OCCUPIED = 1 << 2;
    public static final int ASSIGNED = 1 << 3;
    public static final int FRONTIER = 1 << 4;

    private MapCellFlag() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static boolean hasFlag(int value, int flag) {
        return (value & flag) == flag;
    }

    public static int addFlag(int value, int flag) {
        return value | flag;
    }

    public static int removeFlag(int value, int flag) {
        return value & ~flag;
    }

    public static boolean isUnknown(int value) {
        return value == UNKNOWN;
    }
}
