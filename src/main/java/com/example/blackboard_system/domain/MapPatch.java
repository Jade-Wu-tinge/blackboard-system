package com.example.blackboard_system.domain;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MapPatch {

    private String patchId;
    private String robotId;
    private long baseMapVersion;
    private List<MapCellUpdate> updates;
    private long timestamp;
}
