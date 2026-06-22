package com.example.blackboard_system.task.strategy;

import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.domain.RobotState;
import com.example.blackboard_system.domain.TaskInfo;
import com.example.blackboard_system.enums.TaskStatus;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class BalancedGreedyTaskStrategy extends AbstractTaskAssignmentStrategy {

    public static final String NAME = "BALANCED_GREEDY";

    @Override
    public List<AssignmentDecision> assign(AssignmentContext context) {
        return greedyAssign(context);
    }

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    protected double score(AssignmentContext context, RobotState robot, GridPosition target, int distance, int informationGain) {
        int robotLoad = activeTaskCount(context.getTasks(), robot.getRobotId()) + robot.getWaitCount();
        return distance - 2.0 * informationGain + 3.0 * robotLoad - robot.getPriority();
    }

    private int activeTaskCount(List<TaskInfo> tasks, String robotId) {
        int count = 0;
        for (TaskInfo task : tasks) {
            if (task != null && robotId.equals(task.getRobotId()) && isActiveTask(task.getStatus())) {
                count++;
            }
        }
        return count;
    }

    private boolean isActiveTask(TaskStatus status) {
        return status == TaskStatus.CREATED
                || status == TaskStatus.ASSIGNED
                || status == TaskStatus.PLANNING
                || status == TaskStatus.EXECUTING
                || status == TaskStatus.BLOCKED;
    }
}
