# WorkManager persists the worker class name and looks up this constructor on upgrade.
-keep,allowoptimization class io.github.u0axuan.goofishlite.data.WatchWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Room resolves WorkManager's generated database by name and constructs it reflectively.
-keepnames class androidx.work.impl.WorkDatabase
-keep class androidx.work.impl.WorkDatabase_Impl {
    public <init>();
}
