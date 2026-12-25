package com.breadnot.app.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.DeleteColumn
import androidx.room.DeleteTable
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TodoDao {
    @Query("SELECT * FROM todos ORDER BY done, id DESC")
    fun observeAll(): Flow<List<Todo>>

    @Insert
    suspend fun insert(todo: Todo): Long

    @Update
    suspend fun update(todo: Todo)

    @Delete
    suspend fun delete(todo: Todo)

    @Query("SELECT * FROM todos WHERE done = 0")
    suspend fun open(): List<Todo>
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY id")
    fun observeHabits(): Flow<List<Habit>>

    @Query("SELECT * FROM habits ORDER BY id")
    suspend fun habits(): List<Habit>

    @Upsert
    suspend fun upsert(habit: Habit): Long

    @Delete
    suspend fun delete(habit: Habit)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId")
    suspend fun deleteLogs(habitId: Long)

    @Query("SELECT * FROM habit_logs")
    fun observeLogs(): Flow<List<HabitLog>>

    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId")
    suspend fun logs(habitId: Long): List<HabitLog>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: HabitLog)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId AND day = :day")
    suspend fun deleteLog(habitId: Long, day: Long)

    @Query("SELECT * FROM routine_groups ORDER BY id")
    fun observeGroups(): Flow<List<RoutineGroup>>

    @Upsert
    suspend fun upsertGroup(group: RoutineGroup): Long

    @Query("DELETE FROM routine_groups WHERE id = :groupId")
    suspend fun deleteGroup(groupId: Long)

    @Query("UPDATE habits SET groupId = NULL WHERE groupId = :groupId")
    suspend fun ungroup(groupId: Long)
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals ORDER BY id")
    fun observeGoals(): Flow<List<Goal>>

    @Query("SELECT * FROM goal_entries")
    fun observeEntries(): Flow<List<GoalEntry>>

    @Query("SELECT * FROM goals WHERE id = :id")
    suspend fun goal(id: Long): Goal?

    @Query("SELECT COALESCE(SUM(amount), 0) FROM goal_entries WHERE goalId = :goalId")
    suspend fun amount(goalId: Long): Int

    @Insert
    suspend fun insert(goal: Goal): Long

    @Update
    suspend fun update(goal: Goal)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteGoal(id: Long)

    @Query("DELETE FROM goal_entries WHERE goalId = :goalId")
    suspend fun deleteEntries(goalId: Long)

    @Query("SELECT * FROM goal_entries WHERE goalId = :goalId AND day = :day")
    suspend fun entry(goalId: Long, day: Long): GoalEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putEntry(entry: GoalEntry)

    @Query("UPDATE habits SET goalId = NULL WHERE goalId = :goalId")
    suspend fun unlinkHabits(goalId: Long)

    @Query("UPDATE habits SET goalId = :goalId WHERE id IN (:habitIds)")
    suspend fun linkHabits(goalId: Long, habitIds: List<Long>)
}

@Database(
    entities = [Habit::class, HabitLog::class, Todo::class, Goal::class, GoalEntry::class, RoutineGroup::class],
    version = 12,
    exportSchema = true,
    // 2: takviyeler (habits'e yeni sütunlar + dose_logs). Mevcut veriler korunur.
    // 3: giderler kaldırıldı (tablolar silinir), yapılacaklar ve seri miktarı (ör. sayfa) eklendi.
    // 4: sade sürüm. Görevlere tarih/toplam hedef eklendi; takviyeler normal rutin oldu, doz tablosu silindi.
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3, spec = DropExpenses::class),
        AutoMigration(from = 3, to = 4, spec = SimplifyV4::class),
        // 5: notlar kalıcı olarak silindi, kullanılmayan takviye sütunları kaldırıldı.
        AutoMigration(from = 4, to = 5, spec = DropNotes::class),
        // 6: hedefler (adımlar, girilen sayılar) ve rutinin bağlı olduğu hedef.
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8),
        // 9: hedef adımları kaldırıldı (tablo silinir).
        AutoMigration(from = 8, to = 9, spec = DropGoalSteps::class),
        // 10: rutin grupları (Bugün'de kendi başlığı altında).
        AutoMigration(from = 9, to = 10),
        // 11: görevlere "saat kaçta" hatırlatması.
        AutoMigration(from = 10, to = 11),
        // 12: seri haftada 4 güne göre sayılır; dondurma hakkı kaldırıldı.
        AutoMigration(from = 11, to = 12, spec = DropFreezes::class),
    ],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun todoDao(): TodoDao
    abstract fun habitDao(): HabitDao
    abstract fun goalDao(): GoalDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "breadnot.db").build()
    }
}

/** Dondurma hakkı kaldırıldı: donmuş gün kayıtları silinir, yapılan günler olduğu gibi kalır. */
@DeleteColumn.Entries(DeleteColumn(tableName = "habits", columnName = "lastReconciledDay"))
class DropFreezes : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        db.execSQL("DELETE FROM habit_logs WHERE kind = 'FROZEN'")
    }
}

/** Hedef adımları uygulamadan kaldırıldı; kayıtları kalıcı olarak silinir. */
@DeleteTable.Entries(DeleteTable(tableName = "goal_steps"))
class DropGoalSteps : AutoMigrationSpec

/** Giderler uygulamadan kaldırıldı; kayıtları kalıcı olarak silinir. */
@DeleteTable.Entries(DeleteTable(tableName = "expenses"), DeleteTable(tableName = "recurring_expenses"))
class DropExpenses : AutoMigrationSpec

/** Takviyeler sıradan rutin olur: miktar bilgisi ada eklenir, doz kayıtları silinir. */
@DeleteTable.Entries(DeleteTable(tableName = "dose_logs"))
class SimplifyV4 : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        db.execSQL("UPDATE habits SET name = name || ' · ' || dosage WHERE supplement = 1 AND dosage != ''")
        db.execSQL("UPDATE habits SET supplement = 0, doses = 1, dosage = ''")
    }
}

@DeleteTable.Entries(DeleteTable(tableName = "notes"))
@DeleteColumn.Entries(
    DeleteColumn(tableName = "habits", columnName = "supplement"),
    DeleteColumn(tableName = "habits", columnName = "doses"),
    DeleteColumn(tableName = "habits", columnName = "dosage"),
)
class DropNotes : AutoMigrationSpec
