package com.example.blackboard_system.service;

import com.example.blackboard_system.domain.ConflictRecord;
import com.example.blackboard_system.domain.NavigationPlan;
import com.example.blackboard_system.domain.NavigationRequest;
import com.example.blackboard_system.domain.RobotState;
import com.example.blackboard_system.domain.SimulationInitRequest;
import com.example.blackboard_system.domain.SimulationStateViewDTO;
import com.example.blackboard_system.domain.TaskInfo;
import java.util.List;

public interface SimulationService {

    void init(SimulationInitRequest request);

    void tick();

    SimulationStateViewDTO getView();

    List<RobotState> getRobots();

    List<TaskInfo> getTasks();

    List<ConflictRecord> getConflicts();

    List<NavigationRequest> getNavigationRequests();

    List<NavigationPlan> getNavigationPlans();
}
