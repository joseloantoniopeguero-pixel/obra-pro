package com.obrapro.app

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

// ------------------------------------------------------------------ diario

@Composable
fun TabDiario(o: Obra, ir: (P) -> Unit) {
    val ctx = LocalContext.current
    val d = Repo.datos
    var borrar by remember { mutableStateOf<Bitacora?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp)) {
        item {
            BotonGrande("📝 Reporte de hoy", color = Ambar) { ir(P.NuevoDiario(o.id)) }
            Text(
                "Cuenta lo que se hizo hablando 🎙️ y toma fotos. El cliente recibe un reporte limpio por WhatsApp.",
                color = Gris, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp)
            )
        }
        val lista = d.bitacoraDe(o.id)
        if (lista.isEmpty()) item { Vacio("Aún no hay reportes de esta obra.") }
        items(lista, key = { it.id }) { b ->
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(fechaCorta(b.fecha).replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.Bold, color = Oscuro, modifier = Modifier.weight(1f))
                    Etiqueta("${b.avance} %", Ambar)
                }
                if (b.nota.isNotBlank()) Text(b.nota, fontSize = 15.sp, color = Oscuro, modifier = Modifier.padding(top = 6.dp))
                if (b.faltantes.isNotBlank()) Text("⚠ Falta: ${b.faltantes}", fontSize = 14.sp, color = Rojo, modifier = Modifier.padding(top = 4.dp))
                FilaFotos(b.fotos, 72)
                Row {
                    TextButton(onClick = {
                        val f = Reportes.diario(ctx, o, b)
                        compartirArchivo(ctx, f, "application/pdf", "Saludos ${o.cliente}, le envío el reporte de hoy de la obra. Avance: ${b.avance} %.", o.telefonoCliente)
                    }) { Text("📤 Enviar al cliente") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { borrar = b }) { Text("🗑", color = Rojo) }
                }
            }
        }
    }
    borrar?.let { b ->
        Confirmar("¿Borrar reporte?", "Reporte del ${fechaCorta(b.fecha)}", "Borrar", { borrar = null }) {
            Repo.update { dd -> dd.copy(bitacoras = dd.bitacoras.filter { it.id != b.id }) }
            borrar = null
        }
    }
}

@Composable
fun PantallaNuevoDiario(obraId: String, atras: () -> Unit) {
    val ctx = LocalContext.current
    val o = Repo.datos.obras.firstOrNull { it.id == obraId }
    if (o == null) { LaunchedEffect(Unit) { atras() }; return }
    var nota by remember { mutableStateOf("") }
    var faltan by remember { mutableStateOf("") }
    var avance by remember { mutableFloatStateOf(Repo.datos.avance(obraId).toFloat()) }
    var fotos by remember { mutableStateOf(listOf<String>()) }

    fun guardar(): Bitacora? {
        if (nota.isBlank() && fotos.isEmpty()) {
            Toast.makeText(ctx, "Cuenta qué se hizo o añade una foto", Toast.LENGTH_SHORT).show(); return null
        }
        val b = Bitacora(obraId = obraId, nota = nota.trim(), faltantes = faltan.trim(), avance = avance.roundToInt(), fotos = fotos)
        Repo.update { d -> d.copy(bitacoras = d.bitacoras + b) }
        return b
    }

    Column(Modifier.fillMaxSize()) {
        Barra("Reporte de hoy", o.nombre, onBack = atras)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            CampoTexto("¿Qué se hizo hoy?", nota, { nota = it }, voz = true, lineas = 4)
            CampoTexto("¿Qué falta o qué material se necesita?", faltan, { faltan = it }, voz = true, lineas = 2)
            Spacer(Modifier.height(8.dp))
            Text("Avance general de la obra: ${avance.roundToInt()} %", fontWeight = FontWeight.Bold, color = Oscuro)
            Slider(
                value = avance, onValueChange = { avance = it }, valueRange = 0f..100f, steps = 19,
                colors = SliderDefaults.colors(thumbColor = Ambar, activeTrackColor = Ambar)
            )
            EditorFotos(fotos) { fotos = it }
            Spacer(Modifier.height(16.dp))
            BotonGrande("Guardar y enviar al cliente", color = Ambar) {
                guardar()?.let { b ->
                    val f = Reportes.diario(ctx, o, b)
                    compartirArchivo(ctx, f, "application/pdf", "Saludos ${o.cliente}, le envío el reporte de hoy de la obra. Avance: ${b.avance} %.", o.telefonoCliente)
                    atras()
                }
            }
            Spacer(Modifier.height(8.dp))
            BotonSecundario("Solo guardar") { if (guardar() != null) atras() }
        }
    }
}

