package com.example.blackboard_system.task.strategy;

import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.domain.MapState;
import com.example.blackboard_system.domain.RobotState;
import com.example.blackboard_system.domain.TaskInfo;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class AssignmentContext {

    private final MapState mapState;
    private final List<RobotState> robots;
    private final List<TaskInfo> tasks;
    private final List<GridPosition> candidateTargets;
    private final Map<String, Integer> informationGainMap;
    private final long currentTime;

    public AssignmentContext(MapState mapState, List<RobotState> robots, List<TaskInfo> tasks, List<GridPosition> candidateTargets, Map<String, Integer> informationGainMap, long currentTime) {
        this.mapState = mapState;
        this.robots = robots == null ? Collections.emptyList() : robots;
        this.tasks = tasks == null ? Collections.emptyList() : tasks;
        this.candidateTargets = candidateTargets == null ? Collections.emptyList() : candidateTargets;
        this.informationGainMap = informationGainMap == null ? Collections.emptyMap() : informationGainMap;
        this.currentTime = currentTime;
    }

    public MapState getMapState() {
        return mapState;
    }

    public List<RobotState> getRobots() {
        return robots;
    }

    public List<TaskInfo> getTasks() {
        return tasks;
    }

    public List<GridPosition> getCandidateTargets() {
        return candidateTargets;
    }

    public Map<String, Integer> getInformationGainMap() {
        return informationGainMap;
    }

    public long getCurrentTime() {
        return currentTime;
    }
}
