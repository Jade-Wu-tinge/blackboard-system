package com.example.blackboard_system.navigator.planner;

import com.example.blackboard_system.domain.MapState;
import com.example.blackboard_system.domain.NavigationPlan;
import com.example.blackboard_system.domain.NavigationRequest;
import com.example.blackboard_system.domain.RobotState;

public interface PathPlanner {

    NavigationPlan plan(NavigationRequest request, MapState mapState, RobotState robotState);
}
