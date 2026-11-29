package io.github.bennypepper.reelist.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Movie::class, SearchHistory::class],
    version = 3,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun movieDao(): MovieDao

    companion object {
        private const val DATABASE_NAME = "reelist_database"

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE movie_cache ADD COLUMN rottenTomatoesRating TEXT NOT NULL DEFAULT 'N/A'"
                )
                db.execSQL(
                    "ALTER TABLE movie_cache ADD COLUMN metacriticRating TEXT NOT NULL DEFAULT 'N/A'"
                )
                db.execSQL(
                    "ALTER TABLE movie_cache ADD COLUMN awards TEXT NOT NULL DEFAULT 'N/A'"
                )
                db.execSQL(
                    "ALTER TABLE movie_cache ADD COLUMN boxOffice TEXT NOT NULL DEFAULT 'N/A'"
                )
                db.execSQL(
                    "ALTER TABLE movie_cache ADD COLUMN isWatched INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE movie_cache ADD COLUMN personalRating INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE movie_cache ADD COLUMN savedAt INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
