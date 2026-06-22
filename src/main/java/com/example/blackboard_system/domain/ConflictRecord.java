package com.example.blackboard_system.domain;

import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.enums.ConflictType;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ConflictRecord {

    private String conflictId;
    private ConflictType type;
    private List<String> robotIds;
    private GridPosition position;
    private String action;
    private long timestamp;
}
