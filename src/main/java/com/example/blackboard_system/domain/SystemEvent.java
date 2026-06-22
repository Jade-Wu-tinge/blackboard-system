package com.example.blackboard_system.domain;

import com.example.blackboard_system.enums.EventType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SystemEvent {

    private String eventId;
    private EventType type;
    private String source;
    private String refId;
    private long timestamp;
}