// ------------------------------------------------------------------ extras

@Composable
fun TabExtras(o: Obra, ir: (P) -> Unit) {
    val d = Repo.datos
    val lista = d.extrasDe(o.id)
    LazyColumn(contentPadding = PaddingValues(16.dp)) {
        item {
            Tarjeta {
                Text("🛡️ Regla de oro", fontWeight = FontWeight.Bold, color = Oscuro)
                Text(
                    "Antes de hacer cualquier trabajo que no estaba en el ajuste, anótalo aquí con su precio y que el cliente lo apruebe. Lo aprobado se suma solo a lo que te deben.",
                    fontSize = 14.sp, color = Oscuro
                )
            }
            Spacer(Modifier.height(6.dp))
            BotonGrande("+ Nuevo extra", color = Ambar) { ir(P.NuevoExtra(o.id)) }
            Spacer(Modifier.height(8.dp))
            if (lista.isNotEmpty()) {
                Tarjeta {
                    FilaDato("Aprobados", rd(d.extrasAprobados(o.id)), colorDer = Verde)
                    FilaDato("Esperando aprobación", rd(lista.filter { it.estado == EstadoExtra.PENDIENTE }.sumOf { it.total }), colorDer = Ambar)
                }
            }
        }
        if (lista.isEmpty()) item { Vacio("Sin extras todavía.") }
        items(lista, key = { it.id }) { e ->
            Tarjeta(onClick = { ir(P.VerExtra(e.id)) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("No. ${e.numero}", fontWeight = FontWeight.Bold, color = Gris, fontSize = 13.sp)
                    Spacer(Modifier.weight(1f))
                    EtiquetaEstado(e.estado)
                }
                Text(e.descripcion.ifBlank { "(sin descripción)" }, fontSize = 16.sp, color = Oscuro, maxLines = 2, modifier = Modifier.padding(vertical = 4.dp))
                Row {
                    Text(fechaCorta(e.fecha), color = Gris, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(rd(e.total), fontWeight = FontWeight.Bold, color = Oscuro)
                }
            }
        }
    }
}

@Composable
fun EtiquetaEstado(estado: String) = when (estado) {
    EstadoExtra.APROBADO -> Etiqueta("✔ APROBADO", Verde)
    EstadoExtra.RECHAZADO -> Etiqueta("✖ NO APROBADO", Rojo)
    else -> Etiqueta("⏳ PENDIENTE", Ambar)
}

@Composable
fun PantallaNuevoExtra(obraId: String, atras: () -> Unit, reemplazar: (P) -> Unit) {
    val ctx = LocalContext.current
    val o = Repo.datos.obras.firstOrNull { it.id == obraId }
    if (o == null) { LaunchedEffect(Unit) { atras() }; return }
    var desc by remember { mutableStateOf("") }
    var mat by remember { mutableStateOf("") }
    var mo by remember { mutableStateOf("") }
    var fotos by remember { mutableStateOf(listOf<String>()) }
    var lineas by remember { mutableStateOf(listOf<LineaMat>()) }
    var usarLista by remember { mutableStateOf(false) }
    var pedir by remember { mutableStateOf(false) }
    var cargar by remember { mutableStateOf(false) }
    val materialTotal = if (usarLista) lineas.sumOf { it.subtotal } else parseMonto(mat)
    Column(Modifier.fillMaxSize()) {
        Barra("Nuevo extra", o.nombre, onBack = atras)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            CampoTexto("¿Qué pidió el cliente?", desc, { desc = it }, voz = true, lineas = 3)
            Text("Ej.: \"Abrir otra ventana de 1.20 x 1.00 en la habitación principal\"", color = Gris, fontSize = 13.sp)
            EditorFotos(fotos) { fotos = it }
            if (usarLista) {
                Titulo("🧱 Materiales")
                EditorLineas(lineas) { lineas = it }
                if (lineas.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    BotonSecundario("🛒 Pedir precios a una ferretería") { pedir = true }
                    Spacer(Modifier.height(6.dp))
                    BotonSecundario("💲 Poner los precios que me dio") { cargar = true }
                }
            } else {
                CampoMonto("Costo de materiales", mat, { mat = it })
                TextButton(onClick = { usarLista = true }) { Text("🧱 Calcular materiales con mi lista de precios") }
            }
            CampoMonto("Mano de obra", mo, { mo = it })
            Tarjeta { FilaDato("Total del extra", rd(materialTotal + parseMonto(mo)), negrita = true) }
            Spacer(Modifier.height(12.dp))
            BotonGrande("Guardar extra", color = Ambar) {
                if (desc.isBlank()) { Toast.makeText(ctx, "Describe el trabajo extra", Toast.LENGTH_SHORT).show(); return@BotonGrande }
                val numero = (Repo.datos.extras.filter { it.obraId == obraId }.maxOfOrNull { it.numero } ?: 0) + 1
                val e = Extra(
                    obraId = obraId, numero = numero, descripcion = desc.trim(), material = materialTotal,
                    manoObra = parseMonto(mo), fotos = fotos, lineas = if (usarLista) lineas else emptyList()
                )
                Repo.update { d -> d.copy(extras = d.extras + e) }
                reemplazar(P.VerExtra(e.id))
            }
        }
    }
    if (pedir) DialogoPedirCotizacion(lineas) { pedir = false }
    if (cargar) DialogoCargarCotizacion(lineas, onClose = { cargar = false }) { lineas = it; cargar = false }
}

