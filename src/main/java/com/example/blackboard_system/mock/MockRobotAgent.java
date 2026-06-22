package com.example.blackboard_system.mock;

import com.example.blackboard_system.blackboard.BlackboardService;
import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.domain.RobotState;
import com.example.blackboard_system.domain.SystemEvent;
import com.example.blackboard_system.enums.EventType;
import com.example.blackboard_system.enums.RobotCommand;
import com.example.blackboard_system.enums.RobotStatus;
import com.example.blackboard_system.mq.EventPublisher;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class MockRobotAgent {

    private static final Logger log = LoggerFactory.getLogger(MockRobotAgent.class);
    private static final String SOURCE = "MockRobotAgent";

    private final BlackboardService blackboardService;
    private final EventPublisher eventPublisher;

    public MockRobotAgent(BlackboardService blackboardService, EventPublisher eventPublisher) {
        this.blackboardService = blackboardService;
        this.eventPublisher = eventPublisher;
    }

    public void updateNextPositions() {
        List<RobotState> robots = blackboardService.getAllRobots();
        if (robots == null || robots.isEmpty()) {
            log.info("Skip nextPosition update: no robots");
            return;
        }

        for (RobotState robot : robots) {
            if (!canUpdateNextPosition(robot)) {
                continue;
            }

            GridPosition nextPosition = calculateNextPosition(robot.getPosition(), robot.getPath());
            long now = System.currentTimeMillis();
            robot.setNextPosition(nextPosition);
            robot.setLastUpdateTime(now);
            blackboardService.saveRobot(robot);
            publishEvent(EventType.ROBOT_NEXT_POSITION_UPDATED, robot.getRobotId(), now);

            if (nextPosition == null) {
                log.info("Updated nextPosition for robot={} next=null", robot.getRobotId());
            } else {
                log.info("Updated nextPosition for robot={} next=({},{})", robot.getRobotId(), nextPosition.getX(), nextPosition.getY());
            }
        }
    }

    public void applyCommands() {
        List<RobotState> robots = blackboardService.getAllRobots();
        if (robots == null || robots.isEmpty()) {
            log.info("Skip command apply: no robots");
            return;
        }

        for (RobotState robot : robots) {
            if (robot == null || robot.getRobotId() == null || robot.getCommand() == null) {
                continue;
            }
            if (robot.getCommand() == RobotCommand.NONE) {
                continue;
            }

            boolean handled = applyCommand(robot);
            if (handled) {
                long now = robot.getLastUpdateTime();
                blackboardService.saveRobot(robot);
                publishEvent(EventType.ROBOT_STATE_UPDATED, robot.getRobotId(), now);
                log.info("Applied command {} for robot={}", robot.getCommand(), robot.getRobotId());
            }
        }
    }

    private boolean canUpdateNextPosition(RobotState robot) {
        if (robot == null || robot.getRobotId() == null || robot.getPosition() == null) {
            return false;
        }
        if (robot.getStatus() != RobotStatus.WORKING && robot.getStatus() != RobotStatus.WAITING) {
            return false;
        }
        if (robot.getPath() == null || robot.getPath().isEmpty()) {
            log.info("Skip nextPosition update: robot {} has no path", robot.getRobotId());
            return false;
        }
        return true;
    }

    private GridPosition calculateNextPosition(GridPosition position, List<GridPosition> path) {
        for (int index = 0; index < path.size(); index++) {
            GridPosition current = path.get(index);
            if (samePosition(position, current)) {
                if (index == path.size() - 1) {
                    return null;
                }
                GridPosition next = path.get(index + 1);
                return next == null ? null : new GridPosition(next.getX(), next.getY());
            }
        }

        GridPosition first = path.get(0);
        return first == null ? null : new GridPosition(first.getX(), first.getY());
    }

    private boolean applyCommand(RobotState robot) {
        long now = System.currentTimeMillis();
        switch (robot.getCommand()) {
            case MOVE:
                if (robot.getNextPosition() == null) {
                    return false;
                }
                robot.setPosition(robot.getNextPosition());
                robot.setNextPosition(null);
                robot.setWaitCount(0);
                robot.setLastUpdateTime(now);
                return true;
            case WAIT:
                robot.setWaitCount(robot.getWaitCount() + 1);
                robot.setLastUpdateTime(now);
                return true;
            case REPLAN:
                robot.setStatus(RobotStatus.BLOCKED);
                robot.setNextPosition(null);
                robot.setPath(new ArrayList<>());
                robot.setLastUpdateTime(now);
                return true;
            case STOP:
                robot.setStatus(RobotStatus.OFFLINE);
                robot.setNextPosition(null);
                robot.setLastUpdateTime(now);
                return true;
            case NONE:
            default:
                return false;
        }
    }

    private boolean samePosition(GridPosition left, GridPosition right) {
        if (left == null || right == null) {
            return false;
        }
        return left.getX() == right.getX() && left.getY() == right.getY();
    }

    private void publishEvent(EventType eventType, String refId, long timestamp) {
        eventPublisher.publish(new SystemEvent(null, eventType, SOURCE, refId, timestamp));
    }
}
