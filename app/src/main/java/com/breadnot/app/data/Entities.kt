package com.breadnot.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.breadnot.app.domain.Pause
import com.breadnot.app.domain.Pauses

enum class Frequency { DAILY, DAYS, WEEKLY, INTERVAL }

@Entity(tableName = "habits")
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String = "🔥",
    val frequency: Frequency = Frequency.DAILY,
    /** DAYS için: bit0 = Pazartesi ... bit6 = Pazar. */
    val daysMask: Int = 0b1111111,
    val timesPerWeek: Int = 3,
    /** Gün içindeki dakika (ör. 8:30 = 510). Planlı günlerde o saatte yapılmadıysa hatırlatılır. null = yok. */
    val reminderMinute: Int? = null,
    val createdDay: Long,
    @ColumnInfo(defaultValue = "1") val intervalDays: Int = 1,
    @ColumnInfo(defaultValue = "") val unit: String = "",
    val goalId: Long? = null,
    @ColumnInfo(defaultValue = "0") val minutes: Int = 0,
    val groupId: Long? = null,
    @ColumnInfo(defaultValue = "") val pauses: List<Pause> = emptyList(),
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0,
)

class Converters {
    @TypeConverter fun fromPauses(pauses: List<Pause>): String = Pauses.encode(pauses)
    @TypeConverter fun toPauses(text: String): List<Pause> = Pauses.decode(text)
}

@Entity(tableName = "routine_groups")
data class RoutineGroup(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val emoji: String,
    val name: String,
) {
    val title: String get() = "$emoji $name"
}

@Entity(tableName = "habit_logs", primaryKeys = ["habitId", "day"], indices = [Index("habitId")])
data class HabitLog(
    val habitId: Long,
    val day: Long,
    @ColumnInfo(defaultValue = "0") val amount: Int = 0,
)

@Entity(tableName = "todos")
data class Todo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val done: Boolean = false,
    val createdAt: Long,
    val doneDay: Long? = null,
    /** Bugün listesinde görünmeye başladığı gün (epochDay). 0 = hemen. İleri tarihli görevlerde o gün. */
    @ColumnInfo(defaultValue = "0") val startDay: Long = 0,
    val dueDay: Long? = null,
    @ColumnInfo(defaultValue = "") val unit: String = "",
    /** Toplam hedef (ör. 300 sayfa). 0 = sadece "bitti" işareti. */
    @ColumnInfo(defaultValue = "0") val target: Int = 0,
    @ColumnInfo(defaultValue = "0") val progress: Int = 0,
    @ColumnInfo(defaultValue = "0") val dayAmount: Int = 0,
    @ColumnInfo(defaultValue = "0") val amountDay: Long = 0,
    val reminderMinute: Int? = null,
) {
    val isProgress: Boolean get() = target > 0
}

@Entity(tableName = "goals")
data class Goal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dueDay: Long? = null,
    val unit: String = "",
    val target: Int = 0,
    val createdDay: Long,
    val archivedDay: Long? = null,
)

@Entity(tableName = "goal_entries", primaryKeys = ["goalId", "day"])
data class GoalEntry(
    val goalId: Long,
    val day: Long,
    val amount: Int,
)
