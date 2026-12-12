package com.obrapro.app

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val OFICIOS = listOf("Albañil", "Ayudante", "Carpintero", "Varillero", "Plomero", "Electricista", "Pintor", "Otro")

/** Calcula lo que se le debe a cada trabajador en la semana [desde]..[hasta]. */
fun calcularPagos(d: Datos, desde: String, hasta: String): List<FilaPago> =
    d.trabajadores.filter { it.activo || d.asistencias.any { a -> a.trabajadorId == it.id && a.fecha in desde..hasta } }
        .sortedBy { it.nombre }
        .map { t ->
            val dias = d.asistencias.filter { it.trabajadorId == t.id && it.fecha >= desde && it.fecha <= hasta }
                .sumOf { if (it.tipo == "M") 0.5 else 1.0 }
            val bruto = dias * t.pagoDia
            val vales = d.vales.filter { it.trabajadorId == t.id && !it.descontado && it.fecha <= hasta }.sumOf { it.monto }
            FilaPago(t, dias, bruto, vales, bruto - vales)
        }

@Composable
fun PantallaCuadrilla(ir: (P) -> Unit) {
    val ctx = LocalContext.current
    val d = Repo.datos
    var semana by remember { mutableStateOf(semanaDe(isoHoy())) }
    var vale by remember { mutableStateOf<Trabajador?>(null) }
    var confirmarPago by remember { mutableStateOf(false) }
    val (desde, hasta) = semana
    val filas = calcularPagos(d, desde, hasta)
    val pagadoIds = d.pagos.filter { it.desde == desde }.map { it.trabajadorId }.toSet()
    val porPagar = filas.filter { it.t.id !in pagadoIds && (it.dias > 0 || it.vales > 0) }

    Column(Modifier.fillMaxSize()) {
        Barra("Cuadrilla", "Asistencia, vales y pago del sábado")
        LazyColumn(contentPadding = PaddingValues(16.dp)) {
            item {
                Titulo("💸 Pago de la semana")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { semana = semanaDe(sumarDias(desde, -7)) }) { Text("◀", fontSize = 20.sp) }
                    Text(
                        "${fechaIsoBonita(desde)} → ${fechaIsoBonita(hasta)}", Modifier.weight(1f),
                        fontWeight = FontWeight.Bold, color = Oscuro, fontSize = 15.sp
                    )
                    TextButton(onClick = { if (hasta < isoHoy()) semana = semanaDe(sumarDias(desde, 7)) }) { Text("▶", fontSize = 20.sp) }
                }
                if (filas.isEmpty()) Vacio("Agrega a tu gente abajo y marca la asistencia en cada obra (pestaña 👷 Lista).")
            }
            items(filas, key = { it.t.id }) { f ->
                val pagado = f.t.id in pagadoIds
                Tarjeta {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(f.t.nombre, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Oscuro)
                            Text("${f.t.oficio} · ${rd(f.t.pagoDia)}/día", color = Gris, fontSize = 13.sp)
                        }
                        if (pagado) Etiqueta("✔ PAGADO", Verde)
                    }
                    Spacer(Modifier.height(6.dp))
                    FilaDato("Días trabajados", fmtDias(f.dias))
                    FilaDato("Ganado", rd(f.bruto))
                    if (f.vales > 0) FilaDato("− Vales", rd(f.vales), colorDer = Rojo)
                    FilaDato("A pagar", rd(f.neto), negrita = true)
                    Row {
                        TextButton(onClick = { vale = f.t }) { Text("💵 Dar vale") }
                        Spacer(Modifier.weight(1f))
                        if (f.t.telefono.isNotBlank()) TextButton(onClick = {
                            compartirTexto(
                                ctx,
                                "Hola ${f.t.nombre}, tu pago de la semana (${fechaIsoBonita(desde)} al ${fechaIsoBonita(hasta)}):\n" +
                                    "Días: ${fmtDias(f.dias)} x ${rd(f.t.pagoDia)} = ${rd(f.bruto)}\n" +
                                    (if (f.vales > 0) "Vales: −${rd(f.vales)}\n" else "") +
                                    "A pagar: ${rd(f.neto)}",
                                f.t.telefono
                            )
                        }) { Text("📤 Enviarle") }
                    }
                }
            }
            if (filas.isNotEmpty()) item {
                Tarjeta { FilaDato("TOTAL A PAGAR", rd(porPagar.sumOf { it.neto }), negrita = true) }
                if (porPagar.isNotEmpty()) BotonGrande("✅ Marcar la semana como pagada", color = Ambar) { confirmarPago = true }
                Spacer(Modifier.height(8.dp))
                BotonSecundario("📄 Hoja de pago en PDF") {
                    val f = Reportes.hojaPago(ctx, desde, hasta, filas.filter { it.dias > 0 || it.vales > 0 })
                    compartirArchivo(ctx, f, "application/pdf", "Pago de la semana ${fechaIsoBonita(desde)} al ${fechaIsoBonita(hasta)}")
                }
            }
            item {
                Titulo("👷 Mi gente")
                d.trabajadores.sortedWith(compareBy({ !it.activo }, { it.nombre })).forEach { t ->
                    Tarjeta(onClick = { ir(P.EditarTrabajador(t.id)) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(t.nombre, fontWeight = FontWeight.Bold, color = if (t.activo) Oscuro else Gris)
                                Text("${t.oficio} · ${rd(t.pagoDia)}/día", color = Gris, fontSize = 13.sp)
                            }
                            if (!t.activo) Etiqueta("Inactivo", Gris)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                BotonGrande("+ Agregar trabajador") { ir(P.EditarTrabajador(null)) }
            }
        }
    }

    vale?.let { t ->
        var monto by remember { mutableStateOf("") }
        var nota by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { vale = null },
            title = { Text("Vale para ${t.nombre}") },
            text = {
                Column {
                    Text("Se descontará en el próximo pago.", color = Gris, fontSize = 14.sp)
                    CampoMonto("Monto", monto, { monto = it })
                    CampoTexto("Nota (opcional)", nota, { nota = it })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = parseMonto(monto)
                    if (v > 0) Repo.update { dd -> dd.copy(vales = dd.vales + Vale(trabajadorId = t.id, fecha = isoHoy(), monto = v, nota = nota.trim())) }
                    vale = null
                }) { Text("Guardar vale") }
            },
            dismissButton = { TextButton(onClick = { vale = null }) { Text("Cancelar") } }
        )
    }
    if (confirmarPago) {
        Confirmar(
            "¿Ya pagaste la semana?",
            "Se marcarán como pagados ${porPagar.size} trabajadores por un total de ${rd(porPagar.sumOf { it.neto })} y se descontarán sus vales.",
            "Sí, pagado", { confirmarPago = false }
        ) {
            Repo.update { dd ->
                val pagos = porPagar.map { Pago(trabajadorId = it.t.id, desde = desde, hasta = hasta, dias = it.dias, bruto = it.bruto, vales = it.vales, neto = it.neto) }
                val ids = porPagar.map { it.t.id }.toSet()
                dd.copy(
                    pagos = dd.pagos + pagos,
                    vales = dd.vales.map { v -> if (v.trabajadorId in ids && !v.descontado && v.fecha <= hasta) v.copy(descontado = true) else v }
                )
            }
            confirmarPago = false
            Toast.makeText(ctx, "✔ Semana pagada", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun PantallaEditarTrabajador(id: String?, atras: () -> Unit) {
    val ctx = LocalContext.current
    val t0 = id?.let { i -> Repo.datos.trabajadores.firstOrNull { it.id == i } }
    var nombre by remember { mutableStateOf(t0?.nombre ?: "") }
    var tel by remember { mutableStateOf(t0?.telefono ?: "") }
    var oficio by remember { mutableStateOf(t0?.oficio ?: "Ayudante") }
    var pago by remember { mutableStateOf(t0?.pagoDia?.takeIf { it > 0 }?.let { "%.0f".format(it) } ?: "") }
    var activo by remember { mutableStateOf(t0?.activo ?: true) }
    var borrar by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Barra(if (t0 == null) "Nuevo trabajador" else "Editar trabajador", onBack = atras)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            CampoTexto("Nombre", nombre, { nombre = it }, voz = true)
            CampoTexto("Teléfono (opcional)", tel, { tel = it }, teclado = KeyboardType.Phone)
            Text("Oficio", fontWeight = FontWeight.SemiBold, color = Oscuro, modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OFICIOS.forEach { of ->
                    val sel = of == oficio
                    Text(
                        of, color = if (sel) Color.White else Oscuro, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (sel) Oscuro else Color(0xFFE5E7EB))
                            .clickable { oficio = of }.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
            CampoMonto("Pago por día", pago, { pago = it })
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                Text("Trabajando conmigo ahora", Modifier.weight(1f), color = Oscuro)
                Switch(checked = activo, onCheckedChange = { activo = it })
            }
            Spacer(Modifier.height(8.dp))
            BotonGrande("Guardar", color = Ambar) {
                if (nombre.isBlank()) { Toast.makeText(ctx, "Escribe el nombre", Toast.LENGTH_SHORT).show(); return@BotonGrande }
                val t = (t0 ?: Trabajador()).copy(nombre = nombre.trim(), telefono = tel.trim(), oficio = oficio, pagoDia = parseMonto(pago), activo = activo)
                Repo.update { d -> d.copy(trabajadores = d.trabajadores.filter { it.id != t.id } + t) }
                atras()
            }
            if (t0 != null) TextButton(onClick = { borrar = true }, modifier = Modifier.fillMaxWidth()) { Text("🗑 Borrar trabajador", color = Rojo) }
        }
    }
    if (borrar && t0 != null) {
        Confirmar("¿Borrar a ${t0.nombre}?", "Se borra también su asistencia y sus vales. Si solo ya no trabaja contigo, mejor desactívalo.", "Borrar", { borrar = false }) {
            Repo.update { d ->
                d.copy(
                    trabajadores = d.trabajadores.filter { it.id != t0.id },
                    asistencias = d.asistencias.filter { it.trabajadorId != t0.id },
                    vales = d.vales.filter { it.trabajadorId != t0.id }
                )
            }
            borrar = false
            atras()
        }
    }
}

@Composable
fun PantallaAjustes() {
    val ctx = LocalContext.current
    val p = Repo.datos.perfil
    var nombre by remember { mutableStateOf(p.nombre) }
    var tel by remember { mutableStateOf(p.telefono) }
    var negocio by remember { mutableStateOf(p.negocio) }
    var restaurar by remember { mutableStateOf<android.net.Uri?>(null) }
    val abrir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) restaurar = uri }

    Column(Modifier.fillMaxSize()) {
        Barra("Ajustes")
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            Titulo("Tus datos")
            Text("Aparecen en los reportes y presupuestos que envías.", color = Gris, fontSize = 13.sp)
            CampoTexto("Tu nombre (ej. Maestro Juan Pérez)", nombre, { nombre = it })
            CampoTexto("Tu teléfono", tel, { tel = it }, teclado = KeyboardType.Phone)
            CampoTexto("Nombre del negocio (opcional)", negocio, { negocio = it })
            BotonGrande("Guardar mis datos", color = Ambar) {
                Repo.update { d -> d.copy(perfil = Perfil(nombre.trim(), tel.trim(), negocio.trim())) }
                Toast.makeText(ctx, "Guardado", Toast.LENGTH_SHORT).show()
            }

            Titulo("Copia de seguridad")
            Text(
                "Todo se guarda en este teléfono. Si se pierde o se daña, se pierde todo. " +
                    "Haz una copia cada semana y mándatela por WhatsApp o guárdala en Google Drive.",
                color = Oscuro, fontSize = 14.sp
            )
            Spacer(Modifier.height(8.dp))
            BotonGrande("💾 Hacer copia de seguridad") {
                val f = crearRespaldo(ctx)
                Toast.makeText(ctx, "Copia guardada en Descargas/ObraPro", Toast.LENGTH_LONG).show()
                compartirArchivo(ctx, f, "application/zip", "Copia de seguridad de Obra Pro")
            }
            Spacer(Modifier.height(8.dp))
            BotonSecundario("📥 Restaurar una copia") { abrir.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }

            Titulo("Acerca de")
            Text("Obra Pro 1.0 · Hecha para maestros constructores de República Dominicana 🇩🇴", color = Gris, fontSize = 13.sp)
        }
    }
    restaurar?.let { uri ->
        Confirmar("¿Restaurar la copia?", "Se reemplazarán TODOS los datos actuales por los de la copia.", "Restaurar", { restaurar = null }) {
            val ok = restaurarRespaldo(ctx, uri)
            Toast.makeText(ctx, if (ok) "✔ Copia restaurada" else "Ese archivo no es una copia válida", Toast.LENGTH_LONG).show()
            restaurar = null
        }
    }
}
