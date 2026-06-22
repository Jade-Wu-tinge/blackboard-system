package com.example.blackboard_system.task.strategy;

import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.domain.RobotState;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

abstract class AbstractTaskAssignmentStrategy implements TaskAssignmentStrategy {

    protected List<AssignmentDecision> greedyAssign(AssignmentContext context) {
        List<AssignmentDecision> candidates = new ArrayList<>();
        for (RobotState robot : context.getRobots()) {
            if (robot == null || robot.getRobotId() == null || robot.getPosition() == null) {
                continue;
            }
            for (GridPosition target : context.getCandidateTargets()) {
                if (target == null) {
                    continue;
                }
                int distance = distance(robot.getPosition(), target);
                int informationGain = informationGain(context, target);
                double score = score(context, robot, target, distance, informationGain);
                candidates.add(new AssignmentDecision(robot.getRobotId(), copyPosition(target), getName(), distance, informationGain, score));
            }
        }

        candidates.sort(Comparator.comparingDouble(AssignmentDecision::getScore)
                .thenComparingInt(AssignmentDecision::getDistance)
                .thenComparing(AssignmentDecision::getRobotId)
                .thenComparing(decision -> positionKey(decision.getTarget())));

        List<AssignmentDecision> decisions = new ArrayList<>();
        Set<String> assignedRobots = new HashSet<>();
        Set<String> assignedTargets = new HashSet<>();
        for (AssignmentDecision candidate : candidates) {
            String targetKey = positionKey(candidate.getTarget());
            if (assignedRobots.contains(candidate.getRobotId()) || assignedTargets.contains(targetKey)) {
                continue;
            }
            assignedRobots.add(candidate.getRobotId());
            assignedTargets.add(targetKey);
            decisions.add(candidate);
        }
        return decisions;
    }

    protected abstract double score(AssignmentContext context, RobotState robot, GridPosition target, int distance, int informationGain);

    protected int informationGain(AssignmentContext context, GridPosition target) {
        return context.getInformationGainMap().getOrDefault(positionKey(target), 0);
    }

    protected int distance(GridPosition left, GridPosition right) {
        return Math.abs(left.getX() - right.getX()) + Math.abs(left.getY() - right.getY());
    }

    protected String positionKey(GridPosition position) {
        return position.getX() + "," + position.getY();
    }

    protected GridPosition copyPosition(GridPosition position) {
        return new GridPosition(position.getX(), position.getY());
    }
}
