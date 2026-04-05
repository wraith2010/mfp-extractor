package com.healthexport.app.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.*
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import java.time.Period
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// Simple data classes to hold our extracted data
data class NutritionDay(
    val date: String,
    val calories: Double,
    val proteinGrams: Double,
    val carbsGrams: Double,
    val fatGrams: Double
)

data class ExerciseDay(
    val date: String,
    val exerciseType: String,
    val durationMinutes: Long,
    val caloriesBurned: Double
)

data class WeightEntry(
    val date: String,
    val weightKg: Double
)

data class DailyCalories(
    val date: String,
    val totalCalories: Double,
    val activeCalories: Double,
    val steps: Long
)

class HealthConnectManager(private val context: Context) {

    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    // All the permissions we need
    val permissions = setOf(
        HealthPermission.getReadPermission(NutritionRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class),
        "android.permission.health.READ_HEALTH_DATA_HISTORY"
    )

    /**
     * Check if Health Connect is available on this device
     */
    fun isAvailable(): Boolean {
        return try {
            val status = HealthConnectClient.getSdkStatus(context)
            status == HealthConnectClient.SDK_AVAILABLE
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Check which permissions are granted and return the missing ones
     */
    suspend fun getMissingPermissions(): Set<String> {
        return try {
            val granted = client.permissionController.getGrantedPermissions()
            permissions.filter { it !in granted }.toSet()
        } catch (e: Exception) {
            permissions
        }
    }

    /**
     * Check if we already have all the permissions we need
     */
    suspend fun hasAllPermissions(): Boolean {
        return getMissingPermissions().isEmpty()
    }

    /**
     * Read nutrition records (calories, protein, carbs, fat) for a date range
     */
    suspend fun readNutrition(startDate: LocalDate, endDate: LocalDate): List<NutritionDay> {
        val start = startDate.atStartOfDay(ZoneId.systemDefault()).toInstant()
        val end = endDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant()

        val dailyMap = mutableMapOf<String, NutritionDay>()
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        var pageToken: String? = null

        do {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = NutritionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, end),
                    pageToken = pageToken
                )
            )

            for (record in response.records) {
                val date = record.startTime
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                    .format(formatter)

                val existing = dailyMap[date] ?: NutritionDay(date, 0.0, 0.0, 0.0, 0.0)

                dailyMap[date] = NutritionDay(
                    date = date,
                    calories = existing.calories + (record.energy?.inKilocalories ?: 0.0),
                    proteinGrams = existing.proteinGrams + (record.protein?.inGrams ?: 0.0),
                    carbsGrams = existing.carbsGrams + (record.totalCarbohydrate?.inGrams ?: 0.0),
                    fatGrams = existing.fatGrams + (record.totalFat?.inGrams ?: 0.0)
                )
            }
            pageToken = response.pageToken
        } while (pageToken != null)

