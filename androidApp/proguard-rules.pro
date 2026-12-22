# Keep BoardBuddy enums whose .name values are persisted in rememberSaveable or PendingIntent extras
-keep enum com.boardbuddy.model.** { *; }
-keepclassmembers enum com.boardbuddy.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep BackupManifest and its kotlinx.serialization serializer for Desktop <-> Android .boardbuddy round-trip
-keep,includedescriptorclasses class com.boardbuddy.model.BackupManifest { *; }
-keep,includedescriptorclasses class com.boardbuddy.model.BackupManifest$Companion { *; }
-keep,includedescriptorclasses class com.boardbuddy.model.BackupManifest$$serializer { *; }

# Keep RoomDatabase subclasses and their no-arg constructors (Room 2.6.x consumer rules omit
# <init>() under R8 full mode, stripping WorkManager's WorkDatabase_Impl.<init>() at startup).
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}

# Keep WorkManager InputMerger implementations instantiated via reflection
-keep class * extends androidx.work.InputMerger {
    <init>();
}

# Keep WorkManager worker reflection constructor and coroutine entrypoint
-keep class com.boardbuddy.android.reminders.ReminderWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
    public java.lang.Object doWork(kotlin.coroutines.Continuation);
}
