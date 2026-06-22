package com.example.blackboard_system.ks;

import com.example.blackboard_system.blackboard.BlackboardService;
import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.common.MapCellFlag;
import com.example.blackboard_system.domain.ConflictRecord;
import com.example.blackboard_system.domain.MapState;
import com.example.blackboard_system.domain.NavigationRequest;
import com.example.blackboard_system.domain.RobotState;
import com.example.blackboard_system.domain.SystemEvent;
import com.example.blackboard_system.domain.TaskInfo;
import com.example.blackboard_system.enums.ConflictType;
import com.example.blackboard_system.enums.EventType;
import com.example.blackboard_system.enums.RobotCommand;
import com.example.blackboard_system.enums.RobotStatus;
import com.example.blackboard_system.enums.TaskStatus;
import com.example.blackboard_system.mq.EventPublisher;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class CoordinationRecoveryKSImpl implements CoordinationRecoveryKS {

    private static final Logger log = LoggerFactory.getLogger(CoordinationRecoveryKSImpl.class);
    private static final String SOURCE = "CoordinationRecoveryKS";

    private final BlackboardService blackboardService;
    private final EventPublisher eventPublisher;

    public CoordinationRecoveryKSImpl(BlackboardService blackboardService, EventPublisher eventPublisher) {
        this.blackboardService = blackboardService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public void detectAndRecover() {
        long now = System.currentTimeMillis();
        MapState mapState = blackboardService.getMapState();
        List<RobotState> robots = blackboardService.getAllRobots();
        if (robots == null || robots.isEmpty()) {
            log.info("Skip coordination recovery: no robots");
            return;
        }

        Map<String, RobotCommand> originalCommands = snapshotCommands(robots);
        Set<String> replanRequestedRobotIds = new HashSet<>();
        List<ConflictRecord> records = new ArrayList<>();

        applyDefaultCommands(robots);
        cleanInvalidNextPositions(mapState, robots);
        detectObstacleConflicts(mapState, robots, records, replanRequestedRobotIds, now);
        detectPathEmptyConflicts(mapState, robots, records, replanRequestedRobotIds, now);
        detectNextPositionConflicts(robots, records, now);
        detectHeadOnConflicts(robots, records, now);
        detectWaitTimeouts(mapState, robots, records, replanRequestedRobotIds, now);

        for (ConflictRecord record : records) {
            blackboardService.saveConflict(record);
            publishEvent(EventType.CONFLICT_DETECTED, record.getConflictId(), now);
        }

        for (String robotId : replanRequestedRobotIds) {
            publishEvent(EventType.REPLAN_REQUIRED, robotId, now);
        }

        for (RobotState robot : robots) {
            if (robot == null || robot.getRobotId() == null) {
                continue;
            }
            blackboardService.saveRobot(robot);
            if (originalCommands.get(robot.getRobotId()) != robot.getCommand()) {
                publishEvent(EventType.COMMAND_UPDATED, robot.getRobotId(), now);
            }
            log.info("Final command for robot={} command={} status={}", robot.getRobotId(), robot.getCommand(), robot.getStatus());
        }
    }

    private Map<String, RobotCommand> snapshotCommands(List<RobotState> robots) {
        Map<String, RobotCommand> commands = new HashMap<>();
        for (RobotState robot : robots) {
            if (robot != null && robot.getRobotId() != null) {
                commands.put(robot.getRobotId(), robot.getCommand());
            }
        }
        return commands;
    }

    private void applyDefaultCommands(List<RobotState> robots) {
        for (RobotState robot : robots) {
            if (robot == null) {
                continue;
            }
            if ((robot.getStatus() == RobotStatus.WORKING || robot.getStatus() == RobotStatus.WAITING) && robot.getNextPosition() != null) {
                robot.setCommand(RobotCommand.MOVE);
                robot.setStatus(RobotStatus.WORKING);
            } else if (robot.getStatus() == RobotStatus.IDLE) {
                robot.setCommand(RobotCommand.NONE);
            } else if (robot.getStatus() == RobotStatus.BLOCKED) {
                robot.setCommand(RobotCommand.REPLAN);
            } else if (robot.getStatus() == RobotStatus.OFFLINE) {
                robot.setCommand(RobotCommand.STOP);
            }
        }
    }

    private void cleanInvalidNextPositions(MapState mapState, List<RobotState> robots) {
        if (mapState == null) {
            return;
        }
        for (RobotState robot : robots) {
            if (robot != null && robot.getNextPosition() != null && !isInMap(mapState, robot.getNextPosition())) {
                robot.setNextPosition(null);
            }
        }
    }

    private void detectObstacleConflicts(MapState mapState, List<RobotState> robots, List<ConflictRecord> records, Set<String> replanRequestedRobotIds, long now) {
        for (RobotState robot : robots) {
            if (robot == null || robot.getRobotId() == null || !isObstacleConflict(mapState, robot)) {
                continue;
            }
            GridPosition conflictPosition = copyPosition(robot.getNextPosition());
            markReplan(robot, true);
            createReplanRequestIfNeeded(robot, mapState, replanRequestedRobotIds);
            records.add(createRecord(
                    ConflictType.OBSTACLE_CONFLICT,
                    List.of(robot.getRobotId()),
                    conflictPosition,
                    "Robot next position is an obstacle | REPLAN",
                    now
            ));
            log.info("Detected OBSTACLE_CONFLICT for robot={}", robot.getRobotId());
        }
    }

    private void detectPathEmptyConflicts(MapState mapState, List<RobotState> robots, List<ConflictRecord> records, Set<String> replanRequestedRobotIds, long now) {
        for (RobotState robot : robots) {
            if (robot == null || robot.getRobotId() == null || !isPathEmpty(robot)) {
                continue;
            }
            markReplan(robot, true);
            createReplanRequestIfNeeded(robot, mapState, replanRequestedRobotIds);
            records.add(createRecord(
                    ConflictType.PATH_EMPTY,
                    List.of(robot.getRobotId()),
                    robot.getPosition(),
                    "Robot has target but no available path | REPLAN",
                    now
            ));
            log.info("Detected PATH_EMPTY for robot={}", robot.getRobotId());
        }
    }

    private boolean isInMap(MapState mapState, GridPosition position) {
        return position.getX() >= 0 && position.getY() >= 0 && position.getX() < mapState.getWidth() && position.getY() < mapState.getHeight();
    }

    private boolean isObstacleConflict(MapState mapState, RobotState robot) {
        if (mapState == null || mapState.getFlags() == null || robot.getNextPosition() == null || !isInMap(mapState, robot.getNextPosition())) {
            return false;
        }
        int x = robot.getNextPosition().getX();
        int y = robot.getNextPosition().getY();
        if (x >= mapState.getFlags().length || mapState.getFlags()[x] == null || y >= mapState.getFlags()[x].length) {
            return false;
        }
        return MapCellFlag.hasFlag(mapState.getFlags()[x][y], MapCellFlag.OBSTACLE);
    }

    private boolean isPathEmpty(RobotState robot) {
        return robot.getTarget() != null
                && !samePosition(robot.getPosition(), robot.getTarget())
                && (robot.getPath() == null || robot.getPath().isEmpty())
                && (robot.getStatus() == RobotStatus.WORKING || robot.getStatus() == RobotStatus.BLOCKED)
                && !hasPendingNavigationRequest(robot.getRobotId());
    }

    private boolean hasPendingNavigationRequest(String robotId) {
        List<NavigationRequest> requests = blackboardService.getAllNavigationRequests();
        if (requests == null || requests.isEmpty()) {
            return false;
        }
        for (NavigationRequest request : requests) {
            if (request != null
                    && robotId.equals(request.getRobotId())
                    && request.getRequestId() != null
                    && !hasNavigationPlanForRequest(request.getRequestId())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasNavigationPlanForRequest(String requestId) {
        List<com.example.blackboard_system.domain.NavigationPlan> plans = blackboardService.getAllNavigationPlans();
        if (plans == null || plans.isEmpty()) {
            return false;
        }
        for (com.example.blackboard_system.domain.NavigationPlan plan : plans) {
            if (plan != null && requestId.equals(plan.getRequestId())) {
                return true;
            }
        }
        return false;
    }

    private void detectNextPositionConflicts(List<RobotState> robots, List<ConflictRecord> records, long now) {
        Map<String, List<RobotState>> groups = new HashMap<>();
        for (RobotState robot : robots) {
            if (!canJoinLowPriorityConflict(robot) || robot.getNextPosition() == null) {
                continue;
            }
            groups.computeIfAbsent(positionKey(robot.getNextPosition()), key -> new ArrayList<>()).add(robot);
        }

        for (List<RobotState> group : groups.values()) {
            if (group.size() <= 1) {
                continue;
            }
            RobotState winner = chooseWinner(group);
            for (RobotState robot : group) {
                if (robot == winner) {
                    if (robot.getCommand() != RobotCommand.REPLAN) {
                    robot.setCommand(RobotCommand.MOVE);
                    robot.setStatus(RobotStatus.WORKING);
                    }
                } else if (canBeSetToWait(robot)) {
                    markWait(robot);
                }
            }
            ConflictRecord record = createRecord(
                    ConflictType.NEXT_POSITION_CONFLICT,
                    robotIds(group),
                    group.get(0).getNextPosition(),
                    "Multiple robots want to move to same next position | " + buildAction(group),
                    now
            );
            records.add(record);
            log.info("Detected NEXT_POSITION_CONFLICT at {}", positionKey(group.get(0).getNextPosition()));
        }
    }

    private void detectHeadOnConflicts(List<RobotState> robots, List<ConflictRecord> records, long now) {
        Set<String> handledPairs = new HashSet<>();
        for (int first = 0; first < robots.size(); first++) {
            RobotState a = robots.get(first);
            if (!canJoinLowPriorityConflict(a) || a.getPosition() == null || a.getNextPosition() == null) {
                continue;
            }
            for (int second = first + 1; second < robots.size(); second++) {
                RobotState b = robots.get(second);
                if (!canJoinLowPriorityConflict(b) || b.getPosition() == null || b.getNextPosition() == null) {
                    continue;
                }
                if (samePosition(a.getPosition(), b.getNextPosition()) && samePosition(b.getPosition(), a.getNextPosition())) {
                    String pairKey = a.getRobotId() + ":" + b.getRobotId();
                    if (!handledPairs.add(pairKey)) {
                        continue;
                    }
                    List<RobotState> pair = List.of(a, b);
                    RobotState winner = chooseWinner(pair);
                    RobotState loser = winner == a ? b : a;
                    if (winner.getCommand() != RobotCommand.REPLAN) {
                    winner.setCommand(RobotCommand.MOVE);
                    winner.setStatus(RobotStatus.WORKING);
                    }
                    if (canBeSetToWait(loser)) {
                        markWait(loser);
                    }
                    records.add(createRecord(
                            ConflictType.HEAD_ON_CONFLICT,
                            robotIds(pair),
                            a.getNextPosition(),
                            "Robots attempt to swap positions | " + buildAction(pair),
                            now
                    ));
                    log.info("Detected HEAD_ON_CONFLICT between {} and {}", a.getRobotId(), b.getRobotId());
                }
            }
        }
    }

    private void detectWaitTimeouts(MapState mapState, List<RobotState> robots, List<ConflictRecord> records, Set<String> replanRequestedRobotIds, long now) {
        for (RobotState robot : robots) {
            if (robot == null || robot.getRobotId() == null || robot.getWaitCount() < 3) {
                continue;
            }
            robot.setPriority(robot.getPriority() + 1);
            markReplan(robot, false);
            robot.setWaitCount(0);
            createReplanRequestIfNeeded(robot, mapState, replanRequestedRobotIds);
            records.add(createRecord(
                    ConflictType.ROBOT_STUCK,
                    List.of(robot.getRobotId()),
                    robot.getPosition(),
                    "Robot waited too long | Increase priority and REPLAN",
                    now
            ));
            log.info("Detected ROBOT_STUCK for robot={}", robot.getRobotId());
        }
    }

    private boolean canJoinLowPriorityConflict(RobotState robot) {
        return robot != null
                && robot.getRobotId() != null
                && robot.getCommand() != RobotCommand.REPLAN
                && robot.getCommand() != RobotCommand.STOP
                && robot.getStatus() != RobotStatus.BLOCKED
                && robot.getStatus() != RobotStatus.OFFLINE;
    }

    private boolean canBeSetToWait(RobotState robot) {
        return robot.getCommand() != RobotCommand.REPLAN && robot.getCommand() != RobotCommand.STOP;
    }

    private RobotState chooseWinner(List<RobotState> robots) {
        return robots.stream()
                .max(Comparator.comparingInt(RobotState::getPriority).thenComparing(robot -> reverseSortKey(robot.getRobotId())))
                .orElse(robots.get(0));
    }

    private String reverseSortKey(String robotId) {
        if (robotId == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (int index = 0; index < robotId.length(); index++) {
            builder.append((char) (Character.MAX_VALUE - robotId.charAt(index)));
        }
        return builder.toString();
    }

    private List<String> robotIds(List<RobotState> robots) {
        List<String> ids = new ArrayList<>();
        for (RobotState robot : robots) {
            ids.add(robot.getRobotId());
        }
        return ids;
    }

    private String buildAction(List<RobotState> robots) {
        List<RobotState> sortedRobots = new ArrayList<>(robots);
        sortedRobots.sort(Comparator.comparing(RobotState::getRobotId));
        List<String> actions = new ArrayList<>();
        for (RobotState robot : sortedRobots) {
            actions.add(robot.getRobotId() + " " + robot.getCommand());
        }
        return String.join(", ", actions);
    }

    private ConflictRecord createRecord(ConflictType type, List<String> robotIds, GridPosition position, String action, long timestamp) {
        return new ConflictRecord("conflict_" + UUID.randomUUID(), type, robotIds, copyPosition(position), action, timestamp);
    }

    private GridPosition copyPosition(GridPosition position) {
        if (position == null) {
            return null;
        }
        return new GridPosition(position.getX(), position.getY());
    }

    private void markWait(RobotState robot) {
        robot.setCommand(RobotCommand.WAIT);
        robot.setStatus(RobotStatus.WAITING);
        robot.setWaitCount(robot.getWaitCount() + 1);
    }

    private void markReplan(RobotState robot, boolean incrementWait) {
        if (robot.getCommand() == RobotCommand.STOP || robot.getStatus() == RobotStatus.OFFLINE) {
            return;
        }
        robot.setCommand(RobotCommand.REPLAN);
        robot.setStatus(RobotStatus.BLOCKED);
        robot.setNextPosition(null);
        robot.setPath(new ArrayList<>());
        if (incrementWait) {
            robot.setWaitCount(robot.getWaitCount() + 1);
        }
    }

    private void createReplanRequestIfNeeded(RobotState robot, MapState mapState, Set<String> replanRequestedRobotIds) {
        if (robot.getTarget() == null || robot.getPosition() == null || !replanRequestedRobotIds.add(robot.getRobotId())) {
            return;
        }
        String taskId = findCurrentTaskId(robot);
        NavigationRequest request = new NavigationRequest(
                "nav_req_" + UUID.randomUUID(),
                robot.getRobotId(),
                copyPosition(robot.getPosition()),
                copyPosition(robot.getTarget()),
                taskId,
                mapState == null ? 0L : mapState.getMapVersion()
        );
        blackboardService.saveNavigationRequest(request);
    }

    private String findCurrentTaskId(RobotState robot) {
        List<TaskInfo> tasks = blackboardService.getAllTasks();
        if (tasks == null) {
            return null;
        }
        for (TaskInfo task : tasks) {
            if (task != null
                    && robot.getRobotId().equals(task.getRobotId())
                    && samePosition(robot.getTarget(), task.getTarget())
                    && (task.getStatus() == TaskStatus.CREATED
                    || task.getStatus() == TaskStatus.PLANNING
                    || task.getStatus() == TaskStatus.ASSIGNED
                    || task.getStatus() == TaskStatus.EXECUTING
                    || task.getStatus() == TaskStatus.BLOCKED)) {
                return task.getTaskId();
            }
        }
        return null;
    }

    private boolean samePosition(GridPosition left, GridPosition right) {
        if (left == null || right == null) {
            return false;
        }
        return left.getX() == right.getX() && left.getY() == right.getY();
    }

    private String positionKey(GridPosition position) {
        return position.getX() + "," + position.getY();
    }

    private void publishEvent(EventType type, String refId, long timestamp) {
        eventPublisher.publish(new SystemEvent(null, type, SOURCE, refId, timestamp));
    }
}
