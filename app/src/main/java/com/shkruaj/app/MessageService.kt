package com.shkruaj.app

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.*

/** Hält die Verbindung auch dann offen, wenn die App nicht sichtbar ist. */
class MessageService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var bluetoothJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val store = ChatStore.get(this) // lädt auch die gewählte Sprache
        Notifications.createChannels(this)
        val notification = Notifications.service(this)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(Notifications.SERVICE_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING)
        } else {
            startForeground(Notifications.SERVICE_ID, notification)
        }
        if (store.myCode.isEmpty()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (job?.isActive != true) job = scope.launch { store.listen() }
        if (store.bluetooth && Bluetooth.hasPermission(this)) {
            if (bluetoothJob?.isActive != true) bluetoothJob = scope.launch { store.listenBluetooth() }
        } else {
            bluetoothJob?.cancel()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, MessageService::class.java))
            } catch (e: Exception) {
                // Android erlaubt den Start gerade nicht; beim nächsten Öffnen erneut
            }
        }
    }
}

/** Startet den Dienst nach einem Neustart oder Update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (ChatStore.get(context).myCode.isNotEmpty()) MessageService.start(context)
    }
}
