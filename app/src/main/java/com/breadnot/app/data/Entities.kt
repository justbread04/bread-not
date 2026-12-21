package com.breadnot.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** INTERVAL: [Habit.intervalDays] günde bir (ilk gün = oluşturulduğu gün). */
enum class Frequency { DAILY, DAYS, WEEKLY, INTERVAL }

/** Tekrarlayan rutin (seri sayacıyla). */
@Entity(tableName = "habits")
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String = "🔥",
    val frequency: Frequency = Frequency.DAILY,
    /** DAYS için: bit0 = Pazartesi ... bit6 = Pazar. */
    val daysMask: Int = 0b1111111,
    /** WEEKLY için: haftada kaç kez. */
    val timesPerWeek: Int = 3,
    /** Gün içindeki dakika (ör. 8:30 = 510). Planlı günlerde o saatte yapılmadıysa hatırlatılır. null = yok. */
    val reminderMinute: Int? = null,
    val createdDay: Long,
    /** Dondurma hakkı kontrolünün en son yapıldığı gün. */
    val lastReconciledDay: Long,
    /** INTERVAL için: kaç günde bir. */
    @ColumnInfo(defaultValue = "1") val intervalDays: Int = 1,
    /** Miktar takibi birimi (ör. "sayfa"). Boş = takip yok. */
    @ColumnInfo(defaultValue = "") val unit: String = "",
    /** Bağlı olduğu hedef: serisi hedefin kartında görünür, girilen miktar hedefe eklenir. null = bağlı değil. */
    val goalId: Long? = null,
    /** Ortalama kaç dakika sürdüğü (kullanıcı girer). 0 = girilmedi. */
    @ColumnInfo(defaultValue = "0") val minutes: Int = 0,
    /** Bugün ekranında altında göründüğü grup. null = "🔁 Rutinler". */
    val groupId: Long? = null,
)

/** Bugün ekranında benzer rutinleri kendi kartında toplayan başlık (ör. 💊 Takviyeler). */
@Entity(tableName = "routine_groups")
data class RoutineGroup(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val emoji: String,
    val name: String,
) {
    val title: String get() = "$emoji $name"
}

enum class LogKind { DONE, FROZEN }

@Entity(tableName = "habit_logs", primaryKeys = ["habitId", "day"], indices = [Index("habitId")])
data class HabitLog(
    val habitId: Long,
    val day: Long,
    val kind: LogKind,
    /** O gün girilen miktar (ör. okunan sayfa). 0 = girilmedi. */
    @ColumnInfo(defaultValue = "0") val amount: Int = 0,
)

/** Tek seferlik görev (tarihli, tarihsiz ya da toplam hedefli). */
@Entity(tableName = "todos")
data class Todo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val done: Boolean = false,
    val createdAt: Long,
    /** Tamamlandığı gün (epochDay). */
    val doneDay: Long? = null,
    /** Bugün listesinde görünmeye başladığı gün (epochDay). 0 = hemen. İleri tarihli görevlerde o gün. */
    @ColumnInfo(defaultValue = "0") val startDay: Long = 0,
    /** Son gün (epochDay). null = tarihsiz. Geçerse "gecikti" olarak Bugün'de kalır. */
    val dueDay: Long? = null,
    /** Toplam hedefin birimi (ör. "sayfa"). */
    @ColumnInfo(defaultValue = "") val unit: String = "",
    /** Toplam hedef (ör. 300 sayfa). 0 = sadece "bitti" işareti. */
    @ColumnInfo(defaultValue = "0") val target: Int = 0,
    /** Şimdiye kadar girilen toplam miktar. */
    @ColumnInfo(defaultValue = "0") val progress: Int = 0,
    /** [amountDay] günü girilen miktar; günlük payın ne kadarının yapıldığını gösterir. */
    @ColumnInfo(defaultValue = "0") val dayAmount: Int = 0,
    /** [dayAmount]'un ait olduğu gün (epochDay). */
    @ColumnInfo(defaultValue = "0") val amountDay: Long = 0,
    /** Gün içinde yapılacağı saat (dakika, ör. 9:00 = 540). Bitene kadar her gün o saatte hatırlatılır. null = yok. */
    val reminderMinute: Int? = null,
) {
    val isProgress: Boolean get() = target > 0
}

/**
 * Hedef. Zorunlu olan tek şey adı; son tarih, sayı (ör. 300 sayfa) ve
 * bağlı rutinler isteğe bağlıdır ve doldurulmazsa kartta görünmez.
 */
@Entity(tableName = "goals")
data class Goal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Son tarih (epochDay). null = yok. */
    val dueDay: Long? = null,
    /** Sayının birimi (ör. "sayfa", "TL"). Boş olabilir. */
    val unit: String = "",
    /** Hedef sayı (ör. 300). 0 = sayı takibi yok. */
    val target: Int = 0,
    val createdDay: Long,
    /** Tamamlanıp arşive kaldırıldığı gün. null = aktif. */
    val archivedDay: Long? = null,
)

/** Hedefe bir günde girilen sayı (ör. +40 sayfa). Hedefin toplamı bunların toplamıdır. */
@Entity(tableName = "goal_entries", primaryKeys = ["goalId", "day"])
data class GoalEntry(
    val goalId: Long,
    val day: Long,
    val amount: Int,
)
