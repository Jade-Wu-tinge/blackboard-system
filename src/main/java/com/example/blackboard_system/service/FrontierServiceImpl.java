package com.example.blackboard_system.service;

import com.example.blackboard_system.blackboard.BlackboardService;
import com.example.blackboard_system.common.MapCellFlag;
import com.example.blackboard_system.domain.MapState;
import org.springframework.stereotype.Service;

@Service
public class FrontierServiceImpl implements FrontierService {

    private static final int[][] DIRECTIONS = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private final BlackboardService blackboardService;

    public FrontierServiceImpl(BlackboardService blackboardService) {
        this.blackboardService = blackboardService;
    }

    @Override
    public void recomputeFrontiers(MapState mapState) {
        if (mapState == null || mapState.getFlags() == null) {
            return;
        }

        int[][] flags = mapState.getFlags();
        for (int[] row : flags) {
            if (row == null) {
                continue;
            }
            for (int y = 0; y < row.length; y++) {
                if (MapCellFlag.hasFlag(row[y], MapCellFlag.OBSTACLE)) {
                    continue;
                }
                row[y] = MapCellFlag.removeFlag(row[y], MapCellFlag.FRONTIER);
            }
        }

        for (int x = 0; x < flags.length; x++) {
            if (flags[x] == null) {
                continue;
            }
            for (int y = 0; y < flags[x].length; y++) {
                int value = flags[x][y];
                if (!MapCellFlag.hasFlag(value, MapCellFlag.EXPLORED)
                        || MapCellFlag.hasFlag(value, MapCellFlag.OBSTACLE)
                        || MapCellFlag.hasFlag(value, MapCellFlag.ASSIGNED)) {
                    continue;
                }
                if (hasUnknownNeighbor(mapState, x, y)) {
                    flags[x][y] = MapCellFlag.addFlag(flags[x][y], MapCellFlag.FRONTIER);
                }
            }
        }

        mapState.setMapVersion(mapState.getMapVersion() + 1);
        mapState.setUpdatedAt(System.currentTimeMillis());
        blackboardService.saveMapState(mapState);
    }

    private boolean hasUnknownNeighbor(MapState mapState, int x, int y) {
        for (int[] direction : DIRECTIONS) {
            int nextX = x + direction[0];
            int nextY = y + direction[1];
            if (inBounds(mapState, nextX, nextY) && MapCellFlag.isUnknown(mapState.getFlags()[nextX][nextY])) {
                return true;
            }
        }
        return false;
    }

    private boolean inBounds(MapState mapState, int x, int y) {
        return x >= 0
                && y >= 0
                && x < mapState.getWidth()
                && y < mapState.getHeight()
                && x < mapState.getFlags().length
                && mapState.getFlags()[x] != null
                && y < mapState.getFlags()[x].length;
    }
}
