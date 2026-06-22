package com.example.blackboard_system.service;

import com.example.blackboard_system.blackboard.BlackboardService;
import com.example.blackboard_system.controller.SystemController;
import com.example.blackboard_system.domain.RobotState;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class AutoTickScheduler {

    private static final Logger log = LoggerFactory.getLogger(AutoTickScheduler.class);

    private final SystemController systemController;
    private final BlackboardService blackboardService;

    @Value("${simulation.auto-tick-enabled:true}")
    private boolean autoTickEnabled;

    public AutoTickScheduler(SystemController systemController, BlackboardService blackboardService) {
        this.systemController = systemController;
        this.blackboardService = blackboardService;
    }

    @Scheduled(
            initialDelayString = "${simulation.auto-tick-initial-delay-ms:1000}",
            fixedDelayString = "${simulation.auto-tick-delay-ms:1000}"
    )
    public void autoTick() {
        if (!autoTickEnabled || !isSimulationInitialized()) {
            return;
        }
        try {
            systemController.tick();
        } catch (RuntimeException exception) {
            log.warn("Auto tick failed", exception);
        }
    }

    private boolean isSimulationInitialized() {
        List<RobotState> robots = blackboardService.getAllRobots();
        return blackboardService.getMapState() != null && robots != null && !robots.isEmpty();
    }
}
