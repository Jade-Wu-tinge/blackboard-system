package com.example.blackboard_system.common.blackboard;

public final class BlackboardKeys {

    public static final String MAP_STATE = "map:state";
    public static final String GROUND_TRUTH_MAP = "map:ground-truth";

    public static final String ROBOT_IDS = "robot:ids";
    public static final String ROBOT_STATE_PREFIX = "robot:state:";

    public static final String TASK_IDS = "task:ids";
    public static final String TASK_INFO_PREFIX = "task:info:";

    public static final String NAV_REQUEST_IDS = "navigation:request:ids";
    public static final String NAV_REQUEST_PREFIX = "navigation:request:";

    public static final String NAV_PLAN_IDS = "navigation:plan:ids";
    public static final String NAV_PLAN_PREFIX = "navigation:plan:";

    public static final String CONFLICT_IDS = "conflict:ids";
    public static final String CONFLICT_RECORD_PREFIX = "conflict:record:";

    public static final String SEARCH_REPORT_IDS = "search:report:ids";
    public static final String SEARCH_REPORT_PREFIX = "search:report:";

    public static final String SIMULATION_VIEW_LATEST = "simulation:view:latest";

    private BlackboardKeys() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static String robotStateKey(String robotId) {
        return ROBOT_STATE_PREFIX + robotId;
    }

    public static String taskInfoKey(String taskId) {
        return TASK_INFO_PREFIX + taskId;
    }

    public static String navigationRequestKey(String requestId) {
        return NAV_REQUEST_PREFIX + requestId;
    }

    public static String navigationPlanKey(String planId) {
        return NAV_PLAN_PREFIX + planId;
    }

    public static String conflictRecordKey(String conflictId) {
        return CONFLICT_RECORD_PREFIX + conflictId;
    }

    public static String searchReportKey(String reportId) {
        return SEARCH_REPORT_PREFIX + reportId;
    }
}
