package com.obrapro.app

import android.widget.Toast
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ------------------------------------------------------------------ lista de obras

@Composable
fun PantallaObras(ir: (P) -> Unit) {
    val d = Repo.datos
    var verTerminadas by remember { mutableStateOf(false) }
    val obras = d.obras.filter { it.activa != verTerminadas }.sortedByDescending { it.creada }
    Column(Modifier.fillMaxSize()) {
        Barra(if (verTerminadas) "Obras terminadas" else "Mis obras", d.perfil.nombre.ifBlank { "Obra Pro" })
        LazyColumn(contentPadding = PaddingValues(16.dp)) {
            if (d.obras.isEmpty()) {
                item {
                    Tarjeta {
                        Text("👋 Bienvenido", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Oscuro)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Esta app reemplaza el cuaderno:\n\n" +
                                "• 🛡️ Extras: lo que el cliente pide fuera del ajuste, con precio, fotos y su firma. Así nadie dice \"yo no pedí eso\".\n" +
                                "• 📝 Reporte del día: habla, toma fotos y se lo mandas al cliente por WhatsApp.\n" +
                                "• 👷 Cuadrilla: quién vino, los vales y cuánto pagar el sábado.\n" +
                                "• 💵 Cuánto te han abonado y cuánto te deben.\n\n" +
                                "Empieza creando tu primera obra.",
                            fontSize = 15.sp, color = Oscuro
                        )
                    }
                }
            }
            items(obras, key = { it.id }) { o ->
                val pendExtras = d.extrasDe(o.id).count { it.estado == EstadoExtra.PENDIENTE }
                val avance = d.avance(o.id)
                Tarjeta(onClick = { ir(P.Obra(o.id)) }) {
                    Text(o.nombre, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Oscuro)
                    Text("${o.cliente}${if (o.direccion.isNotBlank()) " · ${o.direccion}" else ""}", color = Gris, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LinearProgressIndicator(
                            progress = { avance / 100f }, color = Ambar, trackColor = Color(0xFFE5E7EB),
                            modifier = Modifier.weight(1f).height(8.dp)
                        )
                        Text("  $avance %", fontWeight = FontWeight.Bold, color = Oscuro)
                    }
                    Spacer(Modifier.height(6.dp))
                    FilaDato("Te deben", rd(d.pendiente(o)), colorDer = if (d.pendiente(o) > 0) Rojo else Verde)
                    if (pendExtras > 0) {
                        Spacer(Modifier.height(4.dp))
                        Etiqueta("⚠ $pendExtras extra${if (pendExtras > 1) "s" else ""} sin aprobar", Ambar)
                    }
                }
            }
            item {
                Spacer(Modifier.height(8.dp))
                if (!verTerminadas) BotonGrande("+ Nueva obra", color = Ambar) { ir(P.EditarObra(null)) }
                if (d.obras.any { !it.activa } || verTerminadas) {
                    TextButton(onClick = { verTerminadas = !verTerminadas }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (verTerminadas) "← Ver obras activas" else "Ver obras terminadas")
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ crear / editar obra

@Composable
fun PantallaEditarObra(id: String?, atras: () -> Unit, reemplazar: (P) -> Unit) {
    val ctx = LocalContext.current
    val existente = id?.let { i -> Repo.datos.obras.firstOrNull { it.id == i } }
    var nombre by remember { mutableStateOf(existente?.nombre ?: "") }
    var cliente by remember { mutableStateOf(existente?.cliente ?: "") }
    var tel by remember { mutableStateOf(existente?.telefonoCliente ?: "") }
    var dir by remember { mutableStateOf(existente?.direccion ?: "") }
    var precio by remember { mutableStateOf(existente?.precioAjuste?.takeIf { it > 0 }?.let { "%.0f".format(it) } ?: "") }
    var borrar by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Barra(if (existente == null) "Nueva obra" else "Editar obra", onBack = atras)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            CampoTexto("Nombre de la obra (ej. Casa de Doña Rosa)", nombre, { nombre = it }, voz = true)
            CampoTexto("Cliente / dueño", cliente, { cliente = it }, voz = true)
            CampoTexto("Teléfono del cliente (WhatsApp)", tel, { tel = it }, teclado = androidx.compose.ui.text.input.KeyboardType.Phone)
            CampoTexto("Dirección / sector", dir, { dir = it }, voz = true)
            CampoMonto("Precio acordado (ajuste)", precio, { precio = it })
            Text("Si trabajas por día y no por ajuste, déjalo en blanco.", color = Gris, fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
            BotonGrande("Guardar", color = Ambar) {
                if (nombre.isBlank()) {
                    Toast.makeText(ctx, "Ponle un nombre a la obra", Toast.LENGTH_SHORT).show(); return@BotonGrande
                }
                val o = (existente ?: Obra()).copy(
                    nombre = nombre.trim(), cliente = cliente.trim(), telefonoCliente = tel.trim(),
                    direccion = dir.trim(), precioAjuste = parseMonto(precio)
                )
                Repo.update { d -> d.copy(obras = d.obras.filter { it.id != o.id } + o) }
                if (existente == null) reemplazar(P.Obra(o.id)) else atras()
            }
            if (existente != null) {
                Spacer(Modifier.height(10.dp))
                BotonSecundario(if (existente.activa) "🏁 Marcar obra como terminada" else "↩️ Reactivar obra") {
                    Repo.update { d -> d.copy(obras = d.obras.map { if (it.id == existente.id) it.copy(activa = !it.activa) else it }) }
                    atras()
                }
                TextButton(onClick = { borrar = true }, modifier = Modifier.fillMaxWidth()) { Text("🗑 Borrar obra", color = Rojo) }
            }
        }
    }
    if (borrar && existente != null) {
        Confirmar("¿Borrar la obra?", "Se borrarán sus extras, reportes, abonos y asistencias. No se puede deshacer.", "Borrar", { borrar = false }) {
            val oid = existente.id
            Repo.update { d ->
                d.copy(
                    obras = d.obras.filter { it.id != oid },
                    extras = d.extras.filter { it.obraId != oid },
                    bitacoras = d.bitacoras.filter { it.obraId != oid },
                    abonos = d.abonos.filter { it.obraId != oid },
                    asistencias = d.asistencias.filter { it.obraId != oid }
                )
            }
            borrar = false
            atras(); atras()
        }
    }
}

// ------------------------------------------------------------------ detalle de obra

@Composable
fun PantallaObra(id: String, ir: (P) -> Unit, atras: () -> Unit) {
    val d = Repo.datos
    val o = d.obras.firstOrNull { it.id == id }
    if (o == null) { LaunchedEffect(Unit) { atras() }; return }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Barra(o.nombre, o.cliente, onBack = atras)
        val pend = d.extrasDe(o.id).count { it.estado == EstadoExtra.PENDIENTE }
        TabRow(selectedTabIndex = tab, containerColor = Color.White, contentColor = Oscuro) {
            listOf("💵 Cuentas", "📝 Diario", "🛡️ Extras" + if (pend > 0) " ($pend)" else "", "👷 Lista").forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t, fontSize = 13.sp, maxLines = 1) })
            }
        }
        when (tab) {
            0 -> TabCuentas(o, ir)
            1 -> TabDiario(o, ir)
            2 -> TabExtras(o, ir)
            else -> TabAsistencia(o)
        }
    }
}

