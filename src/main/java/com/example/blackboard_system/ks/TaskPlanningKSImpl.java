package com.example.blackboard_system.ks;

import com.example.blackboard_system.blackboard.BlackboardService;
import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.common.MapCellFlag;
import com.example.blackboard_system.domain.MapState;
import com.example.blackboard_system.domain.NavigationRequest;
import com.example.blackboard_system.domain.RobotState;
import com.example.blackboard_system.domain.SystemEvent;
import com.example.blackboard_system.domain.TaskInfo;
import com.example.blackboard_system.enums.EventType;
import com.example.blackboard_system.enums.RobotCommand;
import com.example.blackboard_system.enums.RobotStatus;
import com.example.blackboard_system.enums.TaskStatus;
import com.example.blackboard_system.mq.EventPublisher;
import com.example.blackboard_system.service.FrontierService;
import com.example.blackboard_system.task.strategy.AssignmentContext;
import com.example.blackboard_system.task.strategy.AssignmentDecision;
import com.example.blackboard_system.task.strategy.TaskAssignmentStrategy;
import com.example.blackboard_system.task.strategy.TaskAssignmentStrategySelector;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class TaskPlanningKSImpl implements TaskPlanningKS {

    private static final Logger log = LoggerFactory.getLogger(TaskPlanningKSImpl.class);
    private static final String SOURCE = "TaskPlanningKS";

    private final BlackboardService blackboardService;
    private final EventPublisher eventPublisher;
    private final TaskAssignmentStrategySelector strategySelector;
    private final FrontierService frontierService;
    private volatile String lastStrategyName = "NONE";
    private volatile List<AssignmentDecision> lastDecisions = Collections.emptyList();

    public TaskPlanningKSImpl(BlackboardService blackboardService, EventPublisher eventPublisher, TaskAssignmentStrategySelector strategySelector, FrontierService frontierService) {
        this.blackboardService = blackboardService;
        this.eventPublisher = eventPublisher;
        this.strategySelector = strategySelector;
        this.frontierService = frontierService;
    }

    @Override
    public void planTasks() {
        long now = System.currentTimeMillis();
        completeArrivedTasks();

        MapState mapState = blackboardService.getMapState();
        if (mapState == null) {
            log.info("Skip task planning: mapState is null");
            remember("NONE", Collections.emptyList());
            return;
        }
        frontierService.recomputeFrontiers(mapState);

        mapState = blackboardService.getMapState();
        List<RobotState> robots = nullSafe(blackboardService.getAllRobots());
        List<TaskInfo> tasks = nullSafe(blackboardService.getAllTasks());

        if (mapState == null) {
            log.info("Skip task planning: mapState is null after frontier recompute");
            remember("NONE", Collections.emptyList());
            return;
        }

        List<RobotState> assignableRobots = findAssignableRobots(robots, tasks);
        List<GridPosition> candidateTargets = findCandidateTargets(mapState, tasks, robots);
        Map<String, Integer> informationGainMap = buildInformationGainMap(mapState, candidateTargets);

        if (assignableRobots.isEmpty() || candidateTargets.isEmpty()) {
            log.info("Skip task planning: assignableRobots={}, candidateTargets={}", assignableRobots.size(), candidateTargets.size());
            if (isExplorationCompleted(mapState, robots, tasks)) {
                log.info("Exploration completed: no frontier, no active task, no pending navigation request, all robots IDLE");
            }
            remember("NONE", Collections.emptyList());
            return;
        }

        AssignmentContext context = new AssignmentContext(mapState, assignableRobots, tasks, candidateTargets, informationGainMap, now);
        TaskAssignmentStrategy strategy = strategySelector.select(context);
        List<AssignmentDecision> decisions = strategy.assign(context);
        remember(strategy.getName(), decisions);

        log.info("TaskPlanningKS selected strategy: {}, robots={}, targets={}", strategy.getName(), assignableRobots.size(), candidateTargets.size());
        boolean mapChanged = false;
        for (AssignmentDecision decision : decisions) {
            if (isTargetAssignedToActiveTask(tasks, decision.getTarget()) || hasActiveTaskForRobotTarget(tasks, decision.getRobotId(), decision.getTarget())) {
                log.info("Skip duplicate assignment robot={} target=({},{})", decision.getRobotId(), decision.getTarget().getX(), decision.getTarget().getY());
                continue;
            }
            RobotState robot = blackboardService.getRobot(decision.getRobotId());
            if (!isAssignableRobot(robot, tasks)) {
                continue;
            }
            createAssignment(decision, robot, mapState, now);
            markAssigned(mapState, decision.getTarget());
            tasks.add(new TaskInfo(null, decision.getRobotId(), decision.getTarget(), TaskStatus.EXECUTING, null, null, now, now));
            mapChanged = true;
        }

        if (mapChanged) {
            mapState.setUpdatedAt(now);
            blackboardService.saveMapState(mapState);
        }
    }

    @Override
    public String getLastStrategyName() {
        return lastStrategyName;
    }

    @Override
    public List<AssignmentDecision> getLastDecisions() {
        return lastDecisions;
    }

    @Override
    public boolean completeArrivedTasks() {
        long now = System.currentTimeMillis();
        MapState mapState = blackboardService.getMapState();
        List<RobotState> robots = nullSafe(blackboardService.getAllRobots());
        List<TaskInfo> tasks = nullSafe(blackboardService.getAllTasks());
        boolean mapChanged = false;
        for (RobotState robot : robots) {
            if (robot == null || robot.getRobotId() == null || robot.getTarget() == null || !samePosition(robot.getPosition(), robot.getTarget())) {
                continue;
            }

            TaskInfo currentTask = findCurrentTask(tasks, robot.getRobotId(), robot.getTarget());
            if (currentTask != null) {
                currentTask.setStatus(TaskStatus.FINISHED);
                currentTask.setUpdateTime(now);
                blackboardService.saveTask(currentTask);
            }

            GridPosition completedTarget = robot.getTarget();
            robot.setStatus(RobotStatus.IDLE);
            robot.setCommand(RobotCommand.NONE);
            robot.setTarget(null);
            robot.setNextPosition(null);
            robot.setPath(new ArrayList<>());
            robot.setLastUpdateTime(now);
            blackboardService.saveRobot(robot);
            clearFrontierAssignment(mapState, completedTarget);
            mapChanged = true;
            log.info("Task completed: robotId={}, taskId={}, target={}", robot.getRobotId(), currentTask == null ? null : currentTask.getTaskId(), positionKey(completedTarget));
        }
        if (mapChanged && mapState != null) {
            mapState.setUpdatedAt(now);
            blackboardService.saveMapState(mapState);
        }
        return mapChanged;
    }

    private List<GridPosition> findCandidateTargets(MapState mapState, List<TaskInfo> tasks, List<RobotState> robots) {
        return scanAvailableFrontiers(mapState, tasks, robots, true);
    }

    private List<GridPosition> scanAvailableFrontiers(MapState mapState, List<TaskInfo> tasks) {
        return scanAvailableFrontiers(mapState, tasks, Collections.emptyList(), false);
    }

    private List<GridPosition> scanAvailableFrontiers(MapState mapState, List<TaskInfo> tasks, List<RobotState> robots, boolean excludeRobotPositions) {
        List<GridPosition> frontiers = new ArrayList<>();
        int[][] flags = mapState.getFlags();
        if (flags == null) {
            return frontiers;
        }
        for (int x = 0; x < flags.length; x++) {
            if (flags[x] == null) {
                continue;
            }
            for (int y = 0; y < flags[x].length; y++) {
                int value = flags[x][y];
                GridPosition target = new GridPosition(x, y);
                int informationGain = informationGain(mapState, target);
                if (MapCellFlag.hasFlag(value, MapCellFlag.FRONTIER)
                        && !MapCellFlag.hasFlag(value, MapCellFlag.ASSIGNED)
                        && !MapCellFlag.hasFlag(value, MapCellFlag.OBSTACLE)
                        && informationGain > 0
                        && (!excludeRobotPositions || !isRobotCurrentPosition(robots, target))
                        && !isTargetAssignedToActiveTask(tasks, target)) {
                    log.info("Candidate frontier target=({},{}), flag={}, informationGain={}", x, y, value, informationGain);
                    frontiers.add(target);
                }
            }
        }
        return frontiers;
    }

    private boolean isRobotCurrentPosition(List<RobotState> robots, GridPosition target) {
        for (RobotState robot : nullSafe(robots)) {
            if (robot != null && samePosition(robot.getPosition(), target)) {
                return true;
            }
        }
        return false;
    }

    private List<RobotState> findAssignableRobots(List<RobotState> robots, List<TaskInfo> tasks) {
        List<RobotState> assignable = new ArrayList<>();
        for (RobotState robot : robots) {
            if (isAssignableRobot(robot, tasks)) {
                assignable.add(robot);
            }
        }
        return assignable;
    }

    private boolean isAssignableRobot(RobotState robot, List<TaskInfo> tasks) {
        return robot != null
                && robot.getRobotId() != null
                && robot.getPosition() != null
                && robot.getStatus() == RobotStatus.IDLE
                && robot.getTarget() == null
                && (robot.getPath() == null || robot.getPath().isEmpty())
                && (robot.getCommand() == null || robot.getCommand() == RobotCommand.NONE)
                && !hasActiveTaskForRobot(tasks, robot.getRobotId());
    }

    private void createAssignment(AssignmentDecision decision, RobotState robot, MapState mapState, long now) {
        String taskId = "task_" + UUID.randomUUID();
        String requestId = "nav_req_" + UUID.randomUUID();
        GridPosition target = copyPosition(decision.getTarget());
        TaskInfo taskInfo = new TaskInfo(taskId, robot.getRobotId(), target, TaskStatus.EXECUTING, requestId, null, now, now);
        NavigationRequest request = new NavigationRequest(requestId, robot.getRobotId(), copyPosition(robot.getPosition()), target, taskId, mapState.getMapVersion());

        robot.setTarget(copyPosition(target));
        robot.setStatus(RobotStatus.WORKING);
        robot.setCommand(RobotCommand.NONE);
        robot.setNextPosition(null);
        robot.setLastUpdateTime(now);

        blackboardService.saveTask(taskInfo);
        blackboardService.saveRobot(robot);
        blackboardService.saveNavigationRequest(request);
        publishEvent(EventType.TASK_ASSIGNED, taskId, now);
        publishEvent(EventType.NAVIGATION_REQUEST_CREATED, requestId, now);

        log.info("Assigned task {} to robot {} target=({},{}), strategy={}, score={}",
                taskId, robot.getRobotId(), target.getX(), target.getY(), decision.getStrategyName(), decision.getScore());
    }

    private Map<String, Integer> buildInformationGainMap(MapState mapState, List<GridPosition> targets) {
        Map<String, Integer> gainMap = new HashMap<>();
        for (GridPosition target : targets) {
            gainMap.put(positionKey(target), informationGain(mapState, target));
        }
        return gainMap;
    }

    private int informationGain(MapState mapState, GridPosition target) {
        int gain = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                int x = target.getX() + dx;
                int y = target.getY() + dy;
                if (inBounds(mapState, x, y) && MapCellFlag.isUnknown(mapState.getFlags()[x][y])) {
                    gain++;
                }
            }
        }
        return gain;
    }

    private TaskInfo findCurrentTask(List<TaskInfo> tasks, String robotId, GridPosition target) {
        for (TaskInfo task : tasks) {
            if (task != null
                    && robotId.equals(task.getRobotId())
                    && samePosition(task.getTarget(), target)
                    && (task.getStatus() == TaskStatus.CREATED
                    || task.getStatus() == TaskStatus.PLANNING
                    || task.getStatus() == TaskStatus.ASSIGNED
                    || task.getStatus() == TaskStatus.EXECUTING)) {
                return task;
            }
        }
        return null;
    }

    private boolean hasActiveTaskForRobot(List<TaskInfo> tasks, String robotId) {
        for (TaskInfo task : tasks) {
            if (task != null && robotId.equals(task.getRobotId()) && isActiveTask(task.getStatus())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasActiveTaskForRobotTarget(List<TaskInfo> tasks, String robotId, GridPosition target) {
        for (TaskInfo task : tasks) {
            if (task != null
                    && robotId.equals(task.getRobotId())
                    && samePosition(task.getTarget(), target)
                    && isActiveTask(task.getStatus())) {
                return true;
            }
        }
        return false;
    }

    private boolean isTargetAssignedToActiveTask(List<TaskInfo> tasks, GridPosition target) {
        for (TaskInfo task : tasks) {
            if (task != null && samePosition(task.getTarget(), target) && isActiveTask(task.getStatus())) {
                return true;
            }
        }
        return false;
    }

    private boolean isActiveTask(TaskStatus status) {
        return status == TaskStatus.CREATED
                || status == TaskStatus.ASSIGNED
                || status == TaskStatus.PLANNING
                || status == TaskStatus.EXECUTING
                || status == TaskStatus.BLOCKED;
    }

    private boolean isExplorationCompleted(MapState mapState, List<RobotState> robots, List<TaskInfo> tasks) {
        return scanAvailableFrontiers(mapState, tasks).isEmpty()
                && !hasUnknownCells(mapState)
                && tasks.stream().noneMatch(task -> task != null && isActiveTask(task.getStatus()))
                && !hasPendingNavigationRequest()
                && robots.stream().allMatch(robot -> robot != null && robot.getStatus() == RobotStatus.IDLE);
    }

    private boolean hasUnknownCells(MapState mapState) {
        if (mapState == null || mapState.getFlags() == null) {
            return true;
        }
        for (int[] row : mapState.getFlags()) {
            if (row == null) {
                continue;
            }
            for (int value : row) {
                if (MapCellFlag.isUnknown(value)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasPendingNavigationRequest() {
        List<NavigationRequest> requests = blackboardService.getAllNavigationRequests();
        if (requests == null || requests.isEmpty()) {
            return false;
        }
        for (NavigationRequest request : requests) {
            if (request != null && request.getRequestId() != null && !hasNavigationPlanForRequest(request.getRequestId())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasNavigationPlanForRequest(String requestId) {
        var plans = blackboardService.getAllNavigationPlans();
        if (plans == null || plans.isEmpty()) {
            return false;
        }
        for (var plan : plans) {
            if (plan != null && requestId.equals(plan.getRequestId())) {
                return true;
            }
        }
        return false;
    }

    private void markAssigned(MapState mapState, GridPosition target) {
        if (inBounds(mapState, target.getX(), target.getY())) {
            int[][] flags = mapState.getFlags();
            flags[target.getX()][target.getY()] = MapCellFlag.addFlag(flags[target.getX()][target.getY()], MapCellFlag.ASSIGNED);
        }
    }

    private void clearFrontierAssignment(MapState mapState, GridPosition target) {
        if (inBounds(mapState, target.getX(), target.getY())) {
            int[][] flags = mapState.getFlags();
            flags[target.getX()][target.getY()] = MapCellFlag.addFlag(flags[target.getX()][target.getY()], MapCellFlag.EXPLORED);
            flags[target.getX()][target.getY()] = MapCellFlag.removeFlag(flags[target.getX()][target.getY()], MapCellFlag.ASSIGNED);
            flags[target.getX()][target.getY()] = MapCellFlag.removeFlag(flags[target.getX()][target.getY()], MapCellFlag.FRONTIER);
        }
    }

    private boolean inBounds(MapState mapState, int x, int y) {
        return mapState != null
                && mapState.getFlags() != null
                && x >= 0
                && y >= 0
                && x < mapState.getFlags().length
                && mapState.getFlags()[x] != null
                && y < mapState.getFlags()[x].length;
    }

    private String positionKey(GridPosition position) {
        return position.getX() + "," + position.getY();
    }

    private boolean samePosition(GridPosition left, GridPosition right) {
        return left != null && right != null && left.getX() == right.getX() && left.getY() == right.getY();
    }

    private GridPosition copyPosition(GridPosition position) {
        if (position == null) {
            return null;
        }
        return new GridPosition(position.getX(), position.getY());
    }

    private <T> List<T> nullSafe(List<T> values) {
        return values == null ? new ArrayList<>() : new ArrayList<>(values);
    }

    private void remember(String strategyName, List<AssignmentDecision> decisions) {
        this.lastStrategyName = strategyName;
        this.lastDecisions = Collections.unmodifiableList(new ArrayList<>(decisions));
    }

    private void publishEvent(EventType eventType, String refId, long timestamp) {
        eventPublisher.publish(new SystemEvent(null, eventType, SOURCE, refId, timestamp));
    }
}
