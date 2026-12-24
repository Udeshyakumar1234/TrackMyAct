package com.example.habit.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(indices = [Index("sortOrder")])
data class HabitGroup(@PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String, val color: Int, val icon: String, val sortOrder: Int, val rule: String /* ALL | ANY_N | WEIGHTED */)

@Entity(indices = [Index("groupId")])
data class Habit(@PrimaryKey(autoGenerate = true) val id: Long = 0,
  val groupId: Long?, val name: String,
  val type: String, /* BOOLEAN COUNT DURATION HEALTH_METRIC APP_USAGE MODE_TIME QUIT */
  val targetValue: Double, val unit: String, val scheduleJson: String,
  val sourceConfigJson: String, /* {metric:"STEPS"} | {packageName:"..."} | {modeId:3} */
  val createdAt: Long, val archived: Boolean = false)

@Entity(primaryKeys = ["habitId", "epochDay"])
data class DayProgress(
  val habitId: Long, val epochDay: Long, val value: Double, val targetSnapshot: Double,
  val ratio: Float, val completed: Boolean, val manualOverride: Boolean, val updatedAt: Long)

@Entity(primaryKeys = ["epochDay", "metric"])
data class HealthDaily(
  val epochDay: Long, val metric: String, /* STEPS DISTANCE_M ACTIVE_KCAL SLEEP_MIN AVG_HR RESTING_HR */
  val value: Double)

@Entity(indices = [Index("epochDay")])
data class ExerciseSessionEntity(@PrimaryKey val hcId: String, val epochDay: Long,
  val type: Int, val startTs: Long, val endTs: Long, val zoneId: String,
  val distanceM: Double?, val activeKcal: Double?, val avgHr: Double?)

@Entity(indices = [Index("wakeEpochDay")])
data class SleepSessionEntity(@PrimaryKey val hcId: String, val wakeEpochDay: Long,
  val startTs: Long, val endTs: Long, val zoneId: String, val totalMin: Int,
  val deepMin: Int, val remMin: Int, val lightMin: Int, val awakeMin: Int)

@Entity data class ProductiveApp(@PrimaryKey val packageName: String, val label: String,
  val dailyTargetMin: Int, val enabled: Boolean)

@Entity(primaryKeys = ["epochDay", "packageName"])
data class AppUsageDaily(
  val epochDay: Long, val packageName: String, val foregroundMs: Long, val targetMsSnapshot: Long)

@Entity(indices = [Index("uuid")])
data class FocusMode(@PrimaryKey(autoGenerate = true) val id: Long = 0,
  val uuid: String, val name: String, val color: Int, val icon: String,
  val dailyTargetMin: Int, val autoEndPolicy: String /* TAP | PICKUP | BOTH */,
  val maxSessionMin: Int)

@Entity(indices = [Index("modeId"), Index("startTs"), Index("endTs")])
data class ModeSession(@PrimaryKey(autoGenerate = true) val id: Long = 0,
  val modeId: Long, val startTs: Long, val endTs: Long?, val zoneId: String,
  val endReason: String? /* TAP PICKUP TIMEOUT MANUAL MIDNIGHT_SPLIT */)

@Entity(indices = [Index("habitId"), Index("epochDay")])
data class CheckInNote(@PrimaryKey(autoGenerate = true) val id: Long = 0,
  val habitId: Long, val epochDay: Long, val note: String?, val mood: Int?)
