package com.example.blackboard_system.service;

import com.example.blackboard_system.blackboard.BlackboardService;
import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.common.MapCellFlag;
import com.example.blackboard_system.controller.SystemController;
import com.example.blackboard_system.domain.ConflictRecord;
import com.example.blackboard_system.domain.MapState;
import com.example.blackboard_system.domain.NavigationPlan;
import com.example.blackboard_system.domain.NavigationRequest;
import com.example.blackboard_system.domain.RobotInitDTO;
import com.example.blackboard_system.domain.RobotState;
import com.example.blackboard_system.domain.SimulationInitRequest;
import com.example.blackboard_system.domain.SimulationStateViewDTO;
import com.example.blackboard_system.domain.TaskInfo;
import com.example.blackboard_system.enums.RobotCommand;
import com.example.blackboard_system.enums.RobotStatus;
import com.example.blackboard_system.view.ViewDTOAssembler;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class SimulationServiceImpl implements SimulationService {

    private static final int DEFAULT_WIDTH = 10;
    private static final int DEFAULT_HEIGHT = 10;
    private static final int DEFAULT_SENSOR_RADIUS = 1;

    private final BlackboardService blackboardService;
    private final SystemController systemController;
    private final ViewDTOAssembler viewDTOAssembler;
    private final FrontierService frontierService;
    private final SimulationRuntimeService simulationRuntimeService;

    public SimulationServiceImpl(BlackboardService blackboardService, SystemController systemController, ViewDTOAssembler viewDTOAssembler, FrontierService frontierService, SimulationRuntimeService simulationRuntimeService) {
        this.blackboardService = blackboardService;
        this.systemController = systemController;
        this.viewDTOAssembler = viewDTOAssembler;
        this.frontierService = frontierService;
        this.simulationRuntimeService = simulationRuntimeService;
    }

    @Override
    public void init(SimulationInitRequest request) {
        SimulationInitRequest safeRequest = request == null ? new SimulationInitRequest() : request;
        int width = safeRequest.getWidth() > 0 ? safeRequest.getWidth() : DEFAULT_WIDTH;
        int height = safeRequest.getHeight() > 0 ? safeRequest.getHeight() : DEFAULT_HEIGHT;
        long now = System.currentTimeMillis();

        blackboardService.clearTestData();
        simulationRuntimeService.reset();
        List<RobotInitDTO> robots = resolveInitialRobots(safeRequest, width, height);
        int sensorRadius = safeRequest.getSensorRadius() > 0 ? safeRequest.getSensorRadius() : DEFAULT_SENSOR_RADIUS;
        MapState groundTruthMap = buildGroundTruthMap(width, height, safeRequest.getObstacles(), now);
        MapState mapState = buildKnownMapState(width, height, groundTruthMap, robots, sensorRadius, now);
        blackboardService.saveGroundTruthMap(groundTruthMap);
        blackboardService.saveMapState(mapState);
        frontierService.recomputeFrontiers(mapState);

        int fallbackPriority = 1;
        for (RobotInitDTO robotInit : robots) {
            if (robotInit == null || robotInit.getPosition() == null) {
                continue;
            }
            Integer configuredPriority = robotInit.getPriority();
            int priority = fallbackPriority;
            if (configuredPriority != null) {
                priority = configuredPriority;
            }
            RobotState robot = new RobotState(
                    resolveRobotId(robotInit, fallbackPriority),
                    copyPosition(robotInit.getPosition()),
                    null,
                    null,
                    new ArrayList<>(),
                    RobotStatus.IDLE,
                    RobotCommand.NONE,
                    priority,
                    0,
                    now
            );
            fallbackPriority++;
            blackboardService.saveRobot(robot);
        }

        viewDTOAssembler.assembleAndSave();
        systemController.tick();
    }

    @Override
    public void tick() {
        systemController.tick();
    }

    @Override
    public SimulationStateViewDTO getView() {
        SimulationStateViewDTO viewDTO = blackboardService.getLatestViewState();
        if (viewDTO == null) {
            return viewDTOAssembler.assembleAndSave();
        }
        return viewDTO;
    }

    @Override
    public List<RobotState> getRobots() {
        return blackboardService.getAllRobots();
    }

    @Override
    public List<TaskInfo> getTasks() {
        return blackboardService.getAllTasks();
    }

    @Override
    public List<ConflictRecord> getConflicts() {
        return blackboardService.getRecentConflicts(50);
    }

    @Override
    public List<NavigationRequest> getNavigationRequests() {
        return blackboardService.getAllNavigationRequests();
    }

    @Override
    public List<NavigationPlan> getNavigationPlans() {
        return blackboardService.getAllNavigationPlans();
    }

    private MapState buildGroundTruthMap(int width, int height, List<GridPosition> obstacles, long now) {
        int[][] flags = new int[width][height];
        double[][] elevation = new double[width][height];
        for (GridPosition obstacle : nullSafe(obstacles)) {
            if (inBounds(obstacle, width, height)) {
                flags[obstacle.getX()][obstacle.getY()] = MapCellFlag.addFlag(
                        flags[obstacle.getX()][obstacle.getY()], MapCellFlag.OBSTACLE);
            }
        }
        return new MapState(width, height, flags, elevation, 1L, now);
    }

    private MapState buildKnownMapState(int width, int height, MapState groundTruthMap, List<RobotInitDTO> robots, int sensorRadius, long now) {
        int[][] flags = new int[width][height];
        double[][] elevation = new double[width][height];
        int[][] groundTruthFlags = groundTruthMap == null ? null : groundTruthMap.getFlags();

        int radius = Math.max(0, sensorRadius);
        for (RobotInitDTO robot : robots == null ? Collections.<RobotInitDTO>emptyList() : robots) {
            if (robot != null && robot.getPosition() != null) {
                markExploredAround(flags, groundTruthFlags, width, height, robot.getPosition(), radius);
            }
        }

        return new MapState(width, height, flags, elevation, 1L, now);
    }

    private void markExploredAround(int[][] knownFlags, int[][] groundTruthFlags, int width, int height, GridPosition center, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                int x = center.getX() + dx;
                int y = center.getY() + dy;
                if (x < 0 || y < 0 || x >= width || y >= height) {
                    continue;
                }
                if (groundTruthFlags != null
                        && MapCellFlag.hasFlag(groundTruthFlags[x][y], MapCellFlag.OBSTACLE)) {
                    knownFlags[x][y] = MapCellFlag.addFlag(knownFlags[x][y], MapCellFlag.EXPLORED);
                    knownFlags[x][y] = MapCellFlag.addFlag(knownFlags[x][y], MapCellFlag.OBSTACLE);
                } else {
                    knownFlags[x][y] = MapCellFlag.addFlag(knownFlags[x][y], MapCellFlag.EXPLORED);
                }
            }
        }
    }

    private List<RobotInitDTO> resolveInitialRobots(SimulationInitRequest request, int width, int height) {
        if (request.getRobots() != null) {
            return request.getRobots();
        }
        if (request.getRobotCount() != null && request.getRobotCount() > 0) {
            return generateDefaultRobots(request.getRobotCount(), width, height, request.getObstacles());
        }
        if (isEmptyInitRequest(request)) {
            return defaultRobots();
        }
        return Collections.emptyList();
    }

    private String resolveRobotId(RobotInitDTO robotInit, int index) {
        if (robotInit.getRobotId() != null && !robotInit.getRobotId().isBlank()) {
            return robotInit.getRobotId();
        }
        return String.format("robot_%02d", index);
    }

    private boolean isEmptyInitRequest(SimulationInitRequest request) {
        return request.getWidth() <= 0
                && request.getHeight() <= 0
                && request.getSensorRadius() <= 0
                && request.getRobotCount() == null
                && request.getRobots() == null
                && request.getObstacles() == null
                && request.getTargets() == null;
    }

    private List<RobotInitDTO> generateDefaultRobots(int robotCount, int width, int height, List<GridPosition> obstacles) {
        List<RobotInitDTO> robots = new ArrayList<>();
        int priority = 1;
        for (int y = 0; y < height && robots.size() < robotCount; y++) {
            for (int x = 0; x < width && robots.size() < robotCount; x++) {
                GridPosition position = new GridPosition(x, y);
                if (containsPosition(obstacles, position)) {
                    continue;
                }
                RobotInitDTO robot = new RobotInitDTO();
                robot.setRobotId(String.format("robot_%02d", robots.size() + 1));
                robot.setPosition(position);
                robot.setPriority(priority);
                robots.add(robot);
                priority++;
            }
        }
        return robots;
    }

    private boolean containsPosition(List<GridPosition> positions, GridPosition target) {
        for (GridPosition position : nullSafe(positions)) {
            if (position != null && position.getX() == target.getX() && position.getY() == target.getY()) {
                return true;
            }
        }
        return false;
    }

    private List<RobotInitDTO> defaultRobots() {
        RobotInitDTO robot01 = new RobotInitDTO();
        robot01.setRobotId("robot_01");
        robot01.setPosition(new GridPosition(0, 0));
        robot01.setPriority(1);

        RobotInitDTO robot02 = new RobotInitDTO();
        robot02.setRobotId("robot_02");
        robot02.setPosition(new GridPosition(1, 0));
        robot02.setPriority(2);

        return List.of(robot01, robot02);
    }

    private List<GridPosition> nullSafe(List<GridPosition> positions) {
        return positions == null ? Collections.emptyList() : positions;
    }

    private boolean inBounds(GridPosition position, int width, int height) {
        return position != null && position.getX() >= 0 && position.getY() >= 0 && position.getX() < width && position.getY() < height;
    }

    private GridPosition copyPosition(GridPosition position) {
        return new GridPosition(position.getX(), position.getY());
    }
}
