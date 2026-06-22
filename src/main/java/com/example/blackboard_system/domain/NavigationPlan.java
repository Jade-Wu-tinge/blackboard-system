package com.example.blackboard_system.domain;

import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.enums.PlanStatus;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NavigationPlan {

    private String planId;
    private String requestId;
    private String robotId;
    private GridPosition start;
    private GridPosition goal;
    private List<GridPosition> path;
    private long mapVersion;
    private PlanStatus status;
}
