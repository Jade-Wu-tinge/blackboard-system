package com.example.blackboard_system.ks;

import com.example.blackboard_system.task.strategy.AssignmentDecision;
import java.util.List;

public interface TaskPlanningKS {

    void planTasks();

    boolean completeArrivedTasks();

    String getLastStrategyName();

    List<AssignmentDecision> getLastDecisions();
}
