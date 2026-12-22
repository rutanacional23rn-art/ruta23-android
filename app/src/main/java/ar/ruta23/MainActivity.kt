package ar.ruta23

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.widget.*
import androidx.core.content.FileProvider
import androidx.work.*
import kotlinx.coroutines.*
import java.io.File
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private val scope = MainScope()
    private var imagen: Bitmap? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 80, 32, 32) }
        val estado = TextView(this).apply { text = "Elegí un formato"; textSize = 16f }
        val vista = ImageView(this).apply { adjustViewBounds = true }
        fun boton(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() }; box.addView(this) }
        fun generar(alto: Int) {
            estado.text = "Consultando Vialidad Nacional… (puede tardar)"
            imagen = null; vista.setImageDrawable(null)
            scope.launch {
                try {
                    val t = leerRuta(this@MainActivity)
                    check(t.isNotEmpty()) { "no se encontraron tramos" }
                    val nuevo = hayCambios(this@MainActivity, t)
                    imagen = crearImagen(t, alto).also { vista.setImageBitmap(it) }
                    estado.text = "${t.size} tramos" + if (nuevo) " · ¡Hay novedades!" else ""
                } catch (e: Exception) { estado.text = "No se pudo leer: ${e.message}" }
            }
        }
        boton("Publicación 4:5 (feed)") { generar(1350) }
        boton("Historia 9:16") { generar(1920) }
        boton("Compartir") { compartir() }
        box.addView(estado); box.addView(vista)
        setContentView(ScrollView(this).apply { addView(box) })

        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        val pedido = PeriodicWorkRequestBuilder<Revisor>(1, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("revisar", ExistingPeriodicWorkPolicy.KEEP, pedido)
    }

    private fun compartir() {
        val bmp = imagen ?: return
        val f = File(cacheDir, "ruta23.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(this, "ar.ruta23.files", f)
        val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(i, "Compartir"))
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}