        return dailyMap.values.sortedBy { it.date }
    }

    /**
     * Read exercise session records for a date range
     */
    suspend fun readExercise(startDate: LocalDate, endDate: LocalDate): List<ExerciseDay> {
        val start = startDate.atStartOfDay(ZoneId.systemDefault()).toInstant()
        val end = endDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant()

        val results = mutableListOf<ExerciseDay>()
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        var pageToken: String? = null

        do {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = ExerciseSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, end),
                    pageToken = pageToken
                )
            )

            for (record in response.records) {
                val date = record.startTime
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                    .format(formatter)

                val durationMs = record.endTime.toEpochMilli() - record.startTime.toEpochMilli()
                val durationMin = durationMs / 60000

                // Read calories burned for this exercise if available
                val caloriesRequest = ReadRecordsRequest(
                    recordType = TotalCaloriesBurnedRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(record.startTime, record.endTime)
                )
                val caloriesResponse = try {
                    client.readRecords(caloriesRequest)
                } catch (e: Exception) {
                    null
                }
                val caloriesBurned = caloriesResponse?.records
                    ?.sumOf { it.energy.inKilocalories } ?: 0.0

                results.add(
                    ExerciseDay(
                        date = date,
                        exerciseType = getExerciseTypeName(record.exerciseType),
                        durationMinutes = durationMin,
                        caloriesBurned = caloriesBurned
                    )
                )
            }
            pageToken = response.pageToken
        } while (pageToken != null)

        return results.sortedBy { it.date }
    }

    /**
     * Read weight records for a date range
     */
    suspend fun readWeight(startDate: LocalDate, endDate: LocalDate): List<WeightEntry> {
        val start = startDate.atStartOfDay(ZoneId.systemDefault()).toInstant()
        val end = endDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant()

        val results = mutableListOf<WeightEntry>()
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        var pageToken: String? = null

        do {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = WeightRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, end),
                    pageToken = pageToken
                )
            )

            results.addAll(response.records.map { record ->
                WeightEntry(
                    date = record.time
                        .atZone(ZoneId.systemDefault())
                        .toLocalDate()
                        .format(formatter),
                    weightKg = record.weight.inKilograms
                )
            })
            pageToken = response.pageToken
        } while (pageToken != null)

        return results.sortedBy { it.date }
    }

    /**
     * Read daily calories (Total and Active) and Steps efficiently using aggregation
     */
    suspend fun readDailyCalories(startDate: LocalDate, endDate: LocalDate): List<DailyCalories> {
        val start = startDate.atStartOfDay()
        val end = endDate.plusDays(1).atStartOfDay()

        val response = client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = setOf(
                    TotalCaloriesBurnedRecord.ENERGY_TOTAL,
                    ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
                    StepsRecord.COUNT_TOTAL
                ),
                timeRangeFilter = TimeRangeFilter.between(start, end),
                timeRangeSlicer = Period.ofDays(1)
            )
        )

        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        return response.map { bucket ->
            val date = bucket.startTime.toLocalDate().format(formatter)
            DailyCalories(
                date = date,
                totalCalories = bucket.result[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories ?: 0.0,
                activeCalories = bucket.result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories ?: 0.0,
                steps = bucket.result[StepsRecord.COUNT_TOTAL] ?: 0L
            )
        }.sortedBy { it.date }
    }

    /**
     * Convert exercise type constant to a readable name
     */
    private fun getExerciseTypeName(type: Int): String {
        return when (type) {
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> "Running"
            ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walking"
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "Cycling"
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER,
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL -> "Swimming"
            ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "Weight Lifting"
            ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
            ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Hiking"
            ExerciseSessionRecord.EXERCISE_TYPE_DANCING -> "Dancing"
            ExerciseSessionRecord.EXERCISE_TYPE_ROWING -> "Rowing"
            ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING -> "Stair Climbing"
            ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> "Elliptical"
            ExerciseSessionRecord.EXERCISE_TYPE_PILATES -> "Pilates"
            ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS -> "Calisthenics"
            ExerciseSessionRecord.EXERCISE_TYPE_MARTIAL_ARTS -> "Martial Arts"
            ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING -> "Stretching"
            ExerciseSessionRecord.EXERCISE_TYPE_GOLF -> "Golf"
            ExerciseSessionRecord.EXERCISE_TYPE_TENNIS -> "Tennis"
            ExerciseSessionRecord.EXERCISE_TYPE_BASKETBALL -> "Basketball"
            ExerciseSessionRecord.EXERCISE_TYPE_SOCCER -> "Soccer"
            ExerciseSessionRecord.EXERCISE_TYPE_FOOTBALL_AMERICAN -> "Football"
            ExerciseSessionRecord.EXERCISE_TYPE_BASEBALL -> "Baseball"
            ExerciseSessionRecord.EXERCISE_TYPE_VOLLEYBALL -> "Volleyball"
            ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT"
            ExerciseSessionRecord.EXERCISE_TYPE_BOOT_CAMP -> "Boot Camp"
            ExerciseSessionRecord.EXERCISE_TYPE_BOXING -> "Boxing"
            ExerciseSessionRecord.EXERCISE_TYPE_ROCK_CLIMBING -> "Rock Climbing"
            ExerciseSessionRecord.EXERCISE_TYPE_SKIING -> "Skiing"
            ExerciseSessionRecord.EXERCISE_TYPE_SNOWBOARDING -> "Snowboarding"
            ExerciseSessionRecord.EXERCISE_TYPE_SURFING -> "Surfing"
            ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON -> "Badminton"
            ExerciseSessionRecord.EXERCISE_TYPE_TABLE_TENNIS -> "Table Tennis"
            ExerciseSessionRecord.EXERCISE_TYPE_SKATING -> "Skating"
            else -> "Other Exercise"
        }
    }
}
