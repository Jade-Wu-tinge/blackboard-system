package com.example.blackboard_system.task.strategy;

import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.domain.RobotState;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class NearestTaskStrategy extends AbstractTaskAssignmentStrategy {

    public static final String NAME = "NEAREST";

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
        return distance;
    }
}
