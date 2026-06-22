package com.example.blackboard_system.domain;

import java.util.List;

public class LocalMapPatch {

    private String patchId;
    private String robotId;
    private Long baseMapVersion;
    private List<CellUpdate> cells;
    private List<MapCellUpdate> updates;
    private Long timestamp;

    public LocalMapPatch() {
    }

    public String getPatchId() {
        return patchId;
    }

    public void setPatchId(String patchId) {
        this.patchId = patchId;
    }

    public String getRobotId() {
        return robotId;
    }

    public void setRobotId(String robotId) {
        this.robotId = robotId;
    }

    public Long getBaseMapVersion() {
        return baseMapVersion;
    }

    public void setBaseMapVersion(Long baseMapVersion) {
        this.baseMapVersion = baseMapVersion;
    }

    public List<CellUpdate> getCells() {
        return cells;
    }

    public void setCells(List<CellUpdate> cells) {
        this.cells = cells;
    }

    public List<MapCellUpdate> getUpdates() {
        return updates;
    }

    public void setUpdates(List<MapCellUpdate> updates) {
        this.updates = updates;
    }

    public Long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Long timestamp) {
        this.timestamp = timestamp;
    }
}
