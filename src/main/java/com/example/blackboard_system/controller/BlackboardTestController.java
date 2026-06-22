package com.example.blackboard_system.controller;

import com.example.blackboard_system.blackboard.BlackboardService;
import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.common.MapCellFlag;
import com.example.blackboard_system.domain.MapState;
import com.example.blackboard_system.domain.NavigationPlan;
import com.example.blackboard_system.domain.NavigationRequest;
import com.example.blackboard_system.domain.RobotState;
import com.example.blackboard_system.domain.SimulationStateViewDTO;
import com.example.blackboard_system.domain.SystemEvent;
import com.example.blackboard_system.domain.TaskInfo;
import com.example.blackboard_system.enums.EventType;
import com.example.blackboard_system.enums.RobotCommand;
import com.example.blackboard_system.enums.RobotStatus;
import com.example.blackboard_system.ks.CoordinationRecoveryKS;
import com.example.blackboard_system.ks.TaskPlanningKS;
import com.example.blackboard_system.mock.MockNavigatorKS;
import com.example.blackboard_system.mock.MockRobotAgent;
import com.example.blackboard_system.mq.EventPublisher;
import com.example.blackboard_system.task.strategy.AssignmentDecision;
import com.example.blackboard_system.view.ViewDTOAssembler;
import java.util.ArrayList;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/test")
public class BlackboardTestController {

    private final BlackboardService blackboardService;
    private final EventPublisher eventPublisher;
    private final TaskPlanningKS taskPlanningKS;
    private final CoordinationRecoveryKS coordinationRecoveryKS;
    private final MockNavigatorKS mockNavigatorKS;
    private final MockRobotAgent mockRobotAgent;
    private final SystemController systemController;
    private final ViewDTOAssembler viewDTOAssembler;

    public BlackboardTestController(BlackboardService blackboardService, EventPublisher eventPublisher, TaskPlanningKS taskPlanningKS, CoordinationRecoveryKS coordinationRecoveryKS, MockNavigatorKS mockNavigatorKS, MockRobotAgent mockRobotAgent, SystemController systemController, ViewDTOAssembler viewDTOAssembler) {
        this.blackboardService = blackboardService;
        this.eventPublisher = eventPublisher;
        this.taskPlanningKS = taskPlanningKS;
        this.coordinationRecoveryKS = coordinationRecoveryKS;
        this.mockNavigatorKS = mockNavigatorKS;
        this.mockRobotAgent = mockRobotAgent;
        this.systemController = systemController;
        this.viewDTOAssembler = viewDTOAssembler;
    }

