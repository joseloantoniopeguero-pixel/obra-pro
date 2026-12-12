package com.obrapro.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.File

/** Generador sencillo de PDF tamaño carta con texto, tablas y fotos. */
class PdfMaker(private val titulo: String) {
    private val doc = PdfDocument()
    private val W = 612
    private val H = 792
    private val M = 40f
    private var page: PdfDocument.Page? = null
    private lateinit var c: Canvas
    private var y = 0f
    private var pageNum = 0

    private val pTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 20f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(31, 42, 55) }
    private val pH = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 13f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(31, 42, 55) }
    private val pT = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = Color.rgb(40, 40, 40) }
    private val pSmall = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f; color = Color.GRAY }
    private val pBar = Paint().apply { color = Color.rgb(245, 158, 11) }
    private val pLine = Paint().apply { color = Color.rgb(220, 220, 220); strokeWidth = 1f }
    private val pBox = Paint().apply { color = Color.rgb(243, 244, 246) }

    init { nuevaPagina() }

    private fun nuevaPagina() {
        page?.let { doc.finishPage(it) }
        pageNum++
        val p = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNum).create())
        page = p
        c = p.canvas
        c.drawRect(0f, 0f, W.toFloat(), 8f, pBar)
        y = M + 10
        val perfil = Repo.datos.perfil
        val quien = listOf(perfil.negocio, perfil.nombre).filter { it.isNotBlank() }.joinToString(" · ")
        if (quien.isNotBlank()) c.drawText(quien + if (perfil.telefono.isNotBlank()) "  ·  Tel. ${perfil.telefono}" else "", M, y, pSmall)
        c.drawText("Pág. $pageNum", W - M - 40, y, pSmall)
        y += 12
    }

    private fun espacio(h: Float) { if (y + h > H - M) nuevaPagina() }

    fun titulo(): PdfMaker { espacio(40f); y += 16; c.drawText(titulo, M, y, pTitle); y += 18; return this }

    fun seccion(t: String): PdfMaker { espacio(30f); y += 10; c.drawText(t, M, y, pH); y += 6; c.drawLine(M, y, W - M, y, pLine); y += 14; return this }

    fun texto(t: String, paint: Paint = pT): PdfMaker {
        val maxW = W - 2 * M
        for (parrafo in t.split("\n")) {
            var linea = ""
            for (palabra in parrafo.split(" ")) {
                val prueba = if (linea.isEmpty()) palabra else "$linea $palabra"
                if (paint.measureText(prueba) > maxW && linea.isNotEmpty()) {
                    espacio(15f); c.drawText(linea, M, y, paint); y += 15; linea = palabra
                } else linea = prueba
            }
            espacio(15f); c.drawText(linea, M, y, paint); y += 15
        }
        return this
    }

    fun nota(t: String) = texto(t, pSmall)

    fun fila(izq: String, der: String, negrita: Boolean = false): PdfMaker {
        espacio(18f)
        val p = if (negrita) pH else pT
        c.drawText(izq, M, y, p)
        c.drawText(der, W - M - p.measureText(der), y, p)
        y += 17
        return this
    }

    fun cuadroTotal(izq: String, der: String): PdfMaker {
        espacio(34f)
        c.drawRect(M, y - 4, W - M, y + 24, pBox)
        c.drawText(izq, M + 10, y + 15, pH)
        val p = Paint(pTitle).apply { textSize = 16f }
        c.drawText(der, W - M - 10 - p.measureText(der), y + 16, p)
        y += 34
        return this
    }

    fun tabla(cabecera: List<String>, filas: List<List<String>>, anchos: List<Float>): PdfMaker {
        val total = anchos.sum()
        val cols = anchos.map { it / total * (W - 2 * M) }
        fun dibujar(celdas: List<String>, paint: Paint) {
            espacio(18f)
            var x = M
            celdas.forEachIndexed { i, t ->
                var s = t
                while (paint.measureText(s) > cols[i] - 4 && s.length > 1) s = s.dropLast(1)
                if (i == 0) c.drawText(s, x, y, paint) else c.drawText(s, x + cols[i] - 4 - paint.measureText(s), y, paint)
                x += cols[i]
            }
            y += 6; c.drawLine(M, y, W - M, y, pLine); y += 12
        }
        dibujar(cabecera, pH)
        filas.forEach { dibujar(it, pT) }
        return this
    }

    fun fotos(nombres: List<String>): PdfMaker {
        if (nombres.isEmpty()) return this
        val gap = 10f
        val colW = (W - 2 * M - gap) / 2
        var i = 0
        while (i < nombres.size) {
            val fila = nombres.subList(i, minOf(i + 2, nombres.size)).mapNotNull { cargar(it, colW.toInt()) }
            val h = fila.maxOfOrNull { it.height * colW / it.width } ?: 0f
            if (h > 0) {
                espacio(h + gap)
                fila.forEachIndexed { k, b ->
                    val x = M + k * (colW + gap)
                    val bh = b.height * colW / b.width
                    c.drawBitmap(b, null, Rect(x.toInt(), y.toInt(), (x + colW).toInt(), (y + bh).toInt()), null)
                }
                y += h + gap
            }
            i += 2
        }
        return this
    }

    fun imagen(f: File, ancho: Float, alto: Float): PdfMaker {
        val b = BitmapFactory.decodeFile(f.absolutePath) ?: return this
        espacio(alto + 6)
        val ratio = minOf(ancho / b.width, alto / b.height)
        c.drawBitmap(b, null, Rect(M.toInt(), y.toInt(), (M + b.width * ratio).toInt(), (y + b.height * ratio).toInt()), null)
        y += b.height * ratio + 6
        return this
    }

    private fun cargar(nombre: String, ancho: Int): Bitmap? {
        val f = fotoFile(nombre)
        if (!f.exists()) return null
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, o)
        var s = 1
        while (o.outWidth / s > ancho * 3) s *= 2
        return BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = s })
    }

    fun guardar(ctx: Context, nombre: String): File {
        page?.let { doc.finishPage(it) }
        page = null
        val dir = File(ctx.cacheDir, "pdf").apply { mkdirs() }
        val f = File(dir, nombre.replace(Regex("[^A-Za-z0-9_\\-. ]"), "_") + ".pdf")
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        return f
    }
}

