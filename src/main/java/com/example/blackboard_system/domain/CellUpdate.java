package com.example.blackboard_system.domain;

import com.example.blackboard_system.common.GridPosition;

public class CellUpdate {

    private GridPosition position;
    private Integer flag;
    private Double elevation;

    public CellUpdate() {
    }

    public GridPosition getPosition() {
        return position;
    }

    public void setPosition(GridPosition position) {
        this.position = position;
    }

    public Integer getFlag() {
        return flag;
    }

    public void setFlag(Integer flag) {
        this.flag = flag;
    }

    public Double getElevation() {
        return elevation;
    }

    public void setElevation(Double elevation) {
        this.elevation = elevation;
    }
}
