# WorkManager persists the worker class name and looks up this constructor on upgrade.
-keep,allowoptimization class io.github.u0axuan.goofishlite.data.WatchWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
