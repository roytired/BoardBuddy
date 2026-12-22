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

# Keep WorkManager worker reflection constructor
-keep class com.boardbuddy.android.reminders.ReminderWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
