package com.example.blackboard_system.blackboard;

import com.example.blackboard_system.common.blackboard.BlackboardKeys;
import com.example.blackboard_system.domain.ConflictRecord;
import com.example.blackboard_system.domain.MapState;
import com.example.blackboard_system.domain.NavigationPlan;
import com.example.blackboard_system.domain.NavigationRequest;
import com.example.blackboard_system.domain.RobotState;
import com.example.blackboard_system.domain.SimulationStateViewDTO;
import com.example.blackboard_system.domain.TaskInfo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class RedisBlackboardService implements BlackboardService {

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    public RedisBlackboardService(StringRedisTemplate stringRedisTemplate, ObjectMapper objectMapper) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public MapState getMapState() {
        return readJson(BlackboardKeys.MAP_STATE, MapState.class);
    }

    @Override
    public void saveMapState(MapState mapState) {
        if (mapState == null) {
            throw new IllegalArgumentException("mapState must not be null");
        }
        saveJson(BlackboardKeys.MAP_STATE, mapState);
    }

    @Override
    public MapState getGroundTruthMap() {
        return readJson(BlackboardKeys.GROUND_TRUTH_MAP, MapState.class);
    }

    @Override
    public void saveGroundTruthMap(MapState mapState) {
        if (mapState == null) {
            throw new IllegalArgumentException("groundTruthMap must not be null");
        }
        saveJson(BlackboardKeys.GROUND_TRUTH_MAP, mapState);
    }

    @Override
    public RobotState getRobot(String robotId) {
        if (robotId == null) {
            return null;
        }
        return readJson(BlackboardKeys.robotStateKey(robotId), RobotState.class);
    }

    @Override
    public void saveRobot(RobotState robotState) {
        if (robotState == null) {
            throw new IllegalArgumentException("robotState must not be null");
        }
        if (robotState.getRobotId() == null) {
            throw new IllegalArgumentException("robotId must not be null");
        }
        saveJson(BlackboardKeys.robotStateKey(robotState.getRobotId()), robotState);
        stringRedisTemplate.opsForSet().add(BlackboardKeys.ROBOT_IDS, robotState.getRobotId());
    }

    @Override
    public List<RobotState> getAllRobots() {
        return readAllFromSet(BlackboardKeys.ROBOT_IDS, id -> getRobot(id));
    }

    @Override
    public TaskInfo getTask(String taskId) {
        if (taskId == null) {
            return null;
        }
        return readJson(BlackboardKeys.taskInfoKey(taskId), TaskInfo.class);
    }

    @Override
    public void saveTask(TaskInfo taskInfo) {
        if (taskInfo == null) {
            throw new IllegalArgumentException("taskInfo must not be null");
        }
        if (taskInfo.getTaskId() == null) {
            throw new IllegalArgumentException("taskId must not be null");
        }
        saveJson(BlackboardKeys.taskInfoKey(taskInfo.getTaskId()), taskInfo);
        stringRedisTemplate.opsForSet().add(BlackboardKeys.TASK_IDS, taskInfo.getTaskId());
    }

    @Override
    public List<TaskInfo> getAllTasks() {
        return readAllFromSet(BlackboardKeys.TASK_IDS, id -> getTask(id));
    }

    @Override
    public NavigationRequest getNavigationRequest(String requestId) {
        if (requestId == null) {
            return null;
        }
        return readJson(BlackboardKeys.navigationRequestKey(requestId), NavigationRequest.class);
    }

    @Override
    public void saveNavigationRequest(NavigationRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("navigationRequest must not be null");
        }
        if (request.getRequestId() == null) {
            throw new IllegalArgumentException("requestId must not be null");
        }
        saveJson(BlackboardKeys.navigationRequestKey(request.getRequestId()), request);
        stringRedisTemplate.opsForSet().add(BlackboardKeys.NAV_REQUEST_IDS, request.getRequestId());
    }

    @Override
    public List<NavigationRequest> getAllNavigationRequests() {
        return readAllFromSet(BlackboardKeys.NAV_REQUEST_IDS, id -> getNavigationRequest(id));
    }

    @Override
    public NavigationPlan getNavigationPlan(String planId) {
        if (planId == null) {
            return null;
        }
        return readJson(BlackboardKeys.navigationPlanKey(planId), NavigationPlan.class);
    }

    @Override
    public void saveNavigationPlan(NavigationPlan plan) {
        if (plan == null) {
            throw new IllegalArgumentException("navigationPlan must not be null");
        }
        if (plan.getPlanId() == null) {
            throw new IllegalArgumentException("planId must not be null");
        }
        saveJson(BlackboardKeys.navigationPlanKey(plan.getPlanId()), plan);
        stringRedisTemplate.opsForSet().add(BlackboardKeys.NAV_PLAN_IDS, plan.getPlanId());
    }

    @Override
    public List<NavigationPlan> getAllNavigationPlans() {
        return readAllFromSet(BlackboardKeys.NAV_PLAN_IDS, id -> getNavigationPlan(id));
    }

    @Override
    public void saveConflict(ConflictRecord record) {
        if (record == null) {
            throw new IllegalArgumentException("conflictRecord must not be null");
        }
        if (record.getConflictId() == null) {
            throw new IllegalArgumentException("conflictId must not be null");
        }
        saveJson(BlackboardKeys.conflictRecordKey(record.getConflictId()), record);
        stringRedisTemplate.opsForSet().add(BlackboardKeys.CONFLICT_IDS, record.getConflictId());
    }

    @Override
    public List<ConflictRecord> getRecentConflicts(int limit) {
        if (limit <= 0) {
            return Collections.emptyList();
        }
        List<ConflictRecord> records = readAllFromSet(BlackboardKeys.CONFLICT_IDS, id -> readJson(BlackboardKeys.conflictRecordKey(id), ConflictRecord.class));
        records.sort(Comparator.comparingLong(record -> record == null ? Long.MIN_VALUE : record.getTimestamp()));
        Collections.reverse(records);
        return records.size() <= limit ? records : new ArrayList<>(records.subList(0, limit));
    }

    @Override
    public SimulationStateViewDTO getLatestViewState() {
        return readJson(BlackboardKeys.SIMULATION_VIEW_LATEST, SimulationStateViewDTO.class);
    }

    @Override
    public void saveViewState(SimulationStateViewDTO viewDTO) {
        if (viewDTO == null) {
            throw new IllegalArgumentException("viewDTO must not be null");
        }
        saveJson(BlackboardKeys.SIMULATION_VIEW_LATEST, viewDTO);
    }

    @Override
    public void clearTestData() {
        Set<String> keys = new HashSet<>();
        addEntityKeys(keys, BlackboardKeys.ROBOT_IDS, BlackboardKeys::robotStateKey);
        addEntityKeys(keys, BlackboardKeys.TASK_IDS, BlackboardKeys::taskInfoKey);
        addEntityKeys(keys, BlackboardKeys.NAV_REQUEST_IDS, BlackboardKeys::navigationRequestKey);
        addEntityKeys(keys, BlackboardKeys.NAV_PLAN_IDS, BlackboardKeys::navigationPlanKey);
        addEntityKeys(keys, BlackboardKeys.CONFLICT_IDS, BlackboardKeys::conflictRecordKey);
        addEntityKeys(keys, BlackboardKeys.SEARCH_REPORT_IDS, BlackboardKeys::searchReportKey);

        keys.add(BlackboardKeys.MAP_STATE);
        keys.add(BlackboardKeys.GROUND_TRUTH_MAP);
        keys.add(BlackboardKeys.ROBOT_IDS);
        keys.add(BlackboardKeys.TASK_IDS);
        keys.add(BlackboardKeys.NAV_REQUEST_IDS);
        keys.add(BlackboardKeys.NAV_PLAN_IDS);
        keys.add(BlackboardKeys.CONFLICT_IDS);
        keys.add(BlackboardKeys.SEARCH_REPORT_IDS);
        keys.add(BlackboardKeys.SIMULATION_VIEW_LATEST);

        stringRedisTemplate.delete(keys);
    }

    private void saveJson(String key, Object value) {
        try {
            stringRedisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(value));
        } catch (JsonProcessingException exception) {
            throw new RuntimeException("Failed to serialize value for key: " + key, exception);
        }
    }

    private <T> T readJson(String key, Class<T> clazz) {
        String json = stringRedisTemplate.opsForValue().get(key);
        if (json == null) {
            return null;
        }
        try {
            return objectMapper.readValue(json, clazz);
        } catch (JsonProcessingException exception) {
            throw new RuntimeException("Failed to deserialize value for key: " + key, exception);
        }
    }

    private <T> List<T> readAllFromSet(String setKey, java.util.function.Function<String, T> reader) {
        var ids = stringRedisTemplate.opsForSet().members(setKey);
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        List<T> result = new ArrayList<>();
        for (String id : ids) {
            T value = reader.apply(id);
            if (value != null) {
                result.add(value);
            }
        }
        return result;
    }

    private void addEntityKeys(Collection<String> keys, String setKey, java.util.function.Function<String, String> keyBuilder) {
        var ids = stringRedisTemplate.opsForSet().members(setKey);
        if (ids == null || ids.isEmpty()) {
            return;
        }
        for (String id : ids) {
            keys.add(keyBuilder.apply(id));
        }
    }
}
