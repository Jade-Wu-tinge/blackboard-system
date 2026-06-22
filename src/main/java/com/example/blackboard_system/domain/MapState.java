package com.example.blackboard_system.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MapState {

    private int width;
    private int height;
    private int[][] flags;
    private double[][] elevation;
    private long mapVersion;
    private long updatedAt;
}
