(function () {
    "use strict";

    function byId(id) {
        return document.getElementById(id);
    }

    function readPositiveInt(id, fallback, max) {
        const value = Number.parseInt(byId(id).value, 10);
        if (!Number.isFinite(value) || value <= 0) {
            return fallback;
        }
        if (max && value > max) {
            return max;
        }
        return value;
    }

    class WebDisplayController {
        constructor(state, apiClient, renderer) {
            this.state = state;
            this.apiClient = apiClient;
            this.renderer = renderer;
            this.viewRefreshTimer = null;
            this.autoTickTimer = null;
            this.refreshing = false;
            this.ticking = false;
            this.robotSnapshots = new Map();
        }

        start() {
            this.syncDraftFromInputs();
            this.renderer.onMapCellClick = (x, y) => this.handleMapCellClick(x, y);
            this.renderer.onRobotToggle = (robotId, paused) => this.toggleRobotPause(robotId, paused);
            this.bindEvents();
            this.renderer.render(this.state);
            this.refreshView(true);
            this.viewRefreshTimer = window.setInterval(() => this.refreshView(false), 1000);
        }

        bindEvents() {
            byId("initButton").addEventListener("click", () => this.initializeSimulation());
            byId("reEditButton").addEventListener("click", () => this.enterReEditMode());
            byId("tickButton").addEventListener("click", () => this.tickOnce());
            byId("autoRunButton").addEventListener("click", () => this.startAutoRun());
            byId("pauseButton").addEventListener("click", () => this.pauseAutoRun());
            byId("refreshButton").addEventListener("click", () => this.refreshView(true));
            byId("toggleObstacleEditButton").addEventListener("click", () => this.toggleObstacleEditMode());
            byId("clearObstaclesButton").addEventListener("click", () => this.clearObstacles());
            ["widthInput", "heightInput", "robotCountInput"].forEach((id) => {
                const input = byId(id);
                input.addEventListener("input", () => this.handleDraftInputChange());
                input.addEventListener("change", () => this.handleDraftInputChange());
            });
            byId("mapGrid").addEventListener("click", (event) => this.handleMapGridClick(event));
            const mapZoomInput = byId("mapZoomInput");
            if (mapZoomInput) {
                mapZoomInput.addEventListener("input", () => {
                    this.state.setMapZoomPercent(Number.parseInt(mapZoomInput.value, 10));
                    this.renderer.render(this.state);
                });
            }
            document.querySelectorAll(".sidebar-tab").forEach((button) => {
                button.addEventListener("click", () => {
                    const tab = button.dataset.tab;
                    if (!tab) {
                        return;
                    }
                    this.state.setActiveTab(tab);
                    this.renderer.render(this.state);
                });
            });
        }

        handleDraftInputChange() {
            this.syncDraftFromInputs();
            this.renderer.render(this.state);
        }

        syncDraftFromInputs() {
            this.state.setDraftSize(
                readPositiveInt("widthInput", 10, 100),
                readPositiveInt("heightInput", 10, 100),
                readPositiveInt("robotCountInput", 2, 100)
            );
        }

        handleMapGridClick(event) {
            const cell = event.target.closest(".map-cell");
            if (!cell || !this.state.isSetupPhase() || !this.state.obstacleEditMode) {
                return;
            }
            const x = Number.parseInt(cell.dataset.x, 10);
            const y = Number.parseInt(cell.dataset.y, 10);
            if (!Number.isFinite(x) || !Number.isFinite(y)) {
                return;
            }
            this.handleMapCellClick(x, y);
        }

        handleMapCellClick(x, y) {
            if (!this.state.isSetupPhase() || !this.state.obstacleEditMode) {
                return;
            }
            this.state.toggleDraftObstacle(x, y);
            this.renderer.render(this.state);
        }

        toggleObstacleEditMode() {
            if (!this.state.isSetupPhase()) {
                return;
            }
            this.state.setObstacleEditMode(!this.state.obstacleEditMode);
            this.renderer.render(this.state);
        }

        clearObstacles() {
            if (!this.state.isSetupPhase()) {
                return;
            }
            this.state.draftObstacles.clear();
            this.renderer.render(this.state);
            this.renderer.renderMessage("已清空预设障碍物。", false);
        }

        enterReEditMode() {
            this.pauseAutoRun();
            this.state.resetForReEdit();
            this.state.setActiveTab("control");
            this.syncDraftFromInputs();
            this.renderer.render(this.state);
            this.renderer.renderMessage("已回到地图配置阶段。", false);
        }

        buildInitPayload() {
            this.syncDraftFromInputs();
            return {
                width: this.state.draftWidth,
                height: this.state.draftHeight,
                robotCount: this.state.draftRobotCount,
                obstacles: this.state.getDraftObstacleList()
            };
        }

        async initializeSimulation() {
            const payload = this.buildInitPayload();
            const spawns = this.state.computeDraftRobotSpawns();
            if (spawns.length < payload.robotCount) {
                this.renderer.renderMessage(
                    `可用空格不足：需要 ${payload.robotCount} 辆，当前只有 ${spawns.length} 个非障碍格。`,
                    true
                );
                return;
            }

            try {
                this.pauseAutoRun();
                this.state.robotPaused.clear();
                this.renderer.renderMessage("正在初始化...", false);
                await this.apiClient.initSimulation(payload);
                await this.apiClient.setSimulationPaused(false);
                this.state.setGlobalPaused(false);
                this.state.enterRunningPhase();
                this.state.setActiveTab("control");
                this.renderer.renderMessage(
                    "配置完成。后端负责调度，导航/小车由 RemoteVehicleWorker 执行，已自动运行。",
                    false
                );
                await this.refreshView(true);
                this.startAutoRun();
            } catch (error) {
                this.handleError(error, "完成配置失败", true);
            }
        }

        async tickOnce() {
            if (this.ticking || this.state.isSetupPhase()) {
                return;
            }
            this.ticking = true;
            try {
                await this.syncPausedRobots();
                await this.apiClient.tickSimulation();
                await this.syncPausedRobots();
                this.renderer.renderMessage("Tick 完成。", false);
                await this.refreshView(true);
            } catch (error) {
                this.handleError(error, "Tick 失败", false);
            } finally {
                this.ticking = false;
            }
        }

        startAutoRun() {
            if (this.autoTickTimer || this.state.isSetupPhase()) {
                return;
            }

            const interval = readPositiveInt("tickIntervalInput", 800);
            this.state.setAutoRunning(true);
            this.state.setGlobalPaused(false);
            this.apiClient.setSimulationPaused(false).catch((error) => console.warn(error));
            this.renderer.render(this.state);
            this.renderer.renderMessage(`自动运行中（${interval}ms/Tick）`, false);
            this.autoTickTimer = window.setInterval(() => this.autoTick(), interval);
        }

        async autoTick() {
            if (this.ticking) {
                return;
            }
            this.ticking = true;
            try {
                await this.syncPausedRobots();
                await this.apiClient.tickSimulation();
                await this.refreshView(false);
            } catch (error) {
                this.handleError(error, "自动 Tick 失败", false);
                this.pauseAutoRun();
            } finally {
                this.ticking = false;
            }
        }

        async syncGlobalPauseState() {
            try {
                const body = await this.apiClient.getSimulationPaused();
                const paused = Boolean(body && body.paused);
                this.state.setGlobalPaused(paused);
            } catch (error) {
                console.warn(error);
            }
        }

        pauseAutoRun(showMessage) {
            if (this.autoTickTimer) {
                window.clearInterval(this.autoTickTimer);
                this.autoTickTimer = null;
            }
            this.state.setAutoRunning(false);
            this.state.setGlobalPaused(true);
            this.apiClient.setSimulationPaused(true).catch((error) => console.warn(error));
            this.renderer.render(this.state);
            if (showMessage !== false && this.state.isRunningPhase()) {
                this.renderer.renderMessage("已暂停（前端 Tick + Worker 均停止）。", false);
            }
        }

        async toggleRobotPause(robotId, paused) {
            this.state.setRobotPaused(robotId, paused);
            try {
                await this.applyRobotPause(robotId, paused);
                this.renderer.render(this.state);
                this.renderer.renderMessage(`${robotId} ${paused ? "已暂停" : "已恢复"}。`, false);
            } catch (error) {
                this.handleError(error, `${robotId} 控制失败`, false);
            }
        }

        async applyRobotPause(robotId, paused) {
            const robots = await this.apiClient.getRobots();
            const robot = Array.isArray(robots)
                ? robots.find((item) => item && item.robotId === robotId)
                : null;
            if (!robot) {
                return;
            }

            this.robotSnapshots.set(robotId, { ...robot });

            if (paused) {
                robot.command = "STOP";
                robot.nextPosition = null;
                robot.status = "WAITING";
            } else {
                const hasPath = Array.isArray(robot.path) && robot.path.length > 0;
                robot.command = hasPath ? "MOVE" : "NONE";
                robot.status = hasPath ? "WORKING" : (robot.target ? "IDLE" : robot.status || "IDLE");
                robot.nextPosition = null;
            }
            robot.lastUpdateTime = Date.now();
            await this.apiClient.saveRobotState(robotId, robot);
        }

        async syncPausedRobots() {
            const pausedIds = Array.from(this.state.robotPaused.keys()).filter((id) => this.state.isRobotPaused(id));
            for (const robotId of pausedIds) {
                try {
                    await this.applyRobotPause(robotId, true);
                } catch (error) {
                    console.warn(error);
                }
            }
        }

        async pingBackend() {
            try {
                await this.apiClient.healthCheck();
                this.state.markConnected();
            } catch (error) {
                this.state.markDisconnected(error);
            }
        }

        async refreshView(force) {
            if (this.refreshing && !force) {
                return;
            }
            this.refreshing = true;

            try {
                await this.pingBackend();
                await this.syncGlobalPauseState();
                if (!this.state.connected) {
                    this.renderer.render(this.state);
                    if (force) {
                        this.renderer.renderMessage(this.connectionHelpText(), true);
                    }
                    return;
                }

                if (this.state.isSetupPhase()) {
                    this.renderer.render(this.state);
                    if (force) {
                        this.renderer.renderMessage("后端已连接，请完成地图配置。", false);
                    }
                    return;
                }

                const [view, navigationRequests, navigationPlans, taskStrategy, taskDecisions] = await Promise.all([
                    this.apiClient.getSimulationView(),
                    this.safeFetch(() => this.apiClient.getNavigationRequests(), []),
                    this.safeFetch(() => this.apiClient.getNavigationPlans(), []),
                    this.safeFetchText(() => this.apiClient.getTaskPlanningStrategy(), "-"),
                    this.safeFetch(() => this.apiClient.getTaskPlanningDecisions(), [])
                ]);
                this.state.updateView(view, { navigationRequests, navigationPlans });
                this.state.setPlanningMeta(taskStrategy, taskDecisions);
                try {
                    await this.syncPausedRobots();
                } catch (syncError) {
                    console.warn(syncError);
                }
                this.renderer.render(this.state);
                if (force) {
                    this.renderer.renderMessage("刷新成功。", false);
                }
            } catch (error) {
                this.renderer.render(this.state);
                this.handleError(error, "刷新失败", false);
            } finally {
                this.refreshing = false;
            }
        }

        connectionHelpText() {
            if (window.location.protocol === "file:") {
                return "检测到 file:// 打开，请改用 http://localhost:8080/view.html";
            }
            return "后端未响应。请确认 spring-boot:run 已启动，并访问 http://localhost:8080/view.html";
        }

        async safeFetch(fetcher, fallback) {
            try {
                const value = await fetcher();
                return Array.isArray(value) ? value : fallback;
            } catch (error) {
                console.warn(error);
                return fallback;
            }
        }

        async safeFetchText(fetcher, fallback) {
            try {
                const value = await fetcher();
                if (typeof value === "string") {
                    return value;
                }
                if (value && typeof value === "object") {
                    if (value.strategy) {
                        return String(value.strategy);
                    }
                    if (value.message) {
                        return String(value.message);
                    }
                }
                return value == null ? fallback : String(value);
            } catch (error) {
                console.warn(error);
                return fallback;
            }
        }

        handleError(error, prefix, markOffline) {
            if (markOffline) {
                this.state.markDisconnected(error);
            } else {
                this.state.setError(error);
            }
            this.renderer.render(this.state);
            this.renderer.renderMessage(`${prefix}: ${error.message}`, true);
        }
    }

    window.WebDisplayController = WebDisplayController;

    window.addEventListener("DOMContentLoaded", () => {
        const state = new window.WebDisplayState();
        const apiClient = new window.BlackboardApiClient("");
        const renderer = new window.WebDisplayRenderer();
        const controller = new WebDisplayController(state, apiClient, renderer);
        controller.start();
    });
})();
