package com.example.blackboard_system.robot;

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
public class RobotAgentImpl implements RobotAgent {

    private static final Logger log = LoggerFactory.getLogger(RobotAgentImpl.class);
    private static final String SOURCE = "RobotAgent";

    private final BlackboardService blackboardService;
    private final EventPublisher eventPublisher;

    public RobotAgentImpl(BlackboardService blackboardService, EventPublisher eventPublisher) {
        this.blackboardService = blackboardService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public void proposeNextPositions() {
        List<RobotState> robots = blackboardService.getAllRobots();
        if (robots == null || robots.isEmpty()) {
            log.info("Skip nextPosition proposal: no robots");
            return;
        }

        for (RobotState robot : robots) {
            if (robot == null || robot.getRobotId() == null) {
                continue;
            }

            long now = System.currentTimeMillis();
            GridPosition nextPosition = calculateNextPosition(robot.getPosition(), robot.getPath());
            robot.setNextPosition(copyPosition(nextPosition));
            blackboardService.saveRobot(robot);
            publishEvent(EventType.ROBOT_NEXT_POSITION_UPDATED, robot.getRobotId(), now);

            if (nextPosition == null) {
                log.info("Proposed nextPosition for robot={} next=null", robot.getRobotId());
            } else {
                log.info("Proposed nextPosition for robot={} next=({},{})", robot.getRobotId(), nextPosition.getX(), nextPosition.getY());
            }
        }
    }

    @Override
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

            if (applyCommand(robot)) {
                blackboardService.saveRobot(robot);
                publishEvent(EventType.ROBOT_STATE_UPDATED, robot.getRobotId(), robot.getLastUpdateTime());
                log.info("Applied command {} for robot={}", robot.getCommand(), robot.getRobotId());
            }
        }
    }

    private GridPosition calculateNextPosition(GridPosition position, List<GridPosition> path) {
        if (position == null || path == null || path.isEmpty()) {
            return null;
        }

        for (int index = 0; index < path.size(); index++) {
            GridPosition current = path.get(index);
            if (samePosition(position, current)) {
                if (index + 1 < path.size()) {
                    return path.get(index + 1);
                }
                return null;
            }
        }

        return path.get(0);
    }

    private boolean applyCommand(RobotState robot) {
        long now = System.currentTimeMillis();
        switch (robot.getCommand()) {
            case MOVE:
                return applyMove(robot, now);
            case WAIT:
                robot.setWaitCount(robot.getWaitCount() + 1);
                robot.setStatus(RobotStatus.WAITING);
                robot.setLastUpdateTime(now);
                return true;
            case REPLAN:
                robot.setNextPosition(null);
                robot.setStatus(RobotStatus.BLOCKED);
                robot.setPath(new ArrayList<>());
                robot.setLastUpdateTime(now);
                return true;
            case STOP:
                robot.setNextPosition(null);
                robot.setLastUpdateTime(now);
                return true;
            case NONE:
            default:
                return false;
        }
    }

    private boolean applyMove(RobotState robot, long now) {
        GridPosition nextPosition = robot.getNextPosition();
        if (nextPosition == null) {
            return false;
        }

        robot.setPosition(copyPosition(nextPosition));
        robot.setNextPosition(null);
        robot.setStatus(RobotStatus.WORKING);
        robot.setWaitCount(0);
        robot.setLastUpdateTime(now);

        if (samePosition(robot.getPosition(), robot.getTarget())) {
            robot.setStatus(RobotStatus.IDLE);
            robot.setCommand(RobotCommand.STOP);
            robot.setNextPosition(null);
            robot.setPath(new ArrayList<>());
        }
        return true;
    }

    private boolean samePosition(GridPosition left, GridPosition right) {
        if (left == null || right == null) {
            return false;
        }
        return left.getX() == right.getX() && left.getY() == right.getY();
    }

    private GridPosition copyPosition(GridPosition position) {
        if (position == null) {
            return null;
        }
        return new GridPosition(position.getX(), position.getY());
    }

    private void publishEvent(EventType eventType, String refId, long timestamp) {
        eventPublisher.publish(new SystemEvent(null, eventType, SOURCE, refId, timestamp));
    }
}
