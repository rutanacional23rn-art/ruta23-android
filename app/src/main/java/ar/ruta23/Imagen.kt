package ar.ruta23

import android.graphics.*
import android.text.StaticLayout
import android.text.TextPaint

private val general = Regex("cintur|luces bajas|nocturno|transitable con precauc|velocidades m", RegexOption.IGNORE_CASE)

private fun resumir(o: String) = o.split(".").map { it.trim() }
    .filter { it.isNotEmpty() && !general.containsMatchIn(it) }
    .distinct().joinToString(". ").ifEmpty { "Transitar con precaución" }

private fun texto(s: String, size: Float, color: Int, ancho: Int, bold: Boolean = false): StaticLayout {
    val p = TextPaint(Paint.ANTI_ALIAS_FLAG)
    p.textSize = size; p.color = color
    if (bold) p.typeface = Typeface.DEFAULT_BOLD
    return StaticLayout.Builder.obtain(s, 0, s.length, p, ancho).build()
}

private fun Canvas.dibujar(l: StaticLayout, x: Float, y: Float) {
    save(); translate(x, y); l.draw(this); restore()
}

fun crearImagen(tramos: List<Tramo>, alto: Int): Bitmap {
    val bmp = Bitmap.createBitmap(1080, alto, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val azul = Color.rgb(20, 45, 80)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    c.drawColor(Color.rgb(238, 241, 245))
    p.color = azul
    c.drawRect(0f, 0f, 1080f, 170f, p)
    c.dibujar(texto("Ruta Nacional 23 · Río Negro", 52f, Color.WHITE, 1020, true), 40f, 30f)
    val fecha = tramos.first().actualizado
    c.dibujar(texto("Actualizado: $fecha · Fuente: Vialidad Nacional", 28f, Color.WHITE, 1020), 40f, 110f)

    // Achica la letra hasta que entren todos los tramos.
    var s = 34f
    var bloques: List<Triple<Tramo, StaticLayout, StaticLayout>>
    do {
        bloques = tramos.map {
            Triple(it, texto("${it.nombre}  (${it.km} km)", s * 1.15f, azul, 1000, true),
                texto("${it.estado} · ${it.calzada}\n${resumir(it.obs)}", s, Color.DKGRAY, 1000))
        }
        s -= 1f
    } while (s > 12f && bloques.sumOf { it.second.height + it.third.height + 30 } > alto - 310)

    val extra = maxOf(0, alto - 310 - bloques.sumOf { it.second.height + it.third.height + 30 }) / tramos.size
    var y = 182f
    for ((t, titulo, detalle) in bloques) {
        val h = titulo.height + detalle.height + 20f + extra
        p.color = Color.WHITE
        c.drawRect(20f, y, 1060f, y + h, p)
        p.color = if (t.estado.trim().uppercase() == "HABILITADA") Color.rgb(35, 140, 70) else Color.rgb(200, 45, 45)
        c.drawRect(20f, y, 34f, y + h, p)
        c.dibujar(titulo, 50f, y + 10)
        c.dibujar(detalle, 50f, y + 10 + titulo.height)
        y += h + 10
    }
    c.dibujar(texto("Recomendaciones: circular con precaución, cinturón y luces bajas, respetar velocidades máximas y evitar la noche.",
        27f, azul, 1020, true), 30f, alto - 105f)
    return bmp
}
