package com.novelrealm.module.discussion.thread;

enum ThreadSort {
    /** The newest threads first, the default. */
    RECENT,
    /** The threads with the most live replies first, the oldest breaking ties. */
    DISCUSSED;

    private static final String DISCUSSED_PARAMETER = "discussed";

    /** The order a query parameter names; a missing or unknown value falls back on {@link #RECENT}. */
    static ThreadSort fromParameter(String parameter) {
        return DISCUSSED_PARAMETER.equalsIgnoreCase(parameter) ? DISCUSSED : RECENT;
    }
}