@Composable
fun PantallaVerExtra(id: String, atras: () -> Unit) {
    val ctx = LocalContext.current
    val d = Repo.datos
    val e = d.extras.firstOrNull { it.id == id }
    val o = e?.let { x -> d.obras.firstOrNull { it.id == x.obraId } }
    if (e == null || o == null) { LaunchedEffect(Unit) { atras() }; return }
    var firmar by remember { mutableStateOf(false) }
    var porWhatsapp by remember { mutableStateOf(false) }
    var rechazar by remember { mutableStateOf(false) }
    var borrar by remember { mutableStateOf(false) }

    fun cambiar(f: (Extra) -> Extra) = Repo.update { dd -> dd.copy(extras = dd.extras.map { if (it.id == e.id) f(it) else it }) }

    Column(Modifier.fillMaxSize()) {
        Barra("Extra No. ${e.numero}", o.nombre, onBack = atras)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(fechaCorta(e.fecha), color = Gris, modifier = Modifier.weight(1f))
                    EtiquetaEstado(e.estado)
                }
                Text(e.descripcion, fontSize = 17.sp, color = Oscuro, modifier = Modifier.padding(vertical = 8.dp))
                e.lineas.forEach { l ->
                    Text("• ${fmtCant(l.cantidad)} ${l.unidad} ${l.nombre} × ${rd(l.precio)} = ${rd(l.subtotal)}", fontSize = 13.sp, color = Gris)
                }
                FilaDato("Materiales", rd(e.material))
                FilaDato("Mano de obra", rd(e.manoObra))
                FilaDato("Total", rd(e.total), negrita = true)
                if (e.estado == EstadoExtra.APROBADO) {
                    Spacer(Modifier.height(6.dp))
                    Text("Aprobado por ${e.aprobadoPor.ifBlank { o.cliente }} · ${e.formaAprobacion}", color = Verde, fontWeight = FontWeight.SemiBold)
                    Text(fechaHora(e.fechaAprobado), color = Gris, fontSize = 13.sp)
                    e.firma?.let { Miniatura(it, 140) }
                }
            }
            EditorFotos(e.fotos) { nuevas -> cambiar { it.copy(fotos = nuevas) } }
            if (e.estado == EstadoExtra.APROBADO) {
                Text("Consejo: si lo aprobó por WhatsApp, guarda aquí una captura del mensaje como prueba.", color = Gris, fontSize = 13.sp)
            }
            Spacer(Modifier.height(12.dp))
            when (e.estado) {
                EstadoExtra.PENDIENTE -> {
                    BotonGrande("📤 Enviar al cliente para aprobar", color = Ambar) {
                        val f = Reportes.extra(ctx, o, e)
                        compartirArchivo(ctx, f, "application/pdf",
                            "Saludos ${o.cliente}. Le envío el trabajo extra No. ${e.numero}: ${e.descripcion}. Total: ${rd(e.total)}. Para aprobarlo, responda APROBADO.",
                            o.telefonoCliente)
                    }
                    Spacer(Modifier.height(8.dp))
                    BotonGrande("✍️ El cliente firma aquí") { firmar = true }
                    Spacer(Modifier.height(8.dp))
                    BotonSecundario("✅ Lo aprobó por WhatsApp") { porWhatsapp = true }
                    Spacer(Modifier.height(8.dp))
                    BotonSecundario("✖ No lo aprobó") { rechazar = true }
                }
                EstadoExtra.APROBADO -> {
                    BotonGrande("📤 Enviar comprobante al cliente", color = Ambar) {
                        val f = Reportes.extra(ctx, o, e)
                        compartirArchivo(ctx, f, "application/pdf",
                            "Saludos ${o.cliente}. Comprobante del extra No. ${e.numero} aprobado: ${rd(e.total)}.", o.telefonoCliente)
                    }
                    Spacer(Modifier.height(8.dp))
                    BotonSecundario(if (e.cobrado) "💵 Cobrado ✔ (tocar para desmarcar)" else "💵 Marcar como cobrado") {
                        cambiar { it.copy(cobrado = !it.cobrado) }
                    }
                }
                else -> BotonSecundario("↩️ Volver a pendiente") { cambiar { it.copy(estado = EstadoExtra.PENDIENTE) } }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { borrar = true }, modifier = Modifier.fillMaxWidth()) { Text("🗑 Borrar extra", color = Rojo) }
        }
    }

    if (firmar) {
        DialogoFirma(o.cliente, onCancel = { firmar = false }) { archivo, quien ->
            cambiar {
                it.copy(estado = EstadoExtra.APROBADO, firma = archivo, aprobadoPor = quien.trim(),
                    formaAprobacion = "Firma en el teléfono", fechaAprobado = System.currentTimeMillis())
            }
            firmar = false
            Toast.makeText(ctx, "✔ Extra aprobado y firmado", Toast.LENGTH_SHORT).show()
        }
    }
    if (porWhatsapp) {
        Confirmar("¿El cliente lo aprobó por WhatsApp?", "Se marcará como aprobado y se sumará a lo que te deben. Luego guarda una captura del mensaje en las fotos.", "Sí, lo aprobó", { porWhatsapp = false }) {
            cambiar { it.copy(estado = EstadoExtra.APROBADO, aprobadoPor = o.cliente, formaAprobacion = "WhatsApp", fechaAprobado = System.currentTimeMillis()) }
            porWhatsapp = false
        }
    }
    if (rechazar) {
        Confirmar("¿El cliente no lo aprobó?", "No se sumará al total. Consejo: no hagas el trabajo sin aprobación.", "Marcar no aprobado", { rechazar = false }) {
            cambiar { it.copy(estado = EstadoExtra.RECHAZADO) }
            rechazar = false
        }
    }
    if (borrar) {
        Confirmar("¿Borrar este extra?", "No se puede deshacer.", "Borrar", { borrar = false }) {
            Repo.update { dd -> dd.copy(extras = dd.extras.filter { it.id != e.id }) }
            borrar = false
            atras()
        }
    }
}

