package dev.aura.os

import android.app.*
import android.content.Intent
import android.os.IBinder
import android.content.pm.ServiceInfo
import kotlinx.coroutines.*

class WakeService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val manager by lazy { getSystemService(NotificationManager::class.java)!! }
    private val channel = "aura_wake"
    private var running = false
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != "listen") {
            scope.cancel()
            stopSelf()
            return START_NOT_STICKY
        }
        if (running) return START_NOT_STICKY
        running = true
        try {
            manager.createNotificationChannel(NotificationChannel(channel,"Wake phrase",NotificationManager.IMPORTANCE_DEFAULT))
            val stop = PendingIntent.getService(this,1,Intent(this,WakeService::class.java).setAction("stop"),
                PendingIntent.FLAG_IMMUTABLE)
            val notice = Notification.Builder(this,channel).setSmallIcon(R.drawable.ic_tile)
                .setContentTitle("AURA microphone active").setContentText("Listening locally for up to one minute")
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                .setOngoing(true).addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?,"Stop",stop).build()).build()
            startForeground(31,notice,ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            check(manager.areNotificationsEnabled() && manager.getNotificationChannel(channel).importance > 0)
            scope.launch {
                try {
                    val hit = withContext(Dispatchers.IO) {
                        val data = LocalVault(applicationContext,true).loadBytes() ?: return@withContext false
                        val saved = VoiceProfile.decode(data)
                        val templates = saved.map { it.phrase }
                        val budget = WakeBudget()
                        val replay = ReplayWindow.wakes
                        PhraseMic.listen(applicationContext,60000L,{ phrase ->
                            !replay.copied(saved,phrase) && WakeMatch.matches(templates,phrase) &&
                                budget.allow(android.os.SystemClock.elapsedRealtime())
                        }) { sample ->
                            replay.acceptOnce(saved,sample,android.os.SystemClock.elapsedRealtime())
                        } != null
                    }
                    ensureActive()
                    val open = PendingIntent.getActivity(this@WakeService,2,Intent(this@WakeService,AssistantEntry::class.java).setAction(Intent.ACTION_ASSIST),
                        PendingIntent.FLAG_IMMUTABLE)
                    if (hit) android.os.Handler(mainLooper).postDelayed({
                        ReplayWindow.wakes.expire(android.os.SystemClock.elapsedRealtime())
                    },600000L)
                    if (hit) manager.notify(32,Notification.Builder(this@WakeService,channel)
                        .setSmallIcon(R.drawable.ic_tile).setContentTitle("Open AURA")
                        .setContentText("Tap to review a command").setContentIntent(open)
                        .setTimeoutAfter(30000).setAutoCancel(true).build())
                } catch (e: CancellationException) { throw e }
                  catch (_: Exception) { /* End the session if capture or storage fails. */ }
                finally { stopSelf() }
            }
        } catch (_: RuntimeException) { stopSelf() }
        return START_NOT_STICKY
    }
    override fun onDestroy() {
        scope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
