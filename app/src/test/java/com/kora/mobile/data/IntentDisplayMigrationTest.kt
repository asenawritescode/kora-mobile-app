package com.kora.mobile.data

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.database.ADD_INTENT_DISPLAY
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Saved writes from version 1 of the database keep working and gain empty display columns. */
@RunWith(RobolectricTestRunner::class)
class IntentDisplayMigrationTest {
    @Test
    fun anOldSavedWriteSurvivesWithNoDisplayData() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback =
            object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE offline_intents (local_operation_id TEXT NOT NULL PRIMARY KEY)")
                    db.execSQL("INSERT INTO offline_intents VALUES ('old')")
                }

                override fun onUpgrade(
                    db: SupportSQLiteDatabase,
                    oldVersion: Int,
                    newVersion: Int,
                ) = Unit
            }
        val configuration =
            SupportSQLiteOpenHelper.Configuration
                .builder(context)
                .name(null)
                .callback(callback)
                .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        helper.writableDatabase.use { db ->
            ADD_INTENT_DISPLAY.migrate(db)
            db.query("SELECT display_number, display_total, display_currency FROM offline_intents").use {
                assertEquals(1, it.count)
                it.moveToFirst()
                assertEquals(listOf(true, true, true), (0..2).map { column -> it.isNull(column) })
            }
        }
    }
}
