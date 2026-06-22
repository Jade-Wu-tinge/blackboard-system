package com.example.blackboard_system.controller;

import com.example.blackboard_system.blackboard.BlackboardService;
import com.example.blackboard_system.common.GridPosition;
import com.example.blackboard_system.common.MapCellFlag;
import com.example.blackboard_system.common.blackboard.BlackboardKeys;
import com.example.blackboard_system.domain.ApiResponse;
import com.example.blackboard_system.domain.CellUpdate;
import com.example.blackboard_system.domain.ConflictRecord;
import com.example.blackboard_system.domain.LocalMapPatch;
import com.example.blackboard_system.domain.MapCellUpdate;
import com.example.blackboard_system.domain.MapPatch;
import com.example.blackboard_system.domain.MapState;
import com.example.blackboard_system.domain.NavigationPlan;
import com.example.blackboard_system.domain.NavigationRequest;
import com.example.blackboard_system.domain.RobotState;
import com.example.blackboard_system.domain.SearchReport;
import com.example.blackboard_system.domain.SimulationStateViewDTO;
import com.example.blackboard_system.domain.TaskInfo;
import com.example.blackboard_system.enums.PlanStatus;
import com.example.blackboard_system.enums.RobotCommand;
import com.example.blackboard_system.enums.RobotStatus;
import com.example.blackboard_system.service.FrontierService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/blackboard")
public class BlackboardApiController {

    private final BlackboardService blackboardService;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final FrontierService frontierService;

    public BlackboardApiController(BlackboardService blackboardService, StringRedisTemplate stringRedisTemplate, ObjectMapper objectMapper, FrontierService frontierService) {
        this.blackboardService = blackboardService;
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
        this.frontierService = frontierService;
    }

    @GetMapping("/map-state")
    public MapState getMapState() {
        return blackboardService.getMapState();
    }

    @GetMapping("/ground-truth/map-state")
    public MapState getGroundTruthMapState() {
        return blackboardService.getGroundTruthMap();
    }

    @PutMapping("/map-state")
    public ApiResponse saveMapState(@RequestBody MapState mapState) {
        if (mapState == null) {
            return new ApiResponse(false, "map state must not be null", null);
        }
        blackboardService.saveMapState(mapState);
        return ApiResponse.success("map state saved");
    }

    @PostMapping("/map-patches")
    public ApiResponse applyMapPatch(@RequestBody MapPatch patch) {
        MapState mapState = blackboardService.getMapState();
        if (mapState == null || mapState.getFlags() == null) {
            return new ApiResponse(false, "map state not found", null);
        }

        boolean updated = false;
        if (patch != null && patch.getUpdates() != null) {
            for (MapCellUpdate update : patch.getUpdates()) {
                if (update == null || !inBounds(mapState, update.getX(), update.getY())) {
                    continue;
                }
                int x = update.getX();
                int y = update.getY();
                int value = mapState.getFlags()[x][y];
                value = MapCellFlag.removeFlag(value, update.getRemoveFlags());
                value = MapCellFlag.addFlag(value, update.getAddFlags());
                mapState.getFlags()[x][y] = value;
                if (update.getElevation() != null && hasElevationCell(mapState, x, y)) {
                    mapState.getElevation()[x][y] = update.getElevation();
                }
                updated = true;
            }
        }

        saveMapIfUpdated(mapState, patch == null ? null : patch.getTimestamp(), updated);
        return ApiResponse.success("map patch applied");
    }

    @GetMapping("/robot-states")
    public List<RobotState> getRobotStates() {
        return blackboardService.getAllRobots();
    }

    @GetMapping("/robot-states/{robotId}")
    public RobotState getRobotState(@PathVariable String robotId) {
        return blackboardService.getRobot(robotId);
    }

    @PutMapping("/robot-states/{robotId}")
    public ApiResponse saveRobotState(@PathVariable String robotId, @RequestBody RobotState robotState) {
        if (robotState == null) {
            return new ApiResponse(false, "robot state must not be null", null);
        }
        robotState.setRobotId(robotId);
        blackboardService.saveRobot(robotState);
        return ApiResponse.success("robot state saved");
    }