    @PostMapping("/init")
    public String init() {
        blackboardService.clearTestData();
        long now = System.currentTimeMillis();

        int width = 10;
        int height = 10;
        int[][] flags = new int[width][height];
        double[][] elevation = new double[width][height];
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                flags[x][y] = MapCellFlag.addFlag(flags[x][y], MapCellFlag.EXPLORED);
            }
        }
        flags[2][2] = MapCellFlag.addFlag(flags[2][2], MapCellFlag.FRONTIER);
        flags[5][5] = MapCellFlag.addFlag(flags[5][5], MapCellFlag.FRONTIER);
        flags[8][3] = MapCellFlag.addFlag(flags[8][3], MapCellFlag.FRONTIER);

        MapState mapState = new MapState(width, height, flags, elevation, 1L, now);
        blackboardService.saveMapState(mapState);

        RobotState robot01 = new RobotState("robot_01", new GridPosition(0, 0), null, null, new ArrayList<>(), RobotStatus.IDLE, RobotCommand.NONE, 1, 0, now);
        RobotState robot02 = new RobotState("robot_02", new GridPosition(1, 0), null, null, new ArrayList<>(), RobotStatus.IDLE, RobotCommand.NONE, 2, 0, now);
        blackboardService.saveRobot(robot01);
        blackboardService.saveRobot(robot02);

        SystemEvent event = new SystemEvent(null, EventType.VIEW_REFRESH_REQUIRED, BlackboardTestController.class.getSimpleName(), "simulation:view:latest", now);
        eventPublisher.publish(event);
        return "init ok";
    }

    @GetMapping("/map")
    public MapState getMap() {
        return blackboardService.getMapState();
    }

    @GetMapping("/robots")
    public List<RobotState> getRobots() {
        return blackboardService.getAllRobots();
    }

    @GetMapping("/tasks")
    public List<TaskInfo> getTasks() {
        return blackboardService.getAllTasks();
    }

    @GetMapping("/task-planning/strategy")
    public String getTaskPlanningStrategy() {
        return taskPlanningKS.getLastStrategyName();
    }

    @GetMapping("/task-planning/decisions")
    public List<AssignmentDecision> getTaskPlanningDecisions() {
        return taskPlanningKS.getLastDecisions();
    }

    @PostMapping("/event")
    public String sendEvent() {
        eventPublisher.publish(new SystemEvent(null, EventType.VIEW_REFRESH_REQUIRED, BlackboardTestController.class.getSimpleName(), "simulation:view:latest", 0L));
        return "event sent";
    }

    @GetMapping("/conflicts")
    public List<com.example.blackboard_system.domain.ConflictRecord> getConflicts() {
        return blackboardService.getRecentConflicts(10);
    }

    @PostMapping("/plan-tasks")
    public String planTasks() {
        taskPlanningKS.planTasks();
        return "plan tasks ok";
    }

    @PostMapping("/detect-recover")
    public String detectRecover() {
        coordinationRecoveryKS.detectAndRecover();
        viewDTOAssembler.assembleAndSave();
        return "detect recover ok";
    }

    @PostMapping("/mock-generate-plans")
    public String mockGeneratePlans() {
        mockNavigatorKS.generatePlans();
        return "mock generate plans ok";
    }

    @PostMapping("/mock-update-next-positions")
    public String mockUpdateNextPositions() {
        mockRobotAgent.updateNextPositions();
        return "mock update next positions ok";
    }

    @PostMapping("/mock-apply-commands")
    public String mockApplyCommands() {
        mockRobotAgent.applyCommands();
        return "mock apply commands ok";
    }


    @PostMapping("/force-next-position-conflict")
    public String forceNextPositionConflict() {
        RobotState robot01 = blackboardService.getRobot("robot_01");
        RobotState robot02 = blackboardService.getRobot("robot_02");
        if (robot01 == null || robot02 == null) {
            return "robot_01 or robot_02 not found";
        }

        robot01.setStatus(RobotStatus.WORKING);
        robot02.setStatus(RobotStatus.WORKING);
        robot01.setPosition(new GridPosition(1, 0));
        robot02.setPosition(new GridPosition(3, 0));
        robot01.setNextPosition(new GridPosition(2, 0));
        robot02.setNextPosition(new GridPosition(2, 0));
        robot01.setCommand(RobotCommand.MOVE);
        robot02.setCommand(RobotCommand.MOVE);
        robot01.setPriority(1);
        robot02.setPriority(2);
        blackboardService.saveRobot(robot01);
        blackboardService.saveRobot(robot02);
        return "force next position conflict ok";
    }

    @PostMapping("/force-head-on-conflict")
    public String forceHeadOnConflict() {
        RobotState robot01 = blackboardService.getRobot("robot_01");
        RobotState robot02 = blackboardService.getRobot("robot_02");
        if (robot01 == null || robot02 == null) {
            return "robot_01 or robot_02 not found";
        }

        robot01.setStatus(RobotStatus.WORKING);
        robot02.setStatus(RobotStatus.WORKING);
        robot01.setPosition(new GridPosition(1, 0));
        robot02.setPosition(new GridPosition(2, 0));
        robot01.setNextPosition(new GridPosition(2, 0));
        robot02.setNextPosition(new GridPosition(1, 0));
        robot01.setPriority(1);
        robot02.setPriority(2);
        blackboardService.saveRobot(robot01);
        blackboardService.saveRobot(robot02);
        return "force head on conflict ok";
    }

    @PostMapping("/force-obstacle-conflict")
    public String forceObstacleConflict() {
        MapState mapState = blackboardService.getMapState();
        RobotState robot01 = blackboardService.getRobot("robot_01");
        if (mapState == null || mapState.getFlags() == null || robot01 == null) {
            return "mapState or robot_01 not found";
        }
        if (mapState.getFlags().length <= 3 || mapState.getFlags()[3] == null || mapState.getFlags()[3].length <= 0) {
            return "map flags too small";
        }

        robot01.setStatus(RobotStatus.WORKING);
        robot01.setPosition(new GridPosition(2, 0));
        robot01.setTarget(new GridPosition(5, 5));
        robot01.setNextPosition(new GridPosition(3, 0));
        robot01.setCommand(RobotCommand.MOVE);
        int[][] flags = mapState.getFlags();
        flags[3][0] = MapCellFlag.addFlag(flags[3][0], MapCellFlag.OBSTACLE);
        blackboardService.saveMapState(mapState);
        blackboardService.saveRobot(robot01);
        return "force obstacle conflict ok";
    }

    @PostMapping("/force-path-empty")
    public String forcePathEmpty() {
        RobotState robot01 = blackboardService.getRobot("robot_01");
        if (robot01 == null) {
            return "robot_01 not found";
        }

        robot01.setPosition(new GridPosition(1, 1));
        robot01.setTarget(new GridPosition(5, 5));
        robot01.setStatus(RobotStatus.WORKING);
        robot01.setCommand(RobotCommand.MOVE);
        robot01.setPath(new ArrayList<>());
        robot01.setNextPosition(null);
        blackboardService.saveRobot(robot01);
        return "force path empty ok";
    }

    @PostMapping("/force-path-failed")
    public String forcePathFailed() {
        return forcePathEmpty();
    }

    @PostMapping("/force-wait-timeout")
    public String forceWaitTimeout() {
        RobotState robot01 = blackboardService.getRobot("robot_01");
        if (robot01 == null) {
            return "robot_01 not found";
        }

        robot01.setPosition(new GridPosition(1, 1));
        robot01.setTarget(new GridPosition(5, 5));
        robot01.setStatus(RobotStatus.WAITING);
        robot01.setCommand(RobotCommand.WAIT);
        robot01.setWaitCount(3);
        blackboardService.saveRobot(robot01);
        return "force wait timeout ok";
    }

    @PostMapping("/force-robot-stuck")
    public String forceRobotStuck() {
        return forceWaitTimeout();
    }

    @PostMapping("/force-robot-offline")
    public String forceRobotOffline() {
        RobotState robot01 = blackboardService.getRobot("robot_01");
        if (robot01 == null) {
            return "robot_01 not found";
        }

        robot01.setStatus(RobotStatus.WORKING);
        robot01.setLastUpdateTime(System.currentTimeMillis() - 60000);
        blackboardService.saveRobot(robot01);
        return "force robot offline ok";
    }

    @PostMapping("/force-invalid-position")
    public String forceInvalidPosition() {
        RobotState robot01 = blackboardService.getRobot("robot_01");
        if (robot01 == null) {
            return "robot_01 not found";
        }

        robot01.setStatus(RobotStatus.WORKING);
        robot01.setPosition(new GridPosition(-1, 0));
        blackboardService.saveRobot(robot01);
        return "force invalid position ok";
    }

    @PostMapping("/tick")
    public String tick() {
        systemController.tick();
        return "tick ok";
    }

    @GetMapping("/view")
    public SimulationStateViewDTO getView() {
        return blackboardService.getLatestViewState();
    }

    @PostMapping("/assemble-view")
    public SimulationStateViewDTO assembleView() {
        return viewDTOAssembler.assembleAndSave();
    }

    @GetMapping("/navigation-requests")
    public List<NavigationRequest> getNavigationRequests() {
        return blackboardService.getAllNavigationRequests();
    }

    @GetMapping("/navigation-plans")
    public List<NavigationPlan> getNavigationPlans() {
        return blackboardService.getAllNavigationPlans();
    }
}
