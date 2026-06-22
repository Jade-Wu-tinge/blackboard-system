package com.example.blackboard_system.task.strategy;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class TaskAssignmentStrategySelector {

    private final Map<String, TaskAssignmentStrategy> strategiesByName = new HashMap<>();

    public TaskAssignmentStrategySelector(List<TaskAssignmentStrategy> strategies) {
        for (TaskAssignmentStrategy strategy : strategies) {
            strategiesByName.put(strategy.getName(), strategy);
        }
    }

    public TaskAssignmentStrategy select(AssignmentContext context) {
        int robotCount = context.getRobots().size();
        int targetCount = context.getCandidateTargets().size();

        if (robotCount <= 1) {
            return getRequired(NearestTaskStrategy.NAME);
        }
        if (targetCount <= 2) {
            return getRequired(NearestTaskStrategy.NAME);
        }
        if (robotCount >= 3 || targetCount >= 6) {
            return getRequired(BalancedGreedyTaskStrategy.NAME);
        }
        return getRequired(ScoreGreedyTaskStrategy.NAME);
    }

    private TaskAssignmentStrategy getRequired(String name) {
        TaskAssignmentStrategy strategy = strategiesByName.get(name);
        if (strategy == null) {
            throw new IllegalStateException("Task assignment strategy not found: " + name);
        }
        return strategy;
    }
}
