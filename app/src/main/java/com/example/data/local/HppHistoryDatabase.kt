package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.CalculatorType
import com.example.data.model.CostBreakdownItem
import com.example.data.model.HppReportPayload
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "hpp_history")
data class HppHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: String,
    val calculatorType: String,
    val subCategoryLabel: String,
    val title: String,
    val summarySubtitle: String,
    val batchQuantity: Int,
    val unitCost: Double,
    val totalBatchCost: Double,
    val profitMarginPercent: Double,
    val suggestedSellingPrice: Double,
    val breakdownJson: String,
    val createdAtMillis: Long
) {
    fun toReportPayload(): HppReportPayload {
        val items = mutableListOf<CostBreakdownItem>()
        try {
            val array = JSONArray(breakdownJson)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                items.add(
                    CostBreakdownItem(
                        name = obj.optString("name", ""),
                        usageLabel = obj.optString("usageLabel", ""),
                        costPerUnit = obj.optDouble("costPerUnit", 0.0),
                        note = obj.optString("note", "")
                    )
                )
            }
        } catch (_: Exception) {
            // Keep empty breakdown on malformed JSON
        }
        return HppReportPayload(
            calculatorType = CalculatorType.fromCode(calculatorType),
            subCategoryLabel = subCategoryLabel,
            title = title,
            summarySubtitle = summarySubtitle,
            batchQuantity = batchQuantity,
            unitCost = unitCost,
            totalBatchCost = totalBatchCost,
            profitMarginPercent = profitMarginPercent,
            suggestedSellingPrice = suggestedSellingPrice,
            breakdown = items,
            createdAtMillis = createdAtMillis
        )
    }

    companion object {
        fun fromReport(userId: String, report: HppReportPayload): HppHistoryEntity {
            val jsonArray = JSONArray()
            report.breakdown.forEach { item ->
                jsonArray.put(
                    JSONObject().apply {
                        put("name", item.name)
                        put("usageLabel", item.usageLabel)
                        put("costPerUnit", item.costPerUnit)
                        put("note", item.note)
                    }
                )
            }
            return HppHistoryEntity(
                userId = userId,
                calculatorType = report.calculatorType.code,
                subCategoryLabel = report.subCategoryLabel,
                title = report.title,
                summarySubtitle = report.summarySubtitle,
                batchQuantity = report.batchQuantity,
                unitCost = report.unitCost,
                totalBatchCost = report.totalBatchCost,
                profitMarginPercent = report.profitMarginPercent,
                suggestedSellingPrice = report.suggestedSellingPrice,
                breakdownJson = jsonArray.toString(),
                createdAtMillis = report.createdAtMillis
            )
        }
    }
}

@Dao
interface HppHistoryDao {
    @Query("SELECT * FROM hpp_history WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeHistory(userId: String): Flow<List<HppHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entity: HppHistoryEntity): Long

    @Query("DELETE FROM hpp_history WHERE id = :id AND userId = :userId")
    suspend fun deleteHistory(id: Long, userId: String)

    @Query("DELETE FROM hpp_history WHERE userId = :userId")
    suspend fun clearUserHistory(userId: String)
}

@Database(
    entities = [HppHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class InteraRoomDatabase : RoomDatabase() {
    abstract fun hppHistoryDao(): HppHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: InteraRoomDatabase? = null

        fun getInstance(context: Context): InteraRoomDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    InteraRoomDatabase::class.java,
                    "intera_hpp_history.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class HppHistoryRepository(private val dao: HppHistoryDao) {
    fun observeHistory(userId: String): Flow<List<HppHistoryEntity>> = dao.observeHistory(userId)

    suspend fun saveCalculation(userId: String, report: HppReportPayload): Long {
        return dao.insertHistory(HppHistoryEntity.fromReport(userId, report))
    }

    suspend fun deleteCalculation(id: Long, userId: String) {
        dao.deleteHistory(id, userId)
    }
}
