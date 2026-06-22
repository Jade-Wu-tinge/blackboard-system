(function () {
    "use strict";

    function toArray(value) {
        return Array.isArray(value) ? value : [];
    }

    function firstDefined() {
        for (let index = 0; index < arguments.length; index += 1) {
            if (arguments[index] !== undefined && arguments[index] !== null) {
                return arguments[index];
            }
        }
        return null;
    }

    function normalizePosition(position) {
        if (!position) {
            return null;
        }
        const x = Number(firstDefined(position.x, position.col, position.column));
        const y = Number(firstDefined(position.y, position.row));
        if (!Number.isFinite(x) || !Number.isFinite(y)) {
            return null;
        }
        return { x, y };
    }

    function normalizePath(path) {
        return toArray(path).map(normalizePosition).filter(Boolean);
    }

    class SimulationViewModel {
        constructor(data, extras) {
            this.raw = data || {};
            this.extras = extras || {};
            this.map = this.normalizeMap(this.raw.map || {});
            this.cars = this.normalizeCars(this.raw.cars || this.raw.carStates);
            this.tasks = this.normalizeTasks(this.raw.tasks || this.raw.taskStates);
            this.conflicts = this.normalizeConflicts(this.raw.conflicts);
            this.navigationRequests = this.normalizeNavigationRequests(this.extras.navigationRequests);
            this.navigationPlans = this.normalizeNavigationPlans(this.extras.navigationPlans);
            this.tick = firstDefined(this.raw.tick, this.raw.currentTick, "-");
            this.exploredPercent = Number(firstDefined(this.raw.exploredPercent, this.raw.exploredRate, 0)) || 0;
        }

        normalizeMap(map) {
            const flags = Array.isArray(map.flags) ? map.flags : [];
            const width = Number(firstDefined(map.width, flags.length, 0)) || 0;
            const firstRow = flags.find(Array.isArray) || [];
            const height = Number(firstDefined(map.height, firstRow.length, 0)) || 0;
            return {
                width,
                height,
                flags,
                elevation: Array.isArray(map.elevation) ? map.elevation : [],
                mapVersion: firstDefined(map.mapVersion, map.version, "-")
            };
        }

        normalizeCars(cars) {
            return toArray(cars).filter(Boolean).map((car) => {
                const robotId = firstDefined(car.robotId, car.carId, car.id, "");
                const routeList = normalizePath(firstDefined(car.routeList, car.path, []));
                return {
                    ...car,
                    robotId,
                    carId: firstDefined(car.carId, robotId),
                    position: normalizePosition(car.position),
                    nextPosition: normalizePosition(car.nextPosition),
                    target: normalizePosition(car.target),
                    routeList,
                    path: routeList,
                    status: firstDefined(car.status, ""),
                    command: firstDefined(car.command, ""),
                    waitCount: firstDefined(car.waitCount, 0),
                    priority: firstDefined(car.priority, 0)
                };
            });
        }

        normalizeTasks(tasks) {
            return toArray(tasks).filter(Boolean).map((task) => ({
                ...task,
                taskId: firstDefined(task.taskId, task.id, ""),
                robotId: firstDefined(task.robotId, task.carId, ""),
                target: normalizePosition(task.target),
                status: firstDefined(task.status, "")
            }));
        }

        normalizeConflicts(conflicts) {
            return toArray(conflicts).filter(Boolean).map((conflict) => ({
                ...conflict,
                conflictId: firstDefined(conflict.conflictId, conflict.id, ""),
                type: firstDefined(conflict.type, ""),
                robotIds: toArray(conflict.robotIds),
                position: normalizePosition(conflict.position),
                action: firstDefined(conflict.action, conflict.resolution, ""),
                resolution: firstDefined(conflict.resolution, conflict.action, ""),
                timestamp: firstDefined(conflict.timestamp, "")
            }));
        }

        normalizeNavigationRequests(requests) {
            return toArray(requests).filter(Boolean).map((request) => ({
                ...request,
                requestId: firstDefined(request.requestId, request.id, ""),
                robotId: firstDefined(request.robotId, request.carId, ""),
                start: normalizePosition(request.start),
                goal: normalizePosition(request.goal),
                mapVersion: firstDefined(request.mapVersion, request.version, "")
            }));
        }

        normalizeNavigationPlans(plans) {
            return toArray(plans).filter(Boolean).map((plan) => {
                const path = normalizePath(firstDefined(plan.path, plan.routeList, []));
                return {
                    ...plan,
                    path,
                    routeList: path,
                    status: firstDefined(plan.status, ""),
                    robotId: firstDefined(plan.robotId, plan.carId, "")
                };
            });
        }

        getMap() {
            return this.map;
        }

        getCars() {
            return this.cars;
        }

        getTasks() {
            return this.tasks;
        }

        getConflicts() {
            return this.conflicts;
        }

        getNavigationRequests() {
            return this.navigationRequests;
        }

        getNavigationPlans() {
            return this.navigationPlans;
        }

        getExploredPercent() {
            return this.exploredPercent;
        }

        getTick() {
            return this.tick;
        }

        getRawJson() {
            return this.raw;
        }
    }

    class WebDisplayState {
        constructor() {
            this.viewModel = new SimulationViewModel({});
            this.connected = false;
            this.lastRefreshTime = null;
            this.lastError = null;
            this.autoRunning = false;
            this.phase = "setup";
            this.obstacleEditMode = true;
            this.draftWidth = 10;
            this.draftHeight = 10;
            this.draftRobotCount = 2;
            this.draftObstacles = new Set();
            this.robotPaused = new Map();
            this.mapZoomPercent = 100;
            this.activeTab = "control";
            this.globalPaused = false;
            this.taskStrategy = "-";
            this.taskDecisions = [];
            this.navAlgorithm = "Hybrid A* (Remote Navigator)";
        }

        isSetupPhase() {
            return this.phase === "setup";
        }

        isRunningPhase() {
            return this.phase === "running";
        }

        enterRunningPhase() {
            this.phase = "running";
            this.obstacleEditMode = false;
        }

        updateView(data, extras) {
            this.viewModel = new SimulationViewModel(data || {}, extras || {});
            this.markConnected();
            this.lastRefreshTime = new Date();
        }

        setPlanningMeta(taskStrategy, taskDecisions) {
            this.taskStrategy = taskStrategy || "-";
            this.taskDecisions = Array.isArray(taskDecisions) ? taskDecisions : [];
        }

        setDraftSize(width, height, robotCount) {
            this.draftWidth = width;
            this.draftHeight = height;
            this.draftRobotCount = robotCount;
            this.pruneDraftObstacles();
        }

        pruneDraftObstacles() {
            const next = new Set();
            this.draftObstacles.forEach((key) => {
                const parts = key.split(",");
                const x = Number(parts[0]);
                const y = Number(parts[1]);
                if (x >= 0 && y >= 0 && x < this.draftWidth && y < this.draftHeight) {
                    next.add(key);
                }
            });
            this.draftObstacles = next;
        }

        toggleDraftObstacle(x, y) {
            const key = `${x},${y}`;
            if (this.draftObstacles.has(key)) {
                this.draftObstacles.delete(key);
            } else {
                this.draftObstacles.add(key);
            }
        }

        getDraftObstacleList() {
            return Array.from(this.draftObstacles).map((key) => {
                const parts = key.split(",");
                return { x: Number(parts[0]), y: Number(parts[1]) };
            });
        }

        isRobotPaused(robotId) {
            return this.robotPaused.get(robotId) === true;
        }

        setRobotPaused(robotId, paused) {
            if (paused) {
                this.robotPaused.set(robotId, true);
            } else {
                this.robotPaused.delete(robotId);
            }
        }

        getRobotTaskStrategy(robotId) {
            for (const decision of this.taskDecisions) {
                if (decision && decision.robotId === robotId && decision.strategyName) {
                    return decision.strategyName;
                }
            }
            return this.taskStrategy !== "-" ? this.taskStrategy : "未分配";
        }

        resetForReEdit() {
            this.phase = "setup";
            this.obstacleEditMode = true;
            this.robotPaused.clear();
        }

        computeDraftRobotSpawns() {
            const spawns = [];
            const obstacles = this.draftObstacles;
            for (let y = 0; y < this.draftHeight && spawns.length < this.draftRobotCount; y += 1) {
                for (let x = 0; x < this.draftWidth && spawns.length < this.draftRobotCount; x += 1) {
                    if (!obstacles.has(`${x},${y}`)) {
                        spawns.push({
                            x,
                            y,
                            robotId: `robot_${String(spawns.length + 1).padStart(2, "0")}`
                        });
                    }
                }
            }
            return spawns;
        }

        setMapZoomPercent(value) {
            const zoom = Number(value);
            this.mapZoomPercent = Number.isFinite(zoom) ? Math.min(160, Math.max(40, zoom)) : 100;
        }

        getMapZoomPercent() {
            return this.mapZoomPercent;
        }

        setError(error) {
            this.lastError = error;
        }

        markDisconnected(error) {
            this.connected = false;
            this.lastError = error;
        }

        markConnected() {
            this.connected = true;
            this.lastError = null;
        }

        getActiveTab() {
            return this.activeTab || "control";
        }

        setActiveTab(tab) {
            this.activeTab = tab || "control";
        }

        setGlobalPaused(paused) {
            this.globalPaused = Boolean(paused);
        }

        isGlobalPaused() {
            return this.globalPaused;
        }

        setAutoRunning(autoRunning) {
            this.autoRunning = Boolean(autoRunning);
        }

        setObstacleEditMode(enabled) {
            this.obstacleEditMode = Boolean(enabled);
        }

        getViewModel() {
            return this.viewModel;
        }
    }

    window.WebDisplayState = WebDisplayState;
    window.SimulationViewModel = SimulationViewModel;
    window.WebDisplayModelUtils = {
        normalizePosition,
        normalizePath,
        firstDefined
    };
})();
