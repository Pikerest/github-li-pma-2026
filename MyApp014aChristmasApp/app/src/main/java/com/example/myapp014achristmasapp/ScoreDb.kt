package com.example.myapp014achristmasapp

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "runs")
data class RunScore(
    val durationMillis: Long,
    @PrimaryKey(autoGenerate = true) val id: Long = 0
)

@Dao
abstract class ScoreDao {
    @Query("SELECT * FROM runs ORDER BY durationMillis DESC, id ASC LIMIT 5")
    abstract fun topRuns(): Flow<List<RunScore>>

    @Insert
    protected abstract suspend fun insert(run: RunScore)

    @Query("DELETE FROM runs WHERE id NOT IN (SELECT id FROM runs ORDER BY durationMillis DESC, id ASC LIMIT 5)")
    protected abstract suspend fun removeShorterRuns()

    @Transaction
    open suspend fun saveTime(durationMillis: Long) {
        require(durationMillis >= 0)
        insert(RunScore(durationMillis))
        removeShorterRuns()
    }
}

@Database(entities = [RunScore::class], version = 1, exportSchema = false)
abstract class ScoreDb : RoomDatabase() {
    abstract fun dao(): ScoreDao

    companion object {
        @Volatile
        private var instance: ScoreDb? = null

        fun get(context: Context): ScoreDb =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ScoreDb::class.java,
                    "forest-endless.db"
                ).build().also { instance = it }
            }
    }
}