object Reportes {

    fun extra(ctx: Context, o: Obra, e: Extra): File {
        val pdf = PdfMaker("Trabajo extra No. ${e.numero}").titulo()
        pdf.texto("Obra: ${o.nombre}" + if (o.direccion.isNotBlank()) " — ${o.direccion}" else "")
            .texto("Cliente: ${o.cliente}")
            .texto("Fecha: ${fechaLarga(e.fecha)}")
            .seccion("Descripción del trabajo")
            .texto(e.descripcion.ifBlank { "—" })
            .seccion("Costo")
        if (e.lineas.isNotEmpty()) tablaMateriales(pdf, e.lineas)
        pdf.fila("Materiales", rd(e.material))
            .fila("Mano de obra", rd(e.manoObra))
            .cuadroTotal("TOTAL DEL EXTRA", rd(e.total))
        when (e.estado) {
            EstadoExtra.APROBADO -> {
                pdf.seccion("APROBADO por el cliente")
                pdf.texto("Aprobado por: ${e.aprobadoPor.ifBlank { o.cliente }}")
                pdf.texto("Fecha: ${fechaHora(e.fechaAprobado)}  ·  Forma: ${e.formaAprobacion}")
                e.firma?.let { pdf.imagen(fotoFile(it), 220f, 90f) }
            }
            EstadoExtra.RECHAZADO -> pdf.seccion("NO aprobado por el cliente")
            else -> pdf.seccion("Pendiente de aprobación")
                .texto("Para aprobar este trabajo extra, responda APROBADO a este mensaje. El costo se sumará al precio de la obra.")
        }
        if (e.fotos.isNotEmpty()) pdf.seccion("Fotos").fotos(e.fotos)
        return pdf.guardar(ctx, "Extra_${e.numero}_${o.nombre}")
    }

    fun tablaMateriales(pdf: PdfMaker, lineas: List<LineaMat>) {
        pdf.tabla(
            listOf("Material", "Cant.", "Unidad", "Precio", "Subtotal"),
            lineas.map { listOf(it.nombre, fmtCant(it.cantidad), it.unidad, rd(it.precio), rd(it.subtotal)) },
            listOf(4f, 1.2f, 1.4f, 2f, 2.2f)
        )
    }

