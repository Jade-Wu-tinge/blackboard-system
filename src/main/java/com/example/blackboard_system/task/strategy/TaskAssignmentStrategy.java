package com.example.blackboard_system.task.strategy;

import java.util.List;

public interface TaskAssignmentStrategy {

    List<AssignmentDecision> assign(AssignmentContext context);

    String getName();
}
