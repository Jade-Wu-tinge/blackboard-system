package com.example.blackboard_system.domain;

import com.example.blackboard_system.common.GridPosition;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskViewState {

    private String taskId;
    private String robotId;
    private GridPosition target;
    private String status;
}