    fun presupuesto(ctx: Context, pr: Presupuesto): File {
        val pdf = PdfMaker("Presupuesto No. ${pr.numero}").titulo()
        pdf.texto("Cliente: ${pr.cliente}")
        if (pr.direccion.isNotBlank()) pdf.texto("Lugar: ${pr.direccion}")
        pdf.texto("Fecha: ${fechaLarga(pr.fecha)}")
        if (pr.descripcion.isNotBlank()) pdf.seccion("Trabajo a realizar").texto(pr.descripcion)
        pdf.seccion("Costo")
        if (pr.mostrarDetalle && pr.lineas.isNotEmpty()) tablaMateriales(pdf, pr.lineas)
        pdf.fila("Materiales", rd(pr.materiales))
            .fila("Mano de obra", rd(pr.manoObra))
        if (pr.imprevistosPct > 0) pdf.fila("Imprevistos (${fmtCant(pr.imprevistosPct)} %)", rd(pr.imprevistos))
        pdf.cuadroTotal("TOTAL", rd(pr.total))
        pdf.nota("Precios de materiales válidos por 15 días. Pueden variar si suben los precios en las ferreterías.")
        return pdf.guardar(ctx, "Presupuesto_${pr.numero}_${pr.cliente}")
    }

    fun diario(ctx: Context, o: Obra, b: Bitacora): File {
        val pdf = PdfMaker("Reporte de obra").titulo()
        pdf.texto("Obra: ${o.nombre}").texto("Fecha: ${fechaLarga(b.fecha)}")
            .cuadroTotal("Avance general de la obra", "${b.avance} %")
            .seccion("Trabajo realizado").texto(b.nota.ifBlank { "—" })
        if (b.faltantes.isNotBlank()) pdf.seccion("Pendiente / material que falta").texto(b.faltantes)
        if (b.fotos.isNotEmpty()) pdf.seccion("Fotos del día").fotos(b.fotos)
        return pdf.guardar(ctx, "Reporte_${o.nombre}_${isoHoy()}")
    }

    fun estadoCuenta(ctx: Context, d: Datos, o: Obra): File {
        val pdf = PdfMaker("Estado de cuenta").titulo()
        pdf.texto("Obra: ${o.nombre}").texto("Cliente: ${o.cliente}").texto("Fecha: ${fechaLarga(System.currentTimeMillis())}")
            .seccion("Precio de la obra")
            .fila("Precio acordado (ajuste)", rd(o.precioAjuste))
        val aprobados = d.extrasDe(o.id).filter { it.estado == EstadoExtra.APROBADO }.sortedBy { it.numero }
        if (aprobados.isNotEmpty()) {
            pdf.seccion("Extras aprobados")
            aprobados.forEach { pdf.fila("No. ${it.numero}  ${it.descripcion.take(55)}", rd(it.total)) }
        }
        pdf.fila("TOTAL DE LA OBRA", rd(d.totalObra(o)), negrita = true)
        val abonos = d.abonosDe(o.id).sortedBy { it.fecha }
        pdf.seccion("Abonos recibidos")
        if (abonos.isEmpty()) pdf.texto("Ninguno")
        abonos.forEach { pdf.fila("${fechaCorta(it.fecha)}  ${it.nota}", rd(it.monto)) }
        pdf.fila("TOTAL ABONADO", rd(d.cobrado(o.id)), negrita = true)
        pdf.cuadroTotal("PENDIENTE POR PAGAR", rd(d.pendiente(o)))
        return pdf.guardar(ctx, "Estado_cuenta_${o.nombre}")
    }

    fun hojaPago(ctx: Context, desde: String, hasta: String, filas: List<FilaPago>): File {
        val pdf = PdfMaker("Pago de la semana").titulo()
        pdf.texto("Del ${fechaIsoBonita(desde)} al ${fechaIsoBonita(hasta)}")
        pdf.tabla(
            listOf("Trabajador", "Días", "Pago/día", "Bruto", "Vales", "A pagar"),
            filas.map { listOf(it.t.nombre, fmtDias(it.dias), rd(it.t.pagoDia), rd(it.bruto), rd(it.vales), rd(it.neto)) },
            listOf(3f, 1f, 2f, 2f, 2f, 2.2f)
        )
        pdf.cuadroTotal("TOTAL A PAGAR", rd(filas.sumOf { it.neto }))
        return pdf.guardar(ctx, "Pago_${desde}_$hasta")
    }
}

data class FilaPago(val t: Trabajador, val dias: Double, val bruto: Double, val vales: Double, val neto: Double)

fun fmtCant(d: Double): String = if (d % 1.0 == 0.0) d.toLong().toString() else "%.2f".format(d).trimEnd('0').trimEnd('.', ',')

fun fmtDias(d: Double): String = if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()
