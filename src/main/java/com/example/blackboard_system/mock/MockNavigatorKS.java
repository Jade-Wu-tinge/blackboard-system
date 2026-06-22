package com.example.blackboard_system.mock;

import com.example.blackboard_system.blackboard.BlackboardService;
import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.domain.NavigationPlan;
import com.example.blackboard_system.domain.NavigationRequest;
import com.example.blackboard_system.domain.RobotState;
import com.example.blackboard_system.domain.SystemEvent;
import com.example.blackboard_system.domain.TaskInfo;
import com.example.blackboard_system.enums.EventType;
import com.example.blackboard_system.enums.PlanStatus;
import com.example.blackboard_system.enums.RobotCommand;
import com.example.blackboard_system.enums.RobotStatus;
import com.example.blackboard_system.enums.TaskStatus;
import com.example.blackboard_system.mq.EventPublisher;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class MockNavigatorKS {

    private static final Logger log = LoggerFactory.getLogger(MockNavigatorKS.class);
    private static final String SOURCE = "MockNavigatorKS";

    private final BlackboardService blackboardService;
    private final EventPublisher eventPublisher;

    public MockNavigatorKS(BlackboardService blackboardService, EventPublisher eventPublisher) {
        this.blackboardService = blackboardService;
        this.eventPublisher = eventPublisher;
    }

    public void generatePlans() {
        List<NavigationRequest> requests = blackboardService.getAllNavigationRequests();
        if (requests == null || requests.isEmpty()) {
            log.info("Skip mock navigation: no NavigationRequest");
            return;
        }

        Set<String> plannedRequestIds = loadPlannedRequestIds();
        List<TaskInfo> tasks = blackboardService.getAllTasks();

        for (NavigationRequest request : requests) {
            if (request == null || request.getRequestId() == null) {
                continue;
            }
            if (plannedRequestIds.contains(request.getRequestId())) {
                log.info("Skip mock navigation: request {} already has plan", request.getRequestId());
                continue;
            }

            long now = System.currentTimeMillis();
            List<GridPosition> path = buildManhattanPath(request.getStart(), request.getGoal());
            PlanStatus status = path.isEmpty() ? PlanStatus.FAILED : PlanStatus.SUCCESS;
            String planId = "plan_" + UUID.randomUUID();

            NavigationPlan plan = new NavigationPlan(
                    planId,
                    request.getRequestId(),
                    request.getRobotId(),
                    request.getStart(),
                    request.getGoal(),
                    path,
                    request.getMapVersion(),
                    status
            );

            blackboardService.saveNavigationPlan(plan);
            updateRobotIfSuccess(request, plan, now);
            updateTask(tasks, request.getTaskId(), plan, now);
            eventPublisher.publish(new SystemEvent(null, EventType.NAVIGATION_PLAN_CREATED, SOURCE, planId, now));
            plannedRequestIds.add(request.getRequestId());

            if (status == PlanStatus.SUCCESS) {
                log.info("Generated mock plan {} for request {} robot={} pathSize={}", planId, request.getRequestId(), request.getRobotId(), path.size());
            } else {
                log.info("Failed to generate mock plan for request {}", request.getRequestId());
            }
        }
    }

    private Set<String> loadPlannedRequestIds() {
        Set<String> plannedRequestIds = new HashSet<>();
        List<NavigationPlan> plans = blackboardService.getAllNavigationPlans();
        if (plans == null || plans.isEmpty()) {
            return plannedRequestIds;
        }
        for (NavigationPlan plan : plans) {
            if (plan != null && plan.getRequestId() != null) {
                plannedRequestIds.add(plan.getRequestId());
            }
        }
        return plannedRequestIds;
    }

    private List<GridPosition> buildManhattanPath(GridPosition start, GridPosition goal) {
        List<GridPosition> path = new ArrayList<>();
        if (start == null || goal == null) {
            return path;
        }

        int currentX = start.getX();
        int currentY = start.getY();
        path.add(new GridPosition(currentX, currentY));

        while (currentX != goal.getX()) {
            currentX += currentX < goal.getX() ? 1 : -1;
            path.add(new GridPosition(currentX, currentY));
        }

        while (currentY != goal.getY()) {
            currentY += currentY < goal.getY() ? 1 : -1;
            path.add(new GridPosition(currentX, currentY));
        }

        return path;
    }

    private void updateRobotIfSuccess(NavigationRequest request, NavigationPlan plan, long now) {
        if (plan.getStatus() != PlanStatus.SUCCESS) {
            return;
        }
        RobotState robot = blackboardService.getRobot(request.getRobotId());
        if (robot == null) {
            return;
        }
        robot.setPath(plan.getPath());
        robot.setStatus(RobotStatus.WORKING);
        robot.setCommand(RobotCommand.NONE);
        robot.setLastUpdateTime(now);
        blackboardService.saveRobot(robot);
    }

    private void updateTask(List<TaskInfo> tasks, String taskId, NavigationPlan plan, long now) {
        if (tasks == null || tasks.isEmpty() || taskId == null) {
            return;
        }
        for (TaskInfo task : tasks) {
            if (task != null && taskId.equals(task.getTaskId())) {
                task.setPlanId(plan.getPlanId());
                task.setStatus(plan.getStatus() == PlanStatus.SUCCESS ? TaskStatus.EXECUTING : TaskStatus.FAILED);
                task.setUpdateTime(now);
                blackboardService.saveTask(task);
                return;
            }
        }
    }
}
