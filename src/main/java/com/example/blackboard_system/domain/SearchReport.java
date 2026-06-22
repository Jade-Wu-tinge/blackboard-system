package com.example.blackboard_system.domain;

import com.example.blackboard_system.common.GridPosition;
import java.util.List;

public class SearchReport {

    private String reportId;
    private String robotId;
    private GridPosition position;
    private Integer sensorRadius;
    private List<GridPosition> exploredCells;
    private List<GridPosition> discoveredFrontiers;
    private List<GridPosition> discoveredObstacles;
    private List<GridPosition> searchedCells;
    private String detail;
    private Long timestamp;

    public SearchReport() {
    }

    public String getReportId() {
        return reportId;
    }

    public void setReportId(String reportId) {
        this.reportId = reportId;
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

    public Integer getSensorRadius() {
        return sensorRadius;
    }

    public void setSensorRadius(Integer sensorRadius) {
        this.sensorRadius = sensorRadius;
    }

    public List<GridPosition> getExploredCells() {
        return exploredCells;
    }

    public void setExploredCells(List<GridPosition> exploredCells) {
        this.exploredCells = exploredCells;
    }

    public List<GridPosition> getDiscoveredFrontiers() {
        return discoveredFrontiers;
    }

    public void setDiscoveredFrontiers(List<GridPosition> discoveredFrontiers) {
        this.discoveredFrontiers = discoveredFrontiers;
    }

    public List<GridPosition> getDiscoveredObstacles() {
        return discoveredObstacles;
    }

    public void setDiscoveredObstacles(List<GridPosition> discoveredObstacles) {
        this.discoveredObstacles = discoveredObstacles;
    }

    public List<GridPosition> getSearchedCells() {
        return searchedCells;
    }

    public void setSearchedCells(List<GridPosition> searchedCells) {
        this.searchedCells = searchedCells;
    }

    public String getDetail() {
        return detail;
    }

    public void setDetail(String detail) {
        this.detail = detail;
    }

    public Long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Long timestamp) {
        this.timestamp = timestamp;
    }
}
