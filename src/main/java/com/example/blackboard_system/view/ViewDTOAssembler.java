package com.example.blackboard_system.view;

import com.example.blackboard_system.blackboard.BlackboardService;
import com.example.blackboard_system.common.MapCellFlag;
import com.example.blackboard_system.domain.CarViewState;
import com.example.blackboard_system.domain.ConflictRecord;
import com.example.blackboard_system.domain.MapState;
import com.example.blackboard_system.domain.MapViewDTO;
import com.example.blackboard_system.domain.RobotState;
import com.example.blackboard_system.domain.SimulationStateViewDTO;
import com.example.blackboard_system.domain.TaskInfo;
import com.example.blackboard_system.domain.TaskViewState;
import com.example.blackboard_system.enums.TaskStatus;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ViewDTOAssembler {

    private final BlackboardService blackboardService;

    public ViewDTOAssembler(BlackboardService blackboardService) {
        this.blackboardService = blackboardService;
    }

    public SimulationStateViewDTO assemble() {
        MapState mapState = blackboardService.getMapState();
        List<RobotState> robots = blackboardService.getAllRobots();
        List<TaskInfo> taskInfos = blackboardService.getAllTasks();
        List<ConflictRecord> conflicts = blackboardService.getRecentConflicts(10);

        return new SimulationStateViewDTO(
                System.currentTimeMillis(),
                assembleMap(mapState),
                assembleCars(robots, taskInfos),
                assembleTasks(taskInfos),
                conflicts,
                calculateExploredPercent(mapState)
        );
    }

    public SimulationStateViewDTO assembleAndSave() {
        SimulationStateViewDTO viewDTO = assemble();
        blackboardService.saveViewState(viewDTO);
        return viewDTO;
    }

    private MapViewDTO assembleMap(MapState mapState) {
        if (mapState == null) {
            return null;
        }
        return new MapViewDTO(mapState.getWidth(), mapState.getHeight(), mapState.getFlags(), mapState.getElevation(), mapState.getMapVersion());
    }

    private List<CarViewState> assembleCars(List<RobotState> robots, List<TaskInfo> taskInfos) {
        List<CarViewState> cars = new ArrayList<>();
        if (robots == null || robots.isEmpty()) {
            return cars;
        }
        for (RobotState robot : robots) {
            if (robot == null) {
                continue;
            }
            CarViewState car = new CarViewState();
            car.setCarId(robot.getRobotId());
            car.setPosition(robot.getPosition());
            car.setNextPosition(robot.getNextPosition());
            car.setTarget(robot.getTarget());
            car.setRouteList(robot.getPath());
            car.setStatus(robot.getStatus() == null ? null : robot.getStatus().name());
            car.setCurrentTaskId(findCurrentTaskId(robot, taskInfos));
            car.setCommand(robot.getCommand() == null ? null : robot.getCommand().name());
            car.setWaitCount(robot.getWaitCount());
            car.setPriority(robot.getPriority());
            car.setLastUpdateTime(robot.getLastUpdateTime());
            cars.add(car);
        }
        return cars;
    }

    private List<TaskViewState> assembleTasks(List<TaskInfo> taskInfos) {
        List<TaskViewState> tasks = new ArrayList<>();
        if (taskInfos == null || taskInfos.isEmpty()) {
            return tasks;
        }
        for (TaskInfo task : taskInfos) {
            if (task == null) {
                continue;
            }
            tasks.add(new TaskViewState(task.getTaskId(), task.getRobotId(), task.getTarget(), task.getStatus() == null ? null : task.getStatus().name()));
        }
        return tasks;
    }

    private String findCurrentTaskId(RobotState robot, List<TaskInfo> taskInfos) {
        if (robot == null || robot.getRobotId() == null || taskInfos == null || taskInfos.isEmpty()) {
            return null;
        }
        if (robot.getTarget() == null && robot.getStatus() != null && robot.getStatus().name().equals("IDLE")) {
            return null;
        }
        for (TaskInfo task : taskInfos) {
            if (task == null || task.getStatus() == null) {
                continue;
            }
            if (robot.getRobotId().equals(task.getRobotId())
                    && (task.getStatus() == TaskStatus.CREATED
                    || task.getStatus() == TaskStatus.PLANNING
                    || task.getStatus() == TaskStatus.ASSIGNED
                    || task.getStatus() == TaskStatus.EXECUTING)) {
                return task.getTaskId();
            }
        }
        return null;
    }

    private double calculateExploredPercent(MapState mapState) {
        if (mapState == null || mapState.getFlags() == null) {
            return 0.0;
        }
        int total = 0;
        int explored = 0;
        for (int[] row : mapState.getFlags()) {
            if (row == null) {
                continue;
            }
            for (int value : row) {
                total++;
                if (MapCellFlag.hasFlag(value, MapCellFlag.EXPLORED)) {
                    explored++;
                }
            }
        }
        if (total == 0) {
            return 0.0;
        }
        return explored * 100.0 / total;
    }
}
