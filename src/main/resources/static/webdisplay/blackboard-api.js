(function () {
    "use strict";

    class BlackboardApiClient {
        constructor(baseUrl) {
            this.baseUrl = baseUrl || "";
        }

        getSimulationView() {
            return this.get("/api/simulation/view");
        }

        initSimulation(payload) {
            return this.post("/api/simulation/init", payload || {});
        }

        tickSimulation() {
            return this.post("/api/simulation/tick", {});
        }

        getRobots() {
            return this.get("/api/simulation/robots");
        }

        getTasks() {
            return this.get("/api/simulation/tasks");
        }

        getConflicts() {
            return this.get("/api/simulation/conflicts");
        }

        getNavigationRequests() {
            return this.get("/api/simulation/navigation-requests");
        }

        getNavigationPlans() {
            return this.get("/api/simulation/navigation-plans");
        }

        getTaskPlanningStrategy() {
            return this.get("/api/simulation/task-planning/strategy");
        }

        getTaskPlanningDecisions() {
            return this.get("/api/simulation/task-planning/decisions");
        }

        healthCheck() {
            return this.get("/api/simulation/health").catch((error) => {
                const message = error && error.message ? error.message : "";
                if (message.includes("404") && message.includes("/health")) {
                    return this.get("/api/simulation/paused");
                }
                throw error;
            });
        }

        setSimulationPaused(paused) {
            return this.post("/api/simulation/paused", { paused: Boolean(paused) });
        }

        getSimulationPaused() {
            return this.get("/api/simulation/paused");
        }

        saveRobotState(robotId, robotState) {
            return this.put(`/api/blackboard/robot-states/${encodeURIComponent(robotId)}`, robotState);
        }

        get(path) {
            return this.request(path, {
                method: "GET",
                headers: {
                    "Accept": "application/json"
                }
            });
        }

        post(path, body) {
            return this.request(path, {
                method: "POST",
                headers: {
                    "Accept": "application/json",
                    "Content-Type": "application/json"
                },
                body: JSON.stringify(body || {})
            });
        }

        put(path, body) {
            return this.request(path, {
                method: "PUT",
                headers: {
                    "Accept": "application/json",
                    "Content-Type": "application/json"
                },
                body: JSON.stringify(body || {})
            });
        }

        async request(path, options) {
            const response = await fetch(this.baseUrl + path, options);
            const text = await response.text();
            const data = text ? this.parseJson(text, path) : null;

            if (!response.ok) {
                const detail = data && data.message ? data.message : text;
                throw new Error(`HTTP ${response.status} ${path}${detail ? ": " + detail : ""}`);
            }

            return data;
        }

        parseJson(text, path) {
            try {
                return JSON.parse(text);
            } catch (error) {
                throw new Error(`Invalid JSON from ${path}: ${error.message}`);
            }
        }
    }

    window.BlackboardApiClient = BlackboardApiClient;
})();