// ------------------------------------------------------------------ asistencia

@Composable
fun TabAsistencia(o: Obra) {
    val d = Repo.datos
    var fecha by remember { mutableStateOf(isoHoy()) }
    val activos = d.trabajadores.filter { it.activo }.sortedBy { it.nombre }

    fun marcar(t: Trabajador, tipo: String?) = Repo.update { dd ->
        val sin = dd.asistencias.filterNot { it.obraId == o.id && it.fecha == fecha && it.trabajadorId == t.id }
        dd.copy(asistencias = if (tipo == null) sin else sin + Asistencia(obraId = o.id, fecha = fecha, trabajadorId = t.id, tipo = tipo))
    }

    LazyColumn(contentPadding = PaddingValues(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { fecha = sumarDias(fecha, -1) }) { Text("◀", fontSize = 20.sp) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(fechaIsoBonita(fecha).replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Oscuro)
                    if (fecha == isoHoy()) Text("Hoy", color = Gris, fontSize = 13.sp)
                }
                TextButton(onClick = { if (fecha < isoHoy()) fecha = sumarDias(fecha, 1) }) { Text("▶", fontSize = 20.sp) }
            }
            if (activos.isEmpty()) {
                Vacio("Primero agrega a tu gente en la pestaña 👷 Cuadrilla (abajo, en la pantalla principal).")
            } else {
                val hoy = d.asistencias.filter { it.obraId == o.id && it.fecha == fecha }
                val dias = hoy.sumOf { if (it.tipo == "M") 0.5 else 1.0 }
                val costo = hoy.sumOf { a -> (d.trabajador(a.trabajadorId)?.pagoDia ?: 0.0) * if (a.tipo == "M") 0.5 else 1.0 }
                Tarjeta { FilaDato("Personal en la obra: ${fmtDias(dias)}", "Costo: ${rd(costo)}", negrita = true) }
                BotonSecundario("✔ Todos vinieron el día completo") { activos.forEach { marcar(it, "D") } }
                Spacer(Modifier.height(8.dp))
            }
        }
        items(activos, key = { it.id }) { t ->
            val actual = d.asistencias.firstOrNull { it.obraId == o.id && it.fecha == fecha && it.trabajadorId == t.id }?.tipo
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t.nombre, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Oscuro)
                        Text(t.oficio, color = Gris, fontSize = 13.sp)
                    }
                    Opcion("Día", actual == "D", Verde) { marcar(t, if (actual == "D") null else "D") }
                    Opcion("½", actual == "M", Ambar) { marcar(t, if (actual == "M") null else "M") }
                    Opcion("No", actual == null, Color(0xFF9CA3AF)) { marcar(t, null) }
                }
            }
        }
    }
}

@Composable
fun Opcion(texto: String, activo: Boolean, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.padding(start = 6.dp).size(width = 52.dp, height = 44.dp).clip(RoundedCornerShape(10.dp))
            .background(if (activo) color else Color(0xFFF3F4F6)).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(texto, color = if (activo) Color.White else Oscuro, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
}

@Suppress("unused")
private val espacioEntre = Arrangement.spacedBy(8.dp)

@Suppress("unused")
private fun Modifier.ancho() = this.fillMaxWidth()