    @GetMapping("/tasks")
    public List<TaskInfo> getTasks() {
        return blackboardService.getAllTasks();
    }

    @GetMapping("/tasks/{taskId}")
    public TaskInfo getTask(@PathVariable String taskId) {
        return blackboardService.getTask(taskId);
    }

    @PutMapping("/tasks/{taskId}")
    public ApiResponse saveTask(@PathVariable String taskId, @RequestBody TaskInfo taskInfo) {
        if (taskInfo == null) {
            return new ApiResponse(false, "task info must not be null", null);
        }
        taskInfo.setTaskId(taskId);
        blackboardService.saveTask(taskInfo);
        return ApiResponse.success("task saved");
    }

    @GetMapping("/navigation-requests")
    public List<NavigationRequest> getNavigationRequests() {
        return blackboardService.getAllNavigationRequests();
    }

    @GetMapping("/navigation-requests/pending")
    public List<NavigationRequest> getPendingNavigationRequests() {
        List<NavigationRequest> requests = blackboardService.getAllNavigationRequests();
        List<NavigationPlan> plans = blackboardService.getAllNavigationPlans();
        if (requests == null || requests.isEmpty()) {
            return Collections.emptyList();
        }

        Map<String, RobotState> robotsById = new HashMap<>();
        for (RobotState robot : nullSafeRobots(blackboardService.getAllRobots())) {
            if (robot != null && robot.getRobotId() != null) {
                robotsById.put(robot.getRobotId(), robot);
            }
        }

        List<NavigationRequest> pending = new ArrayList<>();
        for (NavigationRequest request : requests) {
            if (request == null || request.getRequestId() == null) {
                continue;
            }
            RobotState robot = robotsById.get(request.getRobotId());
            boolean needsReplan = robot != null && robot.getCommand() == RobotCommand.REPLAN;
            if (!hasPlanForRequest(plans, request.getRequestId()) || needsReplan) {
                pending.add(request);
            }
        }
        return pending;
    }

    private List<RobotState> nullSafeRobots(List<RobotState> robots) {
        return robots == null ? Collections.emptyList() : robots;
    }

    @GetMapping("/navigation-requests/{requestId}")
    public NavigationRequest getNavigationRequest(@PathVariable String requestId) {
        return blackboardService.getNavigationRequest(requestId);
    }

    @PutMapping("/navigation-requests/{requestId}")
    public ApiResponse saveNavigationRequest(@PathVariable String requestId, @RequestBody NavigationRequest request) {
        if (request == null) {
            return new ApiResponse(false, "navigation request must not be null", null);
        }
        request.setRequestId(requestId);
        blackboardService.saveNavigationRequest(request);
        return ApiResponse.success("navigation request saved");
    }

    @GetMapping("/navigation-plans")
    public List<NavigationPlan> getNavigationPlans() {
        return blackboardService.getAllNavigationPlans();
    }

    @GetMapping("/navigation-plans/{planId}")
    public NavigationPlan getNavigationPlan(@PathVariable String planId) {
        return blackboardService.getNavigationPlan(planId);
    }

    @PostMapping("/navigation-plans")
    public ApiResponse saveNavigationPlan(@RequestBody NavigationPlan plan) {
        if (plan == null) {
            return new ApiResponse(false, "navigation plan must not be null", null);
        }
        blackboardService.saveNavigationPlan(plan);
        syncRobotPathIfNeeded(plan);
        return ApiResponse.success("navigation plan saved");
    }

    @GetMapping("/conflicts")
    public List<ConflictRecord> getConflicts() {
        return blackboardService.getRecentConflicts(50);
    }

    @PostMapping("/conflicts")
    public ApiResponse saveConflict(@RequestBody ConflictRecord record) {
        if (record == null) {
            return new ApiResponse(false, "conflict record must not be null", null);
        }
        if (record.getConflictId() == null || record.getConflictId().isBlank()) {
            record.setConflictId("conflict_" + UUID.randomUUID());
        }
        blackboardService.saveConflict(record);
        return ApiResponse.success("conflict saved");
    }

