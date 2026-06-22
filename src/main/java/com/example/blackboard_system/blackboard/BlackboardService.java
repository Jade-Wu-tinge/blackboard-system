package com.example.blackboard_system.blackboard;

import com.example.blackboard_system.domain.ConflictRecord;
import com.example.blackboard_system.domain.MapState;
import com.example.blackboard_system.domain.NavigationPlan;
import com.example.blackboard_system.domain.NavigationRequest;
import com.example.blackboard_system.domain.RobotState;
import com.example.blackboard_system.domain.SimulationStateViewDTO;
import com.example.blackboard_system.domain.TaskInfo;
import java.util.List;

public interface BlackboardService {

    MapState getMapState();

    void saveMapState(MapState mapState);

    MapState getGroundTruthMap();

    void saveGroundTruthMap(MapState mapState);

    RobotState getRobot(String robotId);

    void saveRobot(RobotState robotState);

    List<RobotState> getAllRobots();

    TaskInfo getTask(String taskId);

    void saveTask(TaskInfo taskInfo);

    List<TaskInfo> getAllTasks();

    NavigationRequest getNavigationRequest(String requestId);

    void saveNavigationRequest(NavigationRequest request);

    List<NavigationRequest> getAllNavigationRequests();

    NavigationPlan getNavigationPlan(String planId);

    void saveNavigationPlan(NavigationPlan plan);

    List<NavigationPlan> getAllNavigationPlans();

    void saveConflict(ConflictRecord record);

    List<ConflictRecord> getRecentConflicts(int limit);

    SimulationStateViewDTO getLatestViewState();

    void saveViewState(SimulationStateViewDTO viewDTO);

    void clearTestData();
}
