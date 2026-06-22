package com.example.blackboard_system.domain;

import com.example.blackboard_system.common.GridPosition;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NavigationRequest {

    private String requestId;
    private String robotId;
    private GridPosition start;
    private GridPosition goal;
    private String taskId;
    private long mapVersion;
}