    @GetMapping("/view/latest")
    public SimulationStateViewDTO getLatestView() {
        return blackboardService.getLatestViewState();
    }

    @PutMapping("/view/latest")
    public ApiResponse saveLatestView(@RequestBody SimulationStateViewDTO view) {
        if (view == null) {
            return new ApiResponse(false, "view must not be null", null);
        }
        blackboardService.saveViewState(view);
        return ApiResponse.success("view saved");
    }

    @PostMapping("/local-map-patches")
    public ApiResponse applyLocalMapPatch(@RequestBody LocalMapPatch patch) {
        MapState mapState = blackboardService.getMapState();
        if (mapState == null || mapState.getFlags() == null) {
            return new ApiResponse(false, "map state not found", null);
        }

        boolean updated = false;
        if (patch != null && patch.getCells() != null) {
            for (CellUpdate cell : patch.getCells()) {
                if (cell == null || !inBounds(mapState, cell.getPosition())) {
                    continue;
                }
                int x = cell.getPosition().getX();
                int y = cell.getPosition().getY();
                if (cell.getFlag() != null) {
                    int current = mapState.getFlags()[x][y];
                    int incoming = cell.getFlag();
                    if (MapCellFlag.hasFlag(current, MapCellFlag.OBSTACLE) && !MapCellFlag.hasFlag(incoming, MapCellFlag.OBSTACLE)) {
                        continue;
                    }
                    if (MapCellFlag.hasFlag(incoming, MapCellFlag.FRONTIER)) {
                        incoming = MapCellFlag.addFlag(incoming, MapCellFlag.EXPLORED);
                    }
                    mapState.getFlags()[x][y] = incoming;
                    updated = true;
                }
                if (cell.getElevation() != null && mapState.getElevation() != null && x < mapState.getElevation().length && mapState.getElevation()[x] != null && y < mapState.getElevation()[x].length) {
                    mapState.getElevation()[x][y] = cell.getElevation();
                    updated = true;
                }
            }
        }
        if (patch != null && patch.getUpdates() != null) {
            for (MapCellUpdate update : patch.getUpdates()) {
                updated = applyMapCellUpdate(mapState, update) || updated;
            }
        }

        saveMapIfUpdated(mapState, patch == null ? null : patch.getTimestamp(), updated);
        return ApiResponse.success("local map patch applied");
    }

    @GetMapping("/search-reports")
    public List<SearchReport> getSearchReports(@RequestParam(defaultValue = "20") int limit) {
        List<SearchReport> reports = readSearchReports();
        reports.sort((left, right) -> Long.compare(searchReportTimestamp(right), searchReportTimestamp(left)));
        if (limit <= 0 || reports.size() <= limit) {
            return reports;
        }
        return new ArrayList<>(reports.subList(0, limit));
    }

    @PostMapping("/search-reports")
    public ApiResponse saveSearchReport(@RequestBody SearchReport report) {
        if (report == null) {
            return new ApiResponse(false, "search report must not be null", null);
        }
        if (report.getReportId() == null || report.getReportId().isBlank()) {
            report.setReportId("search_report_" + UUID.randomUUID());
        }
        if (report.getTimestamp() == null) {
            report.setTimestamp(System.currentTimeMillis());
        }

        saveSearchReportJson(report);
        applySearchReportToMap(report);
        return ApiResponse.success("search report saved");
    }

    private boolean hasPlanForRequest(List<NavigationPlan> plans, String requestId) {
        if (plans == null || plans.isEmpty()) {
            return false;
        }
        for (NavigationPlan plan : plans) {
            if (plan != null && requestId.equals(plan.getRequestId())) {
                return true;
            }
        }
        return false;
    }

