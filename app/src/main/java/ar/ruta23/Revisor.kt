package ar.ruta23

import android.app.*
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class Revisor(private val ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result {
        val t = try { leerRuta(ctx) } catch (e: Exception) { return Result.retry() }
        if (t.isNotEmpty() && hayCambios(ctx, t)) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("ruta", "Novedades", NotificationManager.IMPORTANCE_DEFAULT))
            val abrir = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            nm.notify(1, Notification.Builder(ctx, "ruta")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Ruta 23: hay una nueva actualización")
                .setContentText("Tocá para generar la imagen")
                .setContentIntent(abrir).setAutoCancel(true).build())
        }
        return Result.success()
    }
}