@Composable
fun TabCuentas(o: Obra, ir: (P) -> Unit) {
    val ctx = LocalContext.current
    val d = Repo.datos
    var abonar by remember { mutableStateOf(false) }
    var borrarAbono by remember { mutableStateOf<Abono?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp)) {
        item {
            Tarjeta {
                FilaDato("Precio acordado (ajuste)", rd(o.precioAjuste))
                FilaDato("+ Extras aprobados", rd(d.extrasAprobados(o.id)))
                FilaDato("= Total de la obra", rd(d.totalObra(o)), negrita = true)
                Spacer(Modifier.height(6.dp))
                FilaDato("Te han abonado", rd(d.cobrado(o.id)), colorDer = Verde)
                FilaDato("Te deben", rd(d.pendiente(o)), negrita = true, colorDer = if (d.pendiente(o) > 0) Rojo else Verde)
            }
            Spacer(Modifier.height(6.dp))
            BotonGrande("💵 Registrar abono del cliente", color = Ambar) { abonar = true }
            Spacer(Modifier.height(8.dp))
            BotonSecundario("📤 Enviar estado de cuenta al cliente") {
                val f = Reportes.estadoCuenta(ctx, d, o)
                compartirArchivo(ctx, f, "application/pdf",
                    "Saludos ${o.cliente}, le envío el estado de cuenta de la obra ${o.nombre}. Pendiente: ${rd(d.pendiente(o))}.",
                    o.telefonoCliente)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (o.telefonoCliente.isNotBlank()) BotonSecundario("📞 Llamar", Modifier.weight(1f)) { llamar(ctx, o.telefonoCliente) }
                BotonSecundario("✏️ Editar obra", Modifier.weight(1f)) { ir(P.EditarObra(o.id)) }
            }
            Titulo("Abonos recibidos")
        }
        val abonos = d.abonosDe(o.id)
        if (abonos.isEmpty()) item { Vacio("Todavía no has registrado abonos.") }
        items(abonos, key = { it.id }) { a ->
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(rd(a.monto), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Verde)
                        Text(fechaCorta(a.fecha) + if (a.nota.isNotBlank()) " · ${a.nota}" else "", color = Gris, fontSize = 13.sp)
                    }
                    TextButton(onClick = { borrarAbono = a }) { Text("🗑") }
                }
            }
        }
    }
    if (abonar) {
        var monto by remember { mutableStateOf("") }
        var nota by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { abonar = false },
            title = { Text("Abono del cliente") },
            text = {
                Column {
                    CampoMonto("Monto recibido", monto, { monto = it })
                    CampoTexto("Nota (efectivo, transferencia…)", nota, { nota = it })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = parseMonto(monto)
                    if (v > 0) Repo.update { dd -> dd.copy(abonos = dd.abonos + Abono(obraId = o.id, monto = v, nota = nota.trim())) }
                    abonar = false
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { abonar = false }) { Text("Cancelar") } }
        )
    }
    borrarAbono?.let { a ->
        Confirmar("¿Borrar abono?", "${rd(a.monto)} del ${fechaCorta(a.fecha)}", "Borrar", { borrarAbono = null }) {
            Repo.update { dd -> dd.copy(abonos = dd.abonos.filter { it.id != a.id }) }
            borrarAbono = null
        }
    }
}
