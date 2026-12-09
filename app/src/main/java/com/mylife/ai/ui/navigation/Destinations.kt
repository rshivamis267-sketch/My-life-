package com.mylife.ai.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.ui.graphics.vector.ImageVector

enum class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home),
    TIMETABLE("timetable", "Timetable", Icons.Rounded.CalendarMonth),
    STUDY("study", "Study", Icons.Rounded.MenuBook),
    MENTOR("mentor", "AI Mentor", Icons.Rounded.AutoAwesome),
    PROGRESS("progress", "Progress", Icons.Rounded.BarChart)
}

object AppRoutes {
    const val SETTINGS = "settings"
    const val REVISIONS = "revisions"
}
