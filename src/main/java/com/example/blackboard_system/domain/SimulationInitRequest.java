package com.example.blackboard_system.domain;

import com.example.blackboard_system.common.GridPosition;
import java.util.List;

public class SimulationInitRequest {

    private int width;
    private int height;
    private int sensorRadius;
    private Integer robotCount;
    private List<RobotInitDTO> robots;
    private List<GridPosition> obstacles;
    private List<GridPosition> targets;

    public SimulationInitRequest() {
    }

    public int getWidth() {
        return width;
    }

    public void setWidth(int width) {
        this.width = width;
    }

    public int getHeight() {
        return height;
    }

    public void setHeight(int height) {
        this.height = height;
    }

    public int getSensorRadius() {
        return sensorRadius;
    }

    public void setSensorRadius(int sensorRadius) {
        this.sensorRadius = sensorRadius;
    }

    public Integer getRobotCount() {
        return robotCount;
    }

    public void setRobotCount(Integer robotCount) {
        this.robotCount = robotCount;
    }

    public List<RobotInitDTO> getRobots() {
        return robots;
    }

    public void setRobots(List<RobotInitDTO> robots) {
        this.robots = robots;
    }

    public List<GridPosition> getObstacles() {
        return obstacles;
    }

    public void setObstacles(List<GridPosition> obstacles) {
        this.obstacles = obstacles;
    }

    public List<GridPosition> getTargets() {
        return targets;
    }

    public void setTargets(List<GridPosition> targets) {
        this.targets = targets;
    }
}
