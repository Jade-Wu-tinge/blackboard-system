package com.example.blackboard_system.navigator;

import com.example.blackboard_system.blackboard.BlackboardService;
import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.domain.MapState;
import com.example.blackboard_system.domain.NavigationPlan;
import com.example.blackboard_system.domain.NavigationRequest;
import com.example.blackboard_system.domain.RobotState;
import com.example.blackboard_system.domain.SystemEvent;
import com.example.blackboard_system.enums.EventType;
import com.example.blackboard_system.enums.PlanStatus;
import com.example.blackboard_system.enums.RobotCommand;
import com.example.blackboard_system.enums.RobotStatus;
import com.example.blackboard_system.mq.EventPublisher;
import com.example.blackboard_system.navigator.planner.PathPlanner;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class NavigatorKSImpl implements NavigatorKS {

    private static final Logger log = LoggerFactory.getLogger(NavigatorKSImpl.class);
    private static final String SOURCE = "NavigatorKS";

    private final BlackboardService blackboardService;
    private final EventPublisher eventPublisher;
    private final PathPlanner pathPlanner;

    public NavigatorKSImpl(BlackboardService blackboardService, EventPublisher eventPublisher, PathPlanner pathPlanner) {
        this.blackboardService = blackboardService;
        this.eventPublisher = eventPublisher;
        this.pathPlanner = pathPlanner;
    }

    @Override
    public void tick() {
        List<NavigationRequest> requests = nullSafe(blackboardService.getAllNavigationRequests());
        List<NavigationPlan> existingPlans = nullSafe(blackboardService.getAllNavigationPlans());
        if (requests.isEmpty()) {
            log.info("Skip navigation: no NavigationRequest");
            return;
        }

        for (NavigationRequest request : requests) {
            if (!shouldHandle(request, existingPlans)) {
                continue;
            }
            handleRequest(request);
        }
    }

    private void handleRequest(NavigationRequest request) {
        RobotState robot = blackboardService.getRobot(request.getRobotId());
        if (robot == null) {
            log.info("Skip navigation request {}: robot {} not found", request.getRequestId(), request.getRobotId());
            return;
        }
        if (robot.getCommand() == RobotCommand.STOP) {
            log.info("Skip navigation request {}: robot {} is stopped", request.getRequestId(), request.getRobotId());
            return;
        }

        if (robot.getCommand() == RobotCommand.REPLAN && robot.getPosition() != null) {
            request.setStart(copyPosition(robot.getPosition()));
            blackboardService.saveNavigationRequest(request);
        }

        MapState mapState = blackboardService.getMapState();
        NavigationPlan plan = pathPlanner.plan(request, mapState, robot);
        blackboardService.saveNavigationPlan(plan);
        applyPlanToRobot(robot, plan);
        blackboardService.saveRobot(robot);
        publishEvent(EventType.NAVIGATION_PLAN_CREATED, plan.getPlanId(), System.currentTimeMillis());

        log.info("Created navigation plan {} for request={} robot={} status={} pathSize={}",
                plan.getPlanId(),
                request.getRequestId(),
                request.getRobotId(),
                plan.getStatus(),
                plan.getPath() == null ? 0 : plan.getPath().size());
    }

    private boolean shouldHandle(NavigationRequest request, List<NavigationPlan> existingPlans) {
        if (request == null || request.getRequestId() == null || request.getRobotId() == null) {
            return false;
        }
        return !hasPlanForRequest(existingPlans, request.getRequestId()) || needsReplan(request.getRobotId());
    }

    private boolean hasPlanForRequest(List<NavigationPlan> plans, String requestId) {
        for (NavigationPlan plan : plans) {
            if (plan != null && requestId.equals(plan.getRequestId())) {
                return true;
            }
        }
        return false;
    }

    private boolean needsReplan(String robotId) {
        RobotState robot = blackboardService.getRobot(robotId);
        return robot != null && robot.getCommand() == RobotCommand.REPLAN;
    }

    private void applyPlanToRobot(RobotState robot, NavigationPlan plan) {
        List<GridPosition> path = plan.getPath() == null ? Collections.emptyList() : plan.getPath();
        robot.setPath(new ArrayList<>(path));

        if (plan.getStatus() == PlanStatus.SUCCESS) {
            robot.setCommand(RobotCommand.MOVE);
            robot.setStatus(RobotStatus.WORKING);
            robot.setWaitCount(0);
        } else {
            robot.setCommand(RobotCommand.STOP);
            robot.setStatus(RobotStatus.BLOCKED);
            robot.setNextPosition(null);
        }
        robot.setLastUpdateTime(System.currentTimeMillis());
    }

    private <T> List<T> nullSafe(List<T> value) {
        return value == null ? Collections.emptyList() : value;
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