    private void syncRobotPathIfNeeded(NavigationPlan plan) {
        if (plan.getRobotId() == null) {
            return;
        }
        RobotState robot = blackboardService.getRobot(plan.getRobotId());
        if (robot == null) {
            return;
        }
        robot.setNextPosition(null);
        if (plan.getGoal() != null) {
            robot.setTarget(plan.getGoal());
        }
        if (plan.getStatus() == PlanStatus.SUCCESS && plan.getPath() != null && !plan.getPath().isEmpty()) {
            robot.setPath(new ArrayList<>(plan.getPath()));
            robot.setStatus(RobotStatus.WORKING);
            robot.setCommand(RobotCommand.MOVE);
        } else {
            robot.setPath(plan.getPath() == null ? new ArrayList<>() : new ArrayList<>(plan.getPath()));
            robot.setStatus(RobotStatus.BLOCKED);
            robot.setCommand(RobotCommand.REPLAN);
        }
        robot.setLastUpdateTime(System.currentTimeMillis());
        blackboardService.saveRobot(robot);
    }

    private void saveSearchReportJson(SearchReport report) {
        try {
            stringRedisTemplate.opsForValue().set(BlackboardKeys.searchReportKey(report.getReportId()), objectMapper.writeValueAsString(report));
            stringRedisTemplate.opsForSet().add(BlackboardKeys.SEARCH_REPORT_IDS, report.getReportId());
        } catch (JsonProcessingException exception) {
            throw new RuntimeException("Failed to save search report: " + report.getReportId(), exception);
        }
    }

    private List<SearchReport> readSearchReports() {
        var ids = stringRedisTemplate.opsForSet().members(BlackboardKeys.SEARCH_REPORT_IDS);
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        List<SearchReport> reports = new ArrayList<>();
        for (String id : ids) {
            String json = stringRedisTemplate.opsForValue().get(BlackboardKeys.searchReportKey(id));
            if (json == null) {
                continue;
            }
            try {
                reports.add(objectMapper.readValue(json, SearchReport.class));
            } catch (JsonProcessingException exception) {
                throw new RuntimeException("Failed to read search report: " + id, exception);
            }
        }
        return reports;
    }

    private long searchReportTimestamp(SearchReport report) {
        if (report == null) {
            return Long.MIN_VALUE;
        }
        Long timestamp = report.getTimestamp();
        if (timestamp == null) {
            return Long.MIN_VALUE;
        }
        return Long.parseLong(timestamp.toString());
    }

    private void saveMapIfUpdated(MapState mapState, Long timestamp, boolean updated) {
        if (!updated) {
            return;
        }
        mapState.setUpdatedAt(timestamp == null ? System.currentTimeMillis() : timestamp);
        frontierService.recomputeFrontiers(mapState);
    }

    private boolean applyMapCellUpdate(MapState mapState, MapCellUpdate update) {
        if (update == null || !inBounds(mapState, update.getX(), update.getY())) {
            return false;
        }
        int x = update.getX();
        int y = update.getY();
        int current = mapState.getFlags()[x][y];
        int next = MapCellFlag.removeFlag(current, update.getRemoveFlags());
        next = MapCellFlag.addFlag(next, update.getAddFlags());
        if (MapCellFlag.hasFlag(current, MapCellFlag.OBSTACLE) && !MapCellFlag.hasFlag(next, MapCellFlag.OBSTACLE)) {
            next = MapCellFlag.addFlag(next, MapCellFlag.OBSTACLE);
        }
        mapState.getFlags()[x][y] = next;
        if (update.getElevation() != null && hasElevationCell(mapState, x, y)) {
            mapState.getElevation()[x][y] = update.getElevation();
        }
        return current != next || update.getElevation() != null;
    }

