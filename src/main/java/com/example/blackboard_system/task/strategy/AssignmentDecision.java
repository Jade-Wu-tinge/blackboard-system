package com.example.blackboard_system.task.strategy;

import com.example.blackboard_system.common.GridPosition;

public class AssignmentDecision {

    private String robotId;
    private GridPosition target;
    private String strategyName;
    private int distance;
    private int informationGain;
    private double score;

    public AssignmentDecision() {
    }

    public AssignmentDecision(String robotId, GridPosition target, String strategyName, int distance, int informationGain, double score) {
        this.robotId = robotId;
        this.target = target;
        this.strategyName = strategyName;
        this.distance = distance;
        this.informationGain = informationGain;
        this.score = score;
    }

    public String getRobotId() {
        return robotId;
    }

    public void setRobotId(String robotId) {
        this.robotId = robotId;
    }

    public GridPosition getTarget() {
        return target;
    }

    public void setTarget(GridPosition target) {
        this.target = target;
    }

    public String getStrategyName() {
        return strategyName;
    }

    public void setStrategyName(String strategyName) {
        this.strategyName = strategyName;
    }

    public int getDistance() {
        return distance;
    }

    public void setDistance(int distance) {
        this.distance = distance;
    }

    public int getInformationGain() {
        return informationGain;
    }

    public void setInformationGain(int informationGain) {
        this.informationGain = informationGain;
    }

    public double getScore() {
        return score;
    }

    public void setScore(double score) {
        this.score = score;
    }
}
