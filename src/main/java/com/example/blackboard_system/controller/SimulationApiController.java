package com.example.blackboard_system.controller;

import com.example.blackboard_system.domain.ApiResponse;
import com.example.blackboard_system.domain.ConflictRecord;
import com.example.blackboard_system.domain.NavigationPlan;
import com.example.blackboard_system.domain.NavigationRequest;
import com.example.blackboard_system.domain.RobotState;
import com.example.blackboard_system.domain.SimulationInitRequest;
import com.example.blackboard_system.domain.SimulationStateViewDTO;
import com.example.blackboard_system.domain.TaskInfo;
import com.example.blackboard_system.ks.TaskPlanningKS;
import com.example.blackboard_system.service.SimulationService;
import com.example.blackboard_system.service.SimulationRuntimeService;
import com.example.blackboard_system.task.strategy.AssignmentDecision;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/simulation")
@CrossOrigin(origins = "*")
public class SimulationApiController {

    private final SimulationService simulationService;
    private final TaskPlanningKS taskPlanningKS;
    private final SimulationRuntimeService simulationRuntimeService;

    public SimulationApiController(SimulationService simulationService, TaskPlanningKS taskPlanningKS, SimulationRuntimeService simulationRuntimeService) {
        this.simulationService = simulationService;
        this.taskPlanningKS = taskPlanningKS;
        this.simulationRuntimeService = simulationRuntimeService;
    }

    @PostMapping("/init")
    public ApiResponse init(@RequestBody(required = false) SimulationInitRequest request) {
        simulationService.init(request);
        return ApiResponse.success("simulation initialized");
    }

    @PostMapping("/tick")
    public ApiResponse tick() {
        if (simulationRuntimeService.isPaused()) {
            return ApiResponse.success("tick skipped: simulation paused");
        }
        simulationService.tick();
        return ApiResponse.success("tick ok");
    }

    @GetMapping("/paused")
    public Map<String, Boolean> getPaused() {
        return Map.of("paused", simulationRuntimeService.isPaused());
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "ok",
                "paused", simulationRuntimeService.isPaused(),
                "timestamp", System.currentTimeMillis()
        );
    }

    @PostMapping("/paused")
    public ApiResponse setPaused(@RequestBody Map<String, Boolean> body) {
        boolean paused = body != null && Boolean.TRUE.equals(body.get("paused"));
        simulationRuntimeService.setPaused(paused);
        return ApiResponse.success(paused ? "simulation paused" : "simulation resumed");
    }

    @GetMapping("/view")
    public SimulationStateViewDTO getView() {
        return simulationService.getView();
    }

    @GetMapping("/robots")
    public List<RobotState> getRobots() {
        return simulationService.getRobots();
    }

    @GetMapping("/tasks")
    public List<TaskInfo> getTasks() {
        return simulationService.getTasks();
    }

    @GetMapping("/conflicts")
    public List<ConflictRecord> getConflicts() {
        return simulationService.getConflicts();
    }

    @GetMapping("/navigation-requests")
    public List<NavigationRequest> getNavigationRequests() {
        return simulationService.getNavigationRequests();
    }

    @GetMapping("/navigation-plans")
    public List<NavigationPlan> getNavigationPlans() {
        return simulationService.getNavigationPlans();
    }

    @GetMapping("/task-planning/strategy")
    public Map<String, String> getTaskPlanningStrategy() {
        return Map.of("strategy", taskPlanningKS.getLastStrategyName());
    }

    @GetMapping("/task-planning/decisions")
    public List<AssignmentDecision> getTaskPlanningDecisions() {
        return taskPlanningKS.getLastDecisions();
    }
}