    private void applySearchReportToMap(SearchReport report) {
        MapState mapState = blackboardService.getMapState();
        if (mapState == null || mapState.getFlags() == null) {
            return;
        }
        boolean updated = false;
        for (GridPosition searchedCell : nullSafePositions(report.getSearchedCells())) {
            if (inBounds(mapState, searchedCell)) {
                int x = searchedCell.getX();
                int y = searchedCell.getY();
                if (!MapCellFlag.hasFlag(mapState.getFlags()[x][y], MapCellFlag.OBSTACLE)) {
                    mapState.getFlags()[x][y] = MapCellFlag.addFlag(mapState.getFlags()[x][y], MapCellFlag.EXPLORED);
                    mapState.getFlags()[x][y] = MapCellFlag.removeFlag(mapState.getFlags()[x][y], MapCellFlag.FRONTIER);
                    updated = true;
                }
            }
        }
        for (GridPosition exploredCell : nullSafePositions(report.getExploredCells())) {
            if (inBounds(mapState, exploredCell)) {
                int x = exploredCell.getX();
                int y = exploredCell.getY();
                if (!MapCellFlag.hasFlag(mapState.getFlags()[x][y], MapCellFlag.OBSTACLE)) {
                    mapState.getFlags()[x][y] = MapCellFlag.addFlag(mapState.getFlags()[x][y], MapCellFlag.EXPLORED);
                    mapState.getFlags()[x][y] = MapCellFlag.removeFlag(mapState.getFlags()[x][y], MapCellFlag.FRONTIER);
                    updated = true;
                }
            }
        }
        for (GridPosition obstacle : nullSafePositions(report.getDiscoveredObstacles())) {
            if (inBounds(mapState, obstacle)) {
                int x = obstacle.getX();
                int y = obstacle.getY();
                mapState.getFlags()[x][y] = MapCellFlag.addFlag(mapState.getFlags()[x][y], MapCellFlag.OBSTACLE);
                mapState.getFlags()[x][y] = MapCellFlag.removeFlag(mapState.getFlags()[x][y], MapCellFlag.FRONTIER);
                mapState.getFlags()[x][y] = MapCellFlag.removeFlag(mapState.getFlags()[x][y], MapCellFlag.ASSIGNED);
                updated = true;
            }
        }
        for (GridPosition frontier : nullSafePositions(report.getDiscoveredFrontiers())) {
            if (inBounds(mapState, frontier)) {
                int x = frontier.getX();
                int y = frontier.getY();
                if (!MapCellFlag.hasFlag(mapState.getFlags()[x][y], MapCellFlag.OBSTACLE)) {
                    mapState.getFlags()[x][y] = MapCellFlag.addFlag(mapState.getFlags()[x][y], MapCellFlag.EXPLORED);
                    mapState.getFlags()[x][y] = MapCellFlag.addFlag(mapState.getFlags()[x][y], MapCellFlag.FRONTIER);
                    updated = true;
                }
            }
        }
        if (updated) {
            mapState.setMapVersion(mapState.getMapVersion() + 1);
            mapState.setUpdatedAt(report.getTimestamp());
            blackboardService.saveMapState(mapState);
            frontierService.recomputeFrontiers(mapState);
            blackboardService.saveMapState(mapState);
        }
    }

    private List<GridPosition> nullSafePositions(List<GridPosition> positions) {
        return positions == null ? Collections.emptyList() : positions;
    }

    private boolean inBounds(MapState mapState, GridPosition position) {
        return position != null
                && position.getX() >= 0
                && position.getY() >= 0
                && position.getX() < mapState.getWidth()
                && position.getY() < mapState.getHeight()
                && position.getX() < mapState.getFlags().length
                && mapState.getFlags()[position.getX()] != null
                && position.getY() < mapState.getFlags()[position.getX()].length;
    }

    private boolean inBounds(MapState mapState, int x, int y) {
        return mapState != null
                && mapState.getFlags() != null
                && x >= 0
                && y >= 0
                && x < mapState.getWidth()
                && y < mapState.getHeight()
                && x < mapState.getFlags().length
                && mapState.getFlags()[x] != null
                && y < mapState.getFlags()[x].length;
    }

    private boolean hasElevationCell(MapState mapState, int x, int y) {
        return mapState.getElevation() != null
                && x < mapState.getElevation().length
                && mapState.getElevation()[x] != null
                && y < mapState.getElevation()[x].length;
    }
}
