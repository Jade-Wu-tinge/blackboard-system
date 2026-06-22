(function () {
    "use strict";

    const FLAG = {
        EXPLORED: 1,
        OBSTACLE: 2,
        FRONTIER: 16
    };

    function byId(id) {
        return document.getElementById(id);
    }

    function positionKey(position) {
        if (!position) {
            return "";
        }
        return `${position.x},${position.y}`;
    }

    function formatPosition(position) {
        if (!position) {
            return "-";
        }
        return `(${position.x}, ${position.y})`;
    }

    function formatValue(value) {
        if (value === undefined || value === null || value === "") {
            return "-";
        }
        if (Array.isArray(value)) {
            return value.length ? value.join(", ") : "-";
        }
        if (typeof value === "object") {
            return formatPosition(value);
        }
        return String(value);
    }

    function statusClass(value) {
        const status = String(value || "").toUpperCase();
        if (status.includes("BLOCKED") || status.includes("REPLAN") || status.includes("FAIL")) {
            return "status-chip status-danger";
        }
        if (status.includes("WORKING") || status.includes("MOVE") || status.includes("SUCCESS") || status.includes("EXECUTING")) {
            return "status-chip status-success";
        }
        if (status.includes("WAIT") || status.includes("PLANNING") || status.includes("PENDING")) {
            return "status-chip status-warning";
        }
        if (status.includes("IDLE") || status === "NONE") {
            return "status-chip status-idle";
        }
        return "status-chip";
    }

    class WebDisplayRenderer {
        constructor() {
            this.onMapCellClick = null;
            this.onRobotToggle = null;
        }

        render(state) {
            const model = state.getViewModel();
            this.renderPhaseUI(state);
            this.renderTabs(state);
            this.renderConnection(state);
            this.renderSummary(state, model);
            this.renderMap(state, model);
            this.renderObstacleSummary(state);
            this.renderRobotControls(state, model);
            this.renderCars(model.getCars(), state);
            this.renderTasks(model.getTasks());
            this.renderNavigationRequests(model.getNavigationRequests());
            this.renderNavigationPlans(model.getNavigationPlans());
            this.renderConflicts(model.getConflicts());
            this.renderRawJson(model.getRawJson());
            this.renderAutoRunState(state);
            this.renderEditMode(state);
        }

        renderTabs(state) {
            const active = state.getActiveTab();
            document.querySelectorAll(".sidebar-tab").forEach((button) => {
                const selected = button.dataset.tab === active;
                button.classList.toggle("is-active", selected);
                if (state.isSetupPhase() && button.dataset.tab !== "control") {
                    button.disabled = true;
                } else {
                    button.disabled = false;
                }
            });
            document.querySelectorAll(".tab-panel").forEach((panel) => {
                panel.classList.toggle("is-active", panel.id === `tab-${active}`);
            });
        }

        renderPhaseUI(state) {
            const badge = byId("phaseBadge");
            const setupPanel = byId("setupPanel");
            const runPanel = byId("runPanel");
            const mapViewportControls = byId("mapViewportControls");
            const widthInput = byId("widthInput");
            const heightInput = byId("heightInput");
            const robotCountInput = byId("robotCountInput");
            const legendDetails = document.querySelector(".legend-details");

            const inSetup = state.isSetupPhase();
            if (badge) {
                badge.textContent = inSetup ? "配置" : "运行";
                badge.className = inSetup ? "phase-badge phase-setup" : "phase-badge phase-running";
            }
            setupPanel?.classList.toggle("is-hidden", !inSetup);
            runPanel?.classList.toggle("is-hidden", inSetup);
            mapViewportControls?.classList.toggle("is-hidden", inSetup);
            if (legendDetails) {
                legendDetails.open = inSetup;
            }
            if (widthInput) {
                widthInput.disabled = !inSetup;
            }
            if (heightInput) {
                heightInput.disabled = !inSetup;
            }
            if (robotCountInput) {
                robotCountInput.disabled = !inSetup;
            }
        }

        computeCellSize(width, height, state) {
            const zoom = state ? state.getMapZoomPercent() : 100;
            const maxDim = Math.max(width || 1, height || 1);
            const base = Math.max(10, Math.min(42, Math.floor(720 / maxDim)));
            const size = Math.max(8, Math.round(base * zoom / 100));
            return size;
        }

        applyGridColumns(grid, width, height, state) {
            const cellSize = this.computeCellSize(width, height, state);
            grid.style.gridTemplateColumns = `repeat(${width}, minmax(${cellSize}px, ${cellSize}px))`;
            const zoomValue = byId("mapZoomValue");
            if (zoomValue) {
                zoomValue.textContent = `${state ? state.getMapZoomPercent() : 100}%`;
            }
        }

        renderConnection(state) {
            const connectionStatus = byId("connectionStatus");
            const backendStateValue = byId("backendStateValue");
            if (!connectionStatus || !backendStateValue) {
                return;
            }

            connectionStatus.classList.toggle("status-online", state.connected);
            connectionStatus.classList.toggle("status-offline", !state.connected);
            connectionStatus.textContent = state.connected ? "已连接" : "未连接";
            backendStateValue.textContent = state.connected ? "正常" : "失败";
            if (!state.connected && state.lastError) {
                connectionStatus.title = state.lastError.message || "连接失败";
            }
        }

        renderSummary(state, model) {
            byId("tickValue").textContent = formatValue(model.getTick());
            byId("exploredPercentValue").textContent = `${model.getExploredPercent().toFixed(2)}%`;
            byId("lastRefreshValue").textContent = state.lastRefreshTime ? state.lastRefreshTime.toLocaleTimeString() : "-";
            byId("taskStrategyValue").textContent = state.taskStrategy || "-";
            byId("navAlgorithmValue").textContent = state.navAlgorithm || "-";
        }

        renderEditMode(state) {
            const toggleButton = byId("toggleObstacleEditButton");
            const hint = byId("mapEditHint");
            const grid = byId("mapGrid");
            if (toggleButton) {
                const canEdit = state.isSetupPhase() && state.obstacleEditMode;
                toggleButton.disabled = !state.isSetupPhase();
                toggleButton.textContent = state.obstacleEditMode ? "障碍编辑：开" : "障碍编辑：关";
                toggleButton.classList.toggle("is-active", state.obstacleEditMode);
            }
            if (hint) {
                if (state.isSetupPhase()) {
                    hint.textContent = state.obstacleEditMode
                        ? "第一步：调整地图大小和小车数量，点击格子放置障碍物，完成后点击「完成配置」"
                        : "障碍物编辑已关闭，开启后可继续点击格子修改障碍物";
                } else {
                    hint.textContent = "仿真运行中。如需改地图，请点击「重新编辑地图」回到配置阶段。";
                }
            }
            if (grid) {
                grid.classList.toggle("map-editable", state.isSetupPhase() && state.obstacleEditMode);
            }
        }

        renderObstacleSummary(state) {
            const box = byId("obstacleSummary");
            if (!box) {
                return;
            }
            const count = state.draftObstacles.size;
            box.textContent = `已选障碍物：${count} 个（地图 ${state.draftWidth} x ${state.draftHeight}，小车 ${state.draftRobotCount} 辆）`;
        }

        renderMessage(message, isError) {
            const box = byId("messageBox");
            if (!box) {
                return;
            }
            box.textContent = message || "";
            box.classList.toggle("message-error", Boolean(isError));
        }

        renderMap(state, model) {
            if (state.isSetupPhase()) {
                this.renderDraftMap(state);
                return;
            }
            this.renderLiveMap(state, model);
        }

        renderDraftMap(state) {
            const grid = byId("mapGrid");
            const meta = byId("mapMeta");
            if (!grid || !meta) {
                return;
            }

            const spawns = state.computeDraftRobotSpawns();
            const spawnByKey = new Map(spawns.map((spawn) => [`${spawn.x},${spawn.y}`, spawn.robotId]));

            grid.innerHTML = "";
            grid.className = "map-grid map-editable map-viewport";
            this.applyGridColumns(grid, state.draftWidth, state.draftHeight, state);
            meta.textContent = `配置预览 ${state.draftWidth} x ${state.draftHeight}，${state.draftRobotCount} 辆小车`;

            for (let y = 0; y < state.draftHeight; y += 1) {
                for (let x = 0; x < state.draftWidth; x += 1) {
                    const key = `${x},${y}`;
                    const cell = document.createElement("div");
                    cell.className = "map-cell cell-unknown";
                    cell.dataset.x = String(x);
                    cell.dataset.y = String(y);
                    cell.title = `${key} 点击切换障碍物`;
                    if (state.draftObstacles.has(key)) {
                        cell.classList.add("cell-draft-obstacle");
                    }
                    if (spawnByKey.has(key)) {
                        cell.classList.add("has-robot", "robot-preview");
                        cell.dataset.robot = String(spawnByKey.get(key)).replace(/^robot[_-]?/i, "R");
                    }
                    grid.appendChild(cell);
                }
            }
        }

        renderLiveMap(state, model) {
            const map = model.getMap();
            const grid = byId("mapGrid");
            const meta = byId("mapMeta");
            if (!grid || !meta) {
                return;
            }

            grid.innerHTML = "";
            if (!map || !map.width || !map.height) {
                grid.className = "map-grid empty-map";
                grid.textContent = "暂无地图数据";
                meta.textContent = "等待数据";
                return;
            }

            const cars = model.getCars();
            const conflicts = model.getConflicts();
            const robotCells = new Map();
            const targetCells = new Set();
            const pathCells = new Set();
            const conflictCells = new Set();

            cars.forEach((car) => {
                if (car.position) {
                    robotCells.set(positionKey(car.position), car.robotId || car.carId || "R");
                }
                if (car.target) {
                    targetCells.add(positionKey(car.target));
                }
                car.routeList.forEach((position) => pathCells.add(positionKey(position)));
            });

            conflicts.forEach((conflict) => {
                if (conflict.position) {
                    conflictCells.add(positionKey(conflict.position));
                }
            });

            grid.className = "map-grid map-viewport";
            this.applyGridColumns(grid, map.width, map.height, state);
            meta.textContent = `${map.width} x ${map.height}，mapVersion: ${formatValue(map.mapVersion)}`;

            for (let y = 0; y < map.height; y += 1) {
                for (let x = 0; x < map.width; x += 1) {
                    const key = `${x},${y}`;
                    const cell = document.createElement("div");
                    cell.className = `map-cell ${this.cellClass(this.getFlagAt(map.flags, x, y))}`;
                    cell.dataset.x = String(x);
                    cell.dataset.y = String(y);
                    cell.title = `${key} flag=${formatValue(this.getFlagAt(map.flags, x, y))}`;

                    if (pathCells.has(key)) {
                        cell.classList.add("has-path");
                    }
                    if (targetCells.has(key)) {
                        cell.classList.add("has-target");
                    }
                    if (conflictCells.has(key)) {
                        cell.classList.add("has-conflict");
                    }
                    if (robotCells.has(key)) {
                        cell.classList.add("has-robot");
                        cell.dataset.robot = String(robotCells.get(key)).replace(/^robot[_-]?/i, "R");
                    }

                    grid.appendChild(cell);
                }
            }
        }

        getFlagAt(flags, x, y) {
            if (Array.isArray(flags[x]) && flags[x][y] !== undefined) {
                return flags[x][y];
            }
            if (Array.isArray(flags[y]) && flags[y][x] !== undefined) {
                return flags[y][x];
            }
            return 0;
        }

        cellClass(flag) {
            if (typeof flag === "string") {
                const value = flag.toUpperCase();
                if (value.includes("OBSTACLE")) {
                    return "cell-obstacle";
                }
                if (value.includes("FRONTIER")) {
                    return "cell-frontier";
                }
                if (value.includes("FREE") || value.includes("EXPLORED")) {
                    return "cell-free";
                }
                return "cell-unknown";
            }

            const value = Number(flag) || 0;
            if (value === 0) {
                return "cell-unknown";
            }
            const explored = (value & FLAG.EXPLORED) === FLAG.EXPLORED;
            if ((value & FLAG.OBSTACLE) === FLAG.OBSTACLE) {
                return explored ? "cell-obstacle" : "cell-unknown";
            }
            if ((value & FLAG.FRONTIER) === FLAG.FRONTIER) {
                return "cell-frontier";
            }
            if ((value & FLAG.EXPLORED) === FLAG.EXPLORED) {
                return "cell-free";
            }
            return "cell-frontier";
        }

        renderRobotControls(state, model) {
            const container = byId("robotControls");
            if (!container) {
                return;
            }
            container.innerHTML = "";

            const cars = model.getCars();
            if (!cars.length) {
                const empty = document.createElement("div");
                empty.className = "empty-table";
                empty.textContent = state.isRunningPhase() ? "暂无小车" : "完成配置后将显示每辆小车的运行控制";
                container.appendChild(empty);
                return;
            }

            cars.forEach((car) => {
                const robotId = car.robotId || car.carId;
                const paused = state.isRobotPaused(robotId);
                const card = document.createElement("div");
                card.className = "robot-card";

                const title = document.createElement("div");
                title.className = "robot-card-title";
                title.textContent = robotId;

                const meta = document.createElement("div");
                meta.className = "robot-card-meta";
                meta.innerHTML = `
                    <span>位置：${formatPosition(car.position)}</span>
                    <span>状态：${formatValue(car.status)}</span>
                    <span>任务算法：${state.getRobotTaskStrategy(robotId)}</span>
                    <span>导航算法：${state.navAlgorithm}</span>
                `;

                const actions = document.createElement("div");
                actions.className = "robot-card-actions";

                const toggleButton = document.createElement("button");
                toggleButton.type = "button";
                toggleButton.className = paused ? "button-success" : "button-warning";
                toggleButton.textContent = paused ? "恢复运行" : "暂停";
                toggleButton.addEventListener("click", () => {
                    if (typeof this.onRobotToggle === "function") {
                        this.onRobotToggle(robotId, !paused);
                    }
                });

                const badge = document.createElement("span");
                badge.className = paused ? "status-chip status-warning" : "status-chip status-success";
                badge.textContent = paused ? "已暂停" : "运行中";

                actions.appendChild(toggleButton);
                actions.appendChild(badge);
                card.appendChild(title);
                card.appendChild(meta);
                card.appendChild(actions);
                container.appendChild(card);
            });
        }

        renderCars(cars, state) {
            this.renderTable("carsTable", [
                ["robotId / carId", (car) => car.robotId || car.carId],
                ["运行", (car) => (state && state.isRobotPaused(car.robotId || car.carId) ? "暂停" : "运行"), true],
                ["任务算法", (car) => (state ? state.getRobotTaskStrategy(car.robotId || car.carId) : "-")],
                ["position", (car) => formatPosition(car.position)],
                ["nextPosition", (car) => formatPosition(car.nextPosition)],
                ["target", (car) => formatPosition(car.target)],
                ["status", (car) => car.status, true],
                ["command", (car) => car.command, true],
                ["waitCount", (car) => car.waitCount],
                ["priority", (car) => car.priority]
            ], cars);
        }

        renderTasks(tasks) {
            this.renderTable("tasksTable", [
                ["taskId", (task) => task.taskId],
                ["robotId", (task) => task.robotId],
                ["target", (task) => formatPosition(task.target)],
                ["status", (task) => task.status, true]
            ], tasks);
        }

        renderNavigationRequests(requests) {
            this.renderTable("navigationRequestsTable", [
                ["requestId", (request) => request.requestId],
                ["robotId", (request) => request.robotId || request.carId],
                ["start", (request) => formatPosition(request.start)],
                ["goal", (request) => formatPosition(request.goal)],
                ["mapVersion", (request) => request.mapVersion]
            ], requests);
        }

        renderNavigationPlans(plans) {
            this.renderTable("navigationPlansTable", [
                ["planId", (plan) => plan.planId],
                ["requestId", (plan) => plan.requestId],
                ["robotId", (plan) => plan.robotId || plan.carId],
                ["status", (plan) => plan.status, true],
                ["path length", (plan) => Array.isArray(plan.path) ? plan.path.length : 0]
            ], plans);
        }

        renderConflicts(conflicts) {
            const panel = byId("conflictsPanel");
            if (panel) {
                panel.classList.toggle("has-conflicts", conflicts.length > 0);
            }
            this.renderTable("conflictsTable", [
                ["conflictId", (conflict) => conflict.conflictId],
                ["type", (conflict) => conflict.type, true],
                ["robotIds", (conflict) => conflict.robotIds],
                ["position", (conflict) => formatPosition(conflict.position)],
                ["action / resolution", (conflict) => conflict.action || conflict.resolution],
                ["timestamp", (conflict) => this.formatTimestamp(conflict.timestamp)]
            ], conflicts);
        }

        formatTimestamp(timestamp) {
            const value = Number(timestamp);
            if (!Number.isFinite(value) || value <= 0) {
                return formatValue(timestamp);
            }
            return new Date(value).toLocaleTimeString();
        }

        renderTable(containerId, columns, rows) {
            const container = byId(containerId);
            if (!container) {
                return;
            }
            container.innerHTML = "";

            if (!rows || rows.length === 0) {
                const empty = document.createElement("div");
                empty.className = "empty-table";
                empty.textContent = "暂无数据";
                container.appendChild(empty);
                return;
            }

            const table = document.createElement("table");
            const thead = document.createElement("thead");
            const headRow = document.createElement("tr");
            columns.forEach(([label]) => {
                const th = document.createElement("th");
                th.textContent = label;
                headRow.appendChild(th);
            });
            thead.appendChild(headRow);

            const tbody = document.createElement("tbody");
            rows.forEach((row) => {
                const tr = document.createElement("tr");
                columns.forEach(([, getter, isStatus]) => {
                    const td = document.createElement("td");
                    const value = getter(row);
                    if (isStatus) {
                        const chip = document.createElement("span");
                        chip.className = statusClass(value);
                        chip.textContent = formatValue(value);
                        td.appendChild(chip);
                    } else {
                        td.textContent = formatValue(value);
                    }
                    tr.appendChild(td);
                });
                tbody.appendChild(tr);
            });

            table.appendChild(thead);
            table.appendChild(tbody);
            container.appendChild(table);
        }

        renderRawJson(raw) {
            const rawJson = byId("rawJson");
            if (!rawJson) {
                return;
            }
            rawJson.textContent = JSON.stringify(raw || {}, null, 2);
        }

        renderAutoRunState(state) {
            const autoRunning = state.autoRunning;
            const globallyPaused = state.isGlobalPaused();
            const inSetup = state.isSetupPhase();
            const autoButton = byId("autoRunButton");
            const pauseButton = byId("pauseButton");
            const tickButton = byId("tickButton");
            const reEditButton = byId("reEditButton");
            if (autoButton) {
                autoButton.classList.toggle("is-running", autoRunning);
                autoButton.disabled = autoRunning || inSetup;
                autoButton.textContent = autoRunning ? "自动运行中" : "自动运行";
            }
            if (pauseButton) {
                pauseButton.classList.toggle("is-active", globallyPaused || !autoRunning);
                pauseButton.disabled = inSetup;
                pauseButton.textContent = globallyPaused && !autoRunning ? "已暂停" : "暂停";
            }
            if (tickButton) {
                tickButton.disabled = autoRunning || inSetup;
            }
            if (reEditButton) {
                reEditButton.disabled = autoRunning;
            }
        }
    }

    window.WebDisplayRenderer = WebDisplayRenderer;
})();
