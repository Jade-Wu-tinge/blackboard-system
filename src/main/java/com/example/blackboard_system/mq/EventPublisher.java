package com.example.blackboard_system.mq;

import com.example.blackboard_system.domain.SystemEvent;

public interface EventPublisher {

    void publish(SystemEvent event);
}
