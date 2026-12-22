package com.boardbuddy.android.reminders

import android.content.Context
import androidx.work.OverwritingInputMerger
import androidx.work.WorkerParameters
import androidx.work.impl.WorkDatabase_Impl
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WorkManagerProguardContractTest {

    @Test
    fun workManagerAndRoomReflectiveConstructorsExist() {
        val workDbCtor = WorkDatabase_Impl::class.java.getDeclaredConstructor()
        assertNotNull(workDbCtor)

        val mergerCtor = OverwritingInputMerger::class.java.getDeclaredConstructor()
        assertNotNull(mergerCtor)

        val workerCtor = ReminderWorker::class.java.getDeclaredConstructor(
            Context::class.java,
            WorkerParameters::class.java
        )
        assertNotNull(workerCtor)
    }

    @Test
    fun proguardRulesKeepRoomDatabaseInitInputMergerAndReminderWorker() {
        val candidates = listOf(
            File("proguard-rules.pro"),
            File("androidApp/proguard-rules.pro")
        )
        val rulesFile = candidates.firstOrNull { it.exists() } ?: return
        val rules = rulesFile.readText()
        assertTrue(
            "Expected RoomDatabase keep rule with <init>() in proguard-rules.pro",
            rules.contains("androidx.room.RoomDatabase") && rules.contains("<init>();")
        )
        assertTrue(
            "Expected InputMerger keep rule in proguard-rules.pro",
            rules.contains("androidx.work.InputMerger")
        )
        assertTrue(
            "Expected ReminderWorker doWork keep rule in proguard-rules.pro",
            rules.contains("ReminderWorker") && rules.contains("doWork(")
        )
    }
}
