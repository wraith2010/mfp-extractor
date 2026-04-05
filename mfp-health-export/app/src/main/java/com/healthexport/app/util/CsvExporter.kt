package com.healthexport.app.util

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.healthexport.app.data.DailyCalories
import com.healthexport.app.data.ExerciseDay
import com.healthexport.app.data.NutritionDay
import com.healthexport.app.data.WeightEntry
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class CsvExporter(private val context: Context) {

    private val dateStamp = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))

    /**
     * Export nutrition data to CSV
     */
    fun exportNutrition(data: List<NutritionDay>): String {
        val fileName = "nutrition_$dateStamp.csv"
        val header = "Date,Calories,Protein_g,Carbs_g,Fat_g\n"
        val rows = data.joinToString("\n") { row ->
            "${row.date},%.1f,%.1f,%.1f,%.1f".format(
                row.calories, row.proteinGrams, row.carbsGrams, row.fatGrams
            )
        }
        writeFile(fileName, header + rows)
        return fileName
    }

    /**
     * Export exercise data to CSV
     */
    fun exportExercise(data: List<ExerciseDay>): String {
        val fileName = "exercise_$dateStamp.csv"
        val header = "Date,Exercise_Type,Duration_Minutes,Calories_Burned\n"
        val rows = data.joinToString("\n") { row ->
            "${row.date},\"${row.exerciseType}\",${row.durationMinutes},%.1f".format(
                row.caloriesBurned
            )
        }
        writeFile(fileName, header + rows)
        return fileName
    }

    /**
     * Export weight data to CSV
     */
    fun exportWeight(data: List<WeightEntry>): String {
        val fileName = "weight_$dateStamp.csv"
        val header = "Date,Weight_kg,Weight_lbs\n"
        val rows = data.joinToString("\n") { row ->
            "${row.date},%.2f,%.2f".format(row.weightKg, row.weightKg * 2.20462)
        }
        writeFile(fileName, header + rows)
        return fileName
    }

    /**
     * Export daily calories data to CSV
     */
    fun exportDailyCalories(data: List<DailyCalories>): String {
        val fileName = "calories_$dateStamp.csv"
        val header = "Date,Total_Calories,Active_Calories,Steps\n"
        val rows = data.joinToString("\n") { row ->
            "${row.date},%.1f,%.1f,${row.steps}".format(row.totalCalories, row.activeCalories)
        }
        writeFile(fileName, header + rows)
        return fileName
    }

    /**
     * Write content to a file in the Downloads folder.
     * Uses MediaStore on Android 10+ for scoped storage compatibility.
     */
    private fun writeFile(fileName: String, content: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+ : Use MediaStore
            val contentValues = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "text/csv")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)

            uri?.let {
                resolver.openOutputStream(it)?.use { stream ->
                    stream.write(content.toByteArray())
                }
            }
        } else {
            // Android 9 : Write directly to Downloads
            val downloadsDir = Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_DOWNLOADS
            )
            val file = File(downloadsDir, fileName)
            FileOutputStream(file).use { stream ->
                stream.write(content.toByteArray())
            }
        }
    }
}
