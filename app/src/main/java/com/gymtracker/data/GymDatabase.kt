package com.gymtracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MuscleArea::class,
        Muscle::class,
        Exercise::class,
        ExerciseMuscleLink::class,
        WorkoutSession::class,
        WorkoutExercise::class,
        SetEntry::class,
        WorkoutTemplate::class,
        WorkoutTemplateExercise::class,
        ChangeGroup::class,
        ChangePhoto::class,
    ],
    version = 8,
    exportSchema = true,
)
@TypeConverters(GymConverters::class)
abstract class GymDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun catalogDao(): CatalogDao
    abstract fun changeDao(): ChangeDao
    abstract fun templateDao(): TemplateDao

    companion object {
        private const val DB_NAME = "gymtracker.db"

        /** v2: скрытые упражнения экрана «Мышцы». */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercise ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v3: упражнения без дополнительного веса. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercise ADD COLUMN isBodyweight INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v4: комментарий упражнения; старые блоки остаются без комментария. */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workout_exercise ADD COLUMN comment TEXT")
            }
        }

        /** v5: шаблоны тренировок; старые тренировки и блоки не меняются. */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS workout_template (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS workout_template_exercise (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "templateId INTEGER NOT NULL, exerciseId INTEGER NOT NULL, " +
                        "orderInTemplate INTEGER NOT NULL, " +
                        "FOREIGN KEY(templateId) REFERENCES workout_template(id) ON DELETE CASCADE, " +
                        "FOREIGN KEY(exerciseId) REFERENCES exercise(id) ON DELETE CASCADE)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_workout_template_exercise_templateId " +
                        "ON workout_template_exercise(templateId)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_workout_template_exercise_exerciseId " +
                        "ON workout_template_exercise(exerciseId)"
                )
                db.execSQL("ALTER TABLE workout_session ADD COLUMN templateId INTEGER")
            }
        }

        /** v6: вес тренажёра упражнения; записанные подходы не пересчитываются. */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE exercise ADD COLUMN machineWeightKg REAL NOT NULL DEFAULT 0"
                )
            }
        }

        /** v7: вес тренажёра в подходе; старые подходы хранят полную сумму, тренажёр 0. */
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE set_entry ADD COLUMN machineWeightKg REAL NOT NULL DEFAULT 0"
                )
            }
        }

        /** v8: время запуска блока; у старых блоков времени нет — сортировка по порядку добавления. */
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workout_exercise ADD COLUMN startedAtMillis INTEGER")
            }
        }

        fun get(context: Context): GymDatabase =
            Room.databaseBuilder(context.applicationContext, GymDatabase::class.java, DB_NAME)
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        Seed.statements().forEach { db.execSQL(it) }
                    }
                })
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                .build()
    }
}
