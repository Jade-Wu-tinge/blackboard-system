package com.example.blackboard_system.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MapCellUpdate {

    private int x;
    private int y;
    private int addFlags;
    private int removeFlags;
    private Double elevation;
}
