package com.example.blackboard_system.navigator.planner;

import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.domain.MapState;
import com.example.blackboard_system.domain.NavigationPlan;
import com.example.blackboard_system.domain.NavigationRequest;
import com.example.blackboard_system.domain.RobotState;
import com.example.blackboard_system.enums.PlanStatus;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class CostAwareAStarPathPlanner implements PathPlanner {

    private static final double BASE_MOVE_COST = 1.0;
    private static final int[][] DIRECTIONS = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private final double uphillWeight;
    private final double downhillWeight;

    public CostAwareAStarPathPlanner() {
        this(2.0, 0.5);
    }

    public CostAwareAStarPathPlanner(double uphillWeight, double downhillWeight) {
        this.uphillWeight = uphillWeight;
        this.downhillWeight = downhillWeight;
    }

    @Override
    public NavigationPlan plan(NavigationRequest request, MapState mapState, RobotState robotState) {
        if (request == null) {
            return failedPlan(null, null, null, null, 0L);
        }

        long mapVersion = mapState == null ? request.getMapVersion() : mapState.getMapVersion();
        NavigationPlan basePlan = new NavigationPlan(
                "plan_" + UUID.randomUUID(),
                request.getRequestId(),
                request.getRobotId(),
                request.getStart(),
                request.getGoal(),
                Collections.emptyList(),
                mapVersion,
                PlanStatus.FAILED
        );

        if (request.getStart() == null || request.getGoal() == null || mapState == null || mapState.getFlags() == null) {
            return basePlan;
        }

        GridPosition start = request.getStart();
        GridPosition goal = request.getGoal();
        if (!MapPlanningRules.inBounds(mapState, start.getX(), start.getY())
                || !MapPlanningRules.inBounds(mapState, goal.getX(), goal.getY())) {
            return basePlan;
        }
        if (MapPlanningRules.isObstacle(mapState, start.getX(), start.getY())
                || MapPlanningRules.isObstacle(mapState, goal.getX(), goal.getY())) {
            basePlan.setStatus(PlanStatus.NO_PATH);
            return basePlan;
        }

        AStarResult result = search(mapState, start, goal);
        if (result.path().isEmpty()) {
            basePlan.setStatus(PlanStatus.NO_PATH);
            return basePlan;
        }

        basePlan.setPath(result.path());
        basePlan.setStatus(PlanStatus.SUCCESS);
        return basePlan;
    }

    private NavigationPlan failedPlan(String requestId, String robotId, GridPosition start, GridPosition goal, long mapVersion) {
        return new NavigationPlan("plan_" + UUID.randomUUID(), requestId, robotId, start, goal, Collections.emptyList(), mapVersion, PlanStatus.FAILED);
    }

    private AStarResult search(MapState mapState, GridPosition start, GridPosition goal) {
        String startKey = key(start.getX(), start.getY());
        String goalKey = key(goal.getX(), goal.getY());
        Map<String, Double> gScore = new HashMap<>();
        Map<String, GridPosition> previous = new HashMap<>();
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::fScore));

        gScore.put(startKey, 0.0);
        open.add(new Node(start.getX(), start.getY(), heuristic(start, goal), 0.0));

        while (!open.isEmpty()) {
            Node current = open.poll();
            String currentKey = key(current.x(), current.y());
            if (currentKey.equals(goalKey)) {
                return new AStarResult(reconstructPath(previous, start, goal), gScore.getOrDefault(goalKey, 0.0));
            }

            double currentG = gScore.getOrDefault(currentKey, Double.POSITIVE_INFINITY);
            if (current.gScore() > currentG) {
                continue;
            }

            for (int[] direction : DIRECTIONS) {
                int nextX = current.x() + direction[0];
                int nextY = current.y() + direction[1];
                if (!MapPlanningRules.inBounds(mapState, nextX, nextY)
                        || MapPlanningRules.isBlockedForPlanning(mapState, nextX, nextY, goal)) {
                    continue;
                }

                double tentativeG = currentG + BASE_MOVE_COST + heightCost(mapState, current.x(), current.y(), nextX, nextY);
                String nextKey = key(nextX, nextY);
                if (tentativeG >= gScore.getOrDefault(nextKey, Double.POSITIVE_INFINITY)) {
                    continue;
                }

                previous.put(nextKey, new GridPosition(current.x(), current.y()));
                gScore.put(nextKey, tentativeG);
                open.add(new Node(nextX, nextY, tentativeG + heuristic(nextX, nextY, goal), tentativeG));
            }
        }

        return new AStarResult(Collections.emptyList(), 0.0);
    }

    private double heightCost(MapState mapState, int fromX, int fromY, int toX, int toY) {
        double heightDiff = MapPlanningRules.elevationAt(mapState, toX, toY) - MapPlanningRules.elevationAt(mapState, fromX, fromY);
        if (heightDiff > 0) {
            return heightDiff * uphillWeight;
        }
        return Math.abs(heightDiff) * downhillWeight;
    }

    private double heuristic(GridPosition from, GridPosition to) {
        return heuristic(from.getX(), from.getY(), to);
    }

    private double heuristic(int x, int y, GridPosition goal) {
        return Math.abs(x - goal.getX()) + Math.abs(y - goal.getY());
    }

    private List<GridPosition> reconstructPath(Map<String, GridPosition> previous, GridPosition start, GridPosition goal) {
        List<GridPosition> reversed = new ArrayList<>();
        GridPosition current = new GridPosition(goal.getX(), goal.getY());

        while (!samePosition(current, start)) {
            reversed.add(current);
            current = previous.get(key(current.getX(), current.getY()));
            if (current == null) {
                return Collections.emptyList();
            }
        }

        List<GridPosition> path = new ArrayList<>();
        for (int index = reversed.size() - 1; index >= 0; index--) {
            path.add(reversed.get(index));
        }
        return path;
    }

    private boolean samePosition(GridPosition left, GridPosition right) {
        return left != null && right != null && left.getX() == right.getX() && left.getY() == right.getY();
    }

    private String key(int x, int y) {
        return x + "," + y;
    }

    private record Node(int x, int y, double fScore, double gScore) {
    }

    private record AStarResult(List<GridPosition> path, double totalCost) {
    }
}
