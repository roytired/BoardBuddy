package com.boardbuddy.model

/**
 * Primary destinations shown in the Blackboard Ultra left navigation rail.
 */
enum class NavDestination(val label: String) {
    TODAY("Today"),
    SUBJECTS("Subjects"),
    SCHEDULE("Schedule"),
    DEADLINES("Deadlines"),
    NOTES("Notes"),
    WHITEBOARD("Whiteboard"),
    SETTINGS("Settings")
}
