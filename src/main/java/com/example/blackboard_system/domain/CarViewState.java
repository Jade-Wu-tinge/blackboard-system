package com.example.blackboard_system.domain;

import com.example.blackboard_system.common.GridPosition;
import java.util.List;

public class CarViewState {

    private String carId;
    private GridPosition position;
    private GridPosition nextPosition;
    private GridPosition target;
    private List<GridPosition> routeList;
    private String status;
    private String currentTaskId;
    private String command;
    private int waitCount;
    private int priority;
    private long lastUpdateTime;

    public CarViewState() {
    }

    public CarViewState(String carId, GridPosition position, GridPosition nextPosition, GridPosition target, List<GridPosition> routeList, String status, String currentTaskId, String command, int waitCount, int priority, long lastUpdateTime) {
        this.carId = carId;
        this.position = position;
        this.nextPosition = nextPosition;
        this.target = target;
        this.routeList = routeList;
        this.status = status;
        this.currentTaskId = currentTaskId;
        this.command = command;
        this.waitCount = waitCount;
        this.priority = priority;
        this.lastUpdateTime = lastUpdateTime;
    }

    public String getCarId() {
        return carId;
    }

    public void setCarId(String carId) {
        this.carId = carId;
    }

    public GridPosition getPosition() {
        return position;
    }

    public void setPosition(GridPosition position) {
        this.position = position;
    }

    public GridPosition getNextPosition() {
        return nextPosition;
    }

    public void setNextPosition(GridPosition nextPosition) {
        this.nextPosition = nextPosition;
    }

    public GridPosition getTarget() {
        return target;
    }

    public void setTarget(GridPosition target) {
        this.target = target;
    }

    public List<GridPosition> getRouteList() {
        return routeList;
    }

    public void setRouteList(List<GridPosition> routeList) {
        this.routeList = routeList;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getCurrentTaskId() {
        return currentTaskId;
    }

    public void setCurrentTaskId(String currentTaskId) {
        this.currentTaskId = currentTaskId;
    }

    public String getCommand() {
        return command;
    }

    public void setCommand(String command) {
        this.command = command;
    }

    public int getWaitCount() {
        return waitCount;
    }

    public void setWaitCount(int waitCount) {
        this.waitCount = waitCount;
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    public long getLastUpdateTime() {
        return lastUpdateTime;
    }

    public void setLastUpdateTime(long lastUpdateTime) {
        this.lastUpdateTime = lastUpdateTime;
    }
}
