package com.obrapro.app

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.max

val LOCALE_RD: Locale = Locale("es", "DO")
private val moneyFmt = DecimalFormat("#,##0.00")
private val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

fun rd(v: Double): String = "RD$ " + moneyFmt.format(v)

/** Acepta "12,500", "12500.50", "12 500" y similares. */
fun parseMonto(s: String): Double =
    s.replace("RD$", "").replace(" ", "").replace(",", "").trim().toDoubleOrNull() ?: 0.0

fun isoHoy(): String = isoFmt.format(Date())
fun isoDe(c: Calendar): String = isoFmt.format(c.time)
fun calDe(iso: String): Calendar = Calendar.getInstance().apply { time = isoFmt.parse(iso) ?: Date() }

fun fechaCorta(ms: Long): String = SimpleDateFormat("EEE d MMM", LOCALE_RD).format(Date(ms))
fun fechaLarga(ms: Long): String = SimpleDateFormat("EEEE d 'de' MMMM yyyy", LOCALE_RD).format(Date(ms))
fun fechaHora(ms: Long): String = SimpleDateFormat("d MMM yyyy, h:mm a", LOCALE_RD).format(Date(ms))
fun fechaIsoBonita(iso: String): String = fechaCorta(calDe(iso).timeInMillis)

/** Semana de trabajo de domingo a sábado que contiene [iso]. */
fun semanaDe(iso: String): Pair<String, String> {
    val c = calDe(iso)
    c.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
    val desde = isoDe(c)
    c.add(Calendar.DAY_OF_MONTH, 6)
    return desde to isoDe(c)
}

fun sumarDias(iso: String, n: Int): String {
    val c = calDe(iso); c.add(Calendar.DAY_OF_MONTH, n); return isoDe(c)
}

/** Números dominicanos (809/829/849) a formato internacional para WhatsApp. */
fun telefonoWhatsApp(tel: String): String {
    val d = tel.filter { it.isDigit() }
    return when {
        d.length == 10 -> "1$d"
        d.length == 11 && d.startsWith("1") -> d
        else -> d
    }
}

fun uriDe(ctx: Context, f: File): Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)

/** Comparte un archivo. Si hay teléfono e instalado WhatsApp, intenta abrir directamente ese chat. */
fun compartirArchivo(ctx: Context, f: File, mime: String, texto: String, telefono: String = "") {
    val uri = uriDe(ctx, f)
    val base = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, texto)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val num = telefonoWhatsApp(telefono)
    if (num.length >= 10) {
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            val wa = Intent(base).setPackage(pkg).putExtra("jid", "$num@s.whatsapp.net")
            try { ctx.startActivity(wa); return } catch (_: Exception) {}
        }
    }
    ctx.startActivity(Intent.createChooser(base, "Enviar"))
}

fun compartirTexto(ctx: Context, texto: String, telefono: String = "") {
    val num = telefonoWhatsApp(telefono)
    if (num.length >= 10) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$num?text=" + Uri.encode(texto))))
            return
        } catch (_: Exception) {}
    }
    val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, texto) }
    ctx.startActivity(Intent.createChooser(i, "Enviar"))
}

fun llamar(ctx: Context, tel: String) {
    try { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + tel.filter { it.isDigit() || it == '+' }))) } catch (_: Exception) {}
}

// ------------------------------------------------------------------ fotos

fun dirFotos(): File = File(Repo.filesDir, "fotos").apply { mkdirs() }

fun nuevoArchivoFoto(): File = File(dirFotos(), "f_${System.currentTimeMillis()}_${nuevoId().take(4)}.jpg")

fun fotoFile(nombre: String): File = File(dirFotos(), nombre)

/** Reduce la foto a 1600 px como máximo, corrige la rotación y la guarda en la app. Devuelve el nombre. */
fun guardarFotoReducida(ctx: Context, origen: Uri, destino: File = nuevoArchivoFoto()): String? = try {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ctx.contentResolver.openInputStream(origen)?.use { BitmapFactory.decodeStream(it, null, opts) }
    var sample = 1
    while (max(opts.outWidth, opts.outHeight) / sample > 3200) sample *= 2
    val bmp = ctx.contentResolver.openInputStream(origen)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: throw IllegalStateException()
    val rot = ctx.contentResolver.openInputStream(origen)?.use {
        when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    } ?: 0
    val longest = max(bmp.width, bmp.height)
    val scale = if (longest > 1600) 1600f / longest else 1f
    val m = Matrix().apply { postScale(scale, scale); postRotate(rot.toFloat()) }
    val out = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    destino.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 82, it) }
    destino.name
} catch (e: Exception) {
    null
}

fun miniatura(nombre: String, lado: Int = 240): Bitmap? = try {
    val f = fotoFile(nombre)
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.absolutePath, o)
    var s = 1
    while (max(o.outWidth, o.outHeight) / s > lado * 2) s *= 2
    BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = s })
} catch (e: Exception) { null }

// ------------------------------------------------------------------ voz

fun intentVoz(prompt: String): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-DO")
    putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
}

// ------------------------------------------------------------------ copia de seguridad

/** Crea un .zip con los datos y todas las fotos y lo guarda en Descargas. Devuelve el archivo temporal para compartirlo. */
fun crearRespaldo(ctx: Context): File {
    val nombre = "ObraPro_respaldo_${SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())}.zip"
    val tmp = File(ctx.cacheDir, nombre)
    ZipOutputStream(tmp.outputStream().buffered()).use { zip ->
        zip.putNextEntry(ZipEntry("datos.json"))
        zip.write(Repo.toJson().toByteArray())
        zip.closeEntry()
        dirFotos().listFiles()?.forEach { f ->
            zip.putNextEntry(ZipEntry("fotos/${f.name}"))
            f.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
    }
    if (Build.VERSION.SDK_INT >= 29) {
        try {
            val cv = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, nombre)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/zip")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/ObraPro")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
            if (uri != null) ctx.contentResolver.openOutputStream(uri)?.use { out -> tmp.inputStream().use { it.copyTo(out) } }
        } catch (_: Exception) {}
    }
    return tmp
}

fun restaurarRespaldo(ctx: Context, uri: Uri): Boolean = try {
    var json: String? = null
    ctx.contentResolver.openInputStream(uri)?.use { ins ->
        ZipInputStream(ins.buffered()).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                when {
                    e.name == "datos.json" -> json = zip.readBytes().toString(Charsets.UTF_8)
                    e.name.startsWith("fotos/") && !e.isDirectory -> {
                        val f = File(dirFotos(), File(e.name).name)
                        f.outputStream().use { zip.copyTo(it) }
                    }
                }
                e = zip.nextEntry
            }
        }
    }
    json?.let { Repo.replaceAll(it) } ?: false
} catch (e: Exception) {
    false
}
