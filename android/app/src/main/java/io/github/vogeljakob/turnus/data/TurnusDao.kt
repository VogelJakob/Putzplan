package io.github.vogeljakob.turnus.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Abstrakte Klasse statt Interface: Room erzeugt für [insertPlanWithContent]
 * eine echte Überschreibung, was für @Transaction-Methoden mit Rumpf der
 * verlässlichere Weg ist.
 */
@Dao
abstract class TurnusDao {

    @Query("SELECT * FROM plans ORDER BY position, name")
    abstract fun observePlans(): Flow<List<PlanEntity>>

    @Query("SELECT * FROM areas WHERE planId = :planId ORDER BY position, name")
    abstract fun observeAreas(planId: String): Flow<List<AreaEntity>>

    @Query("SELECT * FROM tasks WHERE planId = :planId")
    abstract fun observeTasks(planId: String): Flow<List<TaskEntity>>

    /** Für das Widget: Ampel-Zähler über alle Pläne hinweg. */
    @Query("SELECT * FROM tasks")
    abstract suspend fun allTasks(): List<TaskEntity>

    @Query("SELECT COUNT(*) FROM plans")
    abstract suspend fun planCount(): Int

    @Query("SELECT * FROM plans ORDER BY position, name")
    abstract suspend fun plans(): List<PlanEntity>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM areas WHERE planId = :planId")
    abstract suspend fun nextAreaPosition(planId: String): Int

    @Query("SELECT COUNT(*) FROM areas WHERE planId = :planId AND name = :name COLLATE NOCASE")
    abstract suspend fun areaNameExists(planId: String, name: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertPlan(plan: PlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertArea(area: AreaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertTask(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertAreas(areas: List<AreaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertTasks(tasks: List<TaskEntity>)

    @Query("UPDATE plans SET name = :name WHERE id = :planId")
    abstract suspend fun renamePlan(planId: String, name: String)

    @Query("DELETE FROM plans WHERE id = :planId")
    abstract suspend fun deletePlan(planId: String)

    @Query("DELETE FROM areas WHERE id = :areaId")
    abstract suspend fun deleteArea(areaId: String)

    @Query("DELETE FROM tasks WHERE id = :taskId")
    abstract suspend fun deleteTask(taskId: String)

    @Query("UPDATE tasks SET lastDone = :now WHERE id = :taskId")
    abstract suspend fun markDone(taskId: String, now: Long)

    @Query("UPDATE tasks SET yellowDays = :yellowDays, redDays = :redDays WHERE id = :taskId")
    abstract suspend fun updateThresholds(taskId: String, yellowDays: Int, redDays: Int)

    @Transaction
    open suspend fun insertPlanWithContent(
        plan: PlanEntity,
        areas: List<AreaEntity>,
        tasks: List<TaskEntity>,
    ) {
        upsertPlan(plan)
        upsertAreas(areas)
        upsertTasks(tasks)
    }
}
