package com.example.blackboard_system.domain;

import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.enums.RobotCommand;
import com.example.blackboard_system.enums.RobotStatus;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RobotState {

    private String robotId;
    private GridPosition position;
    private GridPosition nextPosition;
    private GridPosition target;
    private List<GridPosition> path;
    private RobotStatus status;
    private RobotCommand command;
    private int priority;
    private int waitCount;
    private long lastUpdateTime;
}
