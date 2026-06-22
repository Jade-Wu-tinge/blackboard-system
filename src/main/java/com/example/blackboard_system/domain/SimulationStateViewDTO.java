package com.example.blackboard_system.domain;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SimulationStateViewDTO {

    private long tick;
    private MapViewDTO map;
    private List<CarViewState> cars;
    private List<TaskViewState> tasks;
    private List<ConflictRecord> conflicts;
    private double exploredPercent;
}
