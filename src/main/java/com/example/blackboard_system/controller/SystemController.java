package com.example.blackboard_system.controller;

import com.example.blackboard_system.common.blackboard.BlackboardKeys;
import com.example.blackboard_system.domain.SystemEvent;
import com.example.blackboard_system.enums.EventType;
import com.example.blackboard_system.ks.CoordinationRecoveryKS;
import com.example.blackboard_system.ks.TaskPlanningKS;
import com.example.blackboard_system.mq.EventPublisher;
import com.example.blackboard_system.navigator.NavigatorKS;
import com.example.blackboard_system.robot.RobotAgent;
import com.example.blackboard_system.view.ViewDTOAssembler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class SystemController {

    private static final Logger log = LoggerFactory.getLogger(SystemController.class);

    private final TaskPlanningKS taskPlanningKS;
    private final CoordinationRecoveryKS coordinationRecoveryKS;
    private final ViewDTOAssembler viewDTOAssembler;
    private final EventPublisher eventPublisher;
    private final NavigatorKS navigatorKS;
    private final RobotAgent robotAgent;

    @Value("${component.local-vehicle-search-enabled:true}")
    private boolean localVehicleSearchEnabled;

    @Value("${component.local-navigator-enabled:true}")
    private boolean localNavigatorEnabled;

    @Value("${component.local-robot-agent-enabled:true}")
    private boolean localRobotAgentEnabled;

    public SystemController(TaskPlanningKS taskPlanningKS, CoordinationRecoveryKS coordinationRecoveryKS, ViewDTOAssembler viewDTOAssembler, EventPublisher eventPublisher, NavigatorKS navigatorKS, RobotAgent robotAgent) {
        this.taskPlanningKS = taskPlanningKS;
        this.coordinationRecoveryKS = coordinationRecoveryKS;
        this.viewDTOAssembler = viewDTOAssembler;
        this.eventPublisher = eventPublisher;
        this.navigatorKS = navigatorKS;
        this.robotAgent = robotAgent;
    }

    public synchronized void tick() {
        log.info("System tick started");
        try {
            if (localVehicleSearchEnabled) {
                log.debug("Local vehicle search is enabled, but no local VehicleSearchKS bean is wired in this project");
            }
            taskPlanningKS.planTasks();
            if (localNavigatorEnabled) {
                navigatorKS.tick();
            }
            if (localRobotAgentEnabled) {
                robotAgent.proposeNextPositions();
                coordinationRecoveryKS.detectAndRecover();
                robotAgent.applyCommands();
            }
            taskPlanningKS.completeArrivedTasks();
            if (localVehicleSearchEnabled) {
                log.debug("Local vehicle search after movement skipped: no local VehicleSearchKS bean is wired in this project");
            }
            viewDTOAssembler.assembleAndSave();
            eventPublisher.publish(new SystemEvent(null, EventType.VIEW_REFRESH_REQUIRED, SystemController.class.getSimpleName(), BlackboardKeys.SIMULATION_VIEW_LATEST, System.currentTimeMillis()));
            log.info("System tick finished");
        } catch (Exception exception) {
            log.error("System tick failed", exception);
            throw new RuntimeException("System tick failed", exception);
        }
    }
}
