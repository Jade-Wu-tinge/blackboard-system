package com.example.blackboard_system.service;

import com.example.blackboard_system.domain.MapState;

public interface FrontierService {

    void recomputeFrontiers(MapState mapState);
}
