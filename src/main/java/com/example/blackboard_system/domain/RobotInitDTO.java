package com.example.blackboard_system.domain;

import com.example.blackboard_system.common.GridPosition;

public class RobotInitDTO {

    private String robotId;
    private GridPosition position;
    private Integer priority;

    public RobotInitDTO() {
    }

    public String getRobotId() {
        return robotId;
    }

    public void setRobotId(String robotId) {
        this.robotId = robotId;
    }

    public GridPosition getPosition() {
        return position;
    }

    public void setPosition(GridPosition position) {
        this.position = position;
    }

    public Integer getPriority() {
        return priority;
    }

    public void setPriority(Integer priority) {
        this.priority = priority;
    }
}
