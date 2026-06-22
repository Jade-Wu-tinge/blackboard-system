package com.example.blackboard_system.domain;

import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.enums.TaskStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskInfo {

    private String taskId;
    private String robotId;
    private GridPosition target;
    private TaskStatus status;
    private String requestId;
    private String planId;
    private long createTime;
    private long updateTime;
}
