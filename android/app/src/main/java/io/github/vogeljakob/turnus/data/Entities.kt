package io.github.vogeljakob.turnus.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "plans")
data class PlanEntity(
    @PrimaryKey val id: String,
    val name: String,
    val position: Int,
)

/**
 * Bereiche sind eigene Zeilen und nicht nur ein Feld an der Aufgabe:
 * ein neu angelegter Bereich ist zunächst leer und würde sonst sofort
 * wieder verschwinden.
 */
@Entity(
    tableName = "areas",
    foreignKeys = [
        ForeignKey(
            entity = PlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("planId")],
)
data class AreaEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val name: String,
    val position: Int,
)

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = AreaEntity::class,
            parentColumns = ["id"],
            childColumns = ["areaId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("areaId"), Index("planId")],
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val areaId: String,
    val name: String,
    val yellowDays: Int,
    val redDays: Int,
    val lastDone: Long,
)
