package com.example.myapp010asharedtasklist

import androidx.annotation.StringRes

data class Task(
    val id: String,
    val title: String,
    val completed: Boolean,
    val priority: TaskPriority
)

enum class TaskPriority(@get:StringRes val label: Int) {
    LOW(R.string.priority_low),
    NORMAL(R.string.priority_normal),
    HIGH(R.string.priority_high);

    val firestoreValue: String
        get() = name.lowercase()

    companion object {
        fun fromFirestore(value: String?): TaskPriority =
            entries.firstOrNull { it.firestoreValue == value } ?: NORMAL
    }
}
