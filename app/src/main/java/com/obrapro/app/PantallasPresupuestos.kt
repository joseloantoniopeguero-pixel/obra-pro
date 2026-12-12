package com.obrapro.app

import android.widget.Toast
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun EtiquetaPresupuesto(estado: String) = when (estado) {
    EstadoPresupuesto.ACEPTADO -> Etiqueta("✔ ACEPTADO", Verde)
    EstadoPresupuesto.RECHAZADO -> Etiqueta("✖ NO ACEPTADO", Rojo)
    EstadoPresupuesto.ENVIADO -> Etiqueta("📤 ENVIADO", Ambar)
    else -> Etiqueta("BORRADOR", Gris)
}

@Composable
fun PantallaPresupuestos(ir: (P) -> Unit) {
    val d = Repo.datos
    val lista = d.presupuestos.sortedByDescending { it.fecha }
    Column(Modifier.fillMaxSize()) {
        Barra("Presupuestos", "Para clientes que piden precio")
        LazyColumn(contentPadding = PaddingValues(16.dp)) {
            item {
                BotonGrande("+ Nuevo presupuesto", color = Ambar) { ir(P.EditarPresupuesto(null)) }
                Text(
                    "Usa tus precios de 📦 Precios. Cuando el cliente acepte, con un toque se convierte en obra.",
                    color = Gris, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp)
                )
                if (lista.isNotEmpty()) {
                    val aceptados = lista.count { it.estado == EstadoPresupuesto.ACEPTADO }
                    val decididos = lista.count { it.estado == EstadoPresupuesto.ACEPTADO || it.estado == EstadoPresupuesto.RECHAZADO }
                    if (decididos >= 3) Tarjeta {
                        FilaDato("Presupuestos aceptados", "$aceptados de $decididos (${aceptados * 100 / decididos} %)")
                    }
                }
            }
            if (lista.isEmpty()) item { Vacio("Todavía no has hecho presupuestos.") }
            items(lista, key = { it.id }) { pr ->
                Tarjeta(onClick = { ir(P.EditarPresupuesto(pr.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("No. ${pr.numero} · ${fechaCorta(pr.fecha)}", color = Gris, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        EtiquetaPresupuesto(pr.estado)
                    }
                    Text(pr.cliente.ifBlank { "(sin cliente)" }, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Oscuro)
                    if (pr.descripcion.isNotBlank()) Text(pr.descripcion, color = Oscuro, fontSize = 14.sp, maxLines = 2)
                    Text(rd(pr.total), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Oscuro, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
fun PantallaEditarPresupuesto(id: String?, atras: () -> Unit, reemplazar: (P) -> Unit) {
    val ctx = LocalContext.current
    val inicial = remember(id) {
        id?.let { i -> Repo.datos.presupuestos.firstOrNull { it.id == i } }
            ?: Presupuesto(numero = (Repo.datos.presupuestos.maxOfOrNull { it.numero } ?: 0) + 1)
    }
    val esNuevo = id == null
    var pr by remember(id) { mutableStateOf(inicial) }
    var pedir by remember { mutableStateOf(false) }
    var cargar by remember { mutableStateOf(false) }
    var aceptar by remember { mutableStateOf(false) }
    var borrar by remember { mutableStateOf(false) }

    fun guardar(p: Presupuesto = pr) {
        pr = p
        Repo.update { d -> d.copy(presupuestos = d.presupuestos.filter { it.id != p.id } + p) }
    }

    /** Guarda solo en cuanto el presupuesto tiene algo, para no dejar borradores vacíos. */
    fun set(p: Presupuesto) {
        pr = p
        if (!esNuevo || p.cliente.isNotBlank() || p.lineas.isNotEmpty() || p.descripcion.isNotBlank()) guardar(p)
    }

    val viejos = pr.lineas.count { l -> (Repo.datos.material(l.materialId)?.diasSinActualizar ?: 0) > DIAS_PRECIO_VIEJO }

    Column(Modifier.fillMaxSize()) {
        Barra("Presupuesto No. ${pr.numero}", pr.cliente, onBack = atras)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(fechaCorta(pr.fecha), color = Gris, modifier = Modifier.weight(1f))
                EtiquetaPresupuesto(pr.estado)
            }
            CampoTexto("Cliente", pr.cliente, { set(pr.copy(cliente = it)) }, voz = true)
            CampoTexto("Teléfono del cliente (WhatsApp)", pr.telefono, { set(pr.copy(telefono = it)) }, teclado = KeyboardType.Phone)
            CampoTexto("Lugar / dirección", pr.direccion, { set(pr.copy(direccion = it)) }, voz = true)
            CampoTexto("Trabajo a realizar", pr.descripcion, { set(pr.copy(descripcion = it)) }, voz = true, lineas = 3)

            Titulo("🧱 Materiales")
            EditorLineas(pr.lineas) { set(pr.copy(lineas = it)) }
            if (viejos > 0) Text("⚠ $viejos precio(s) con más de $DIAS_PRECIO_VIEJO días. Pide precios a la ferretería antes de enviarlo.", color = Rojo, fontSize = 13.sp)
            if (pr.lineas.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                BotonSecundario("🛒 Pedir precios a una ferretería") { pedir = true }
                Spacer(Modifier.height(6.dp))
                BotonSecundario("💲 Poner los precios que me dio") { cargar = true }
            }

            Titulo("👷 Mano de obra y total")
            CampoMonto("Mano de obra", if (pr.manoObra == 0.0) "" else fmtCant(pr.manoObra), { set(pr.copy(manoObra = parseMonto(it))) })
            CampoNumero("Imprevistos (%)", pr.imprevistosPct, Modifier.fillMaxWidth()) { set(pr.copy(imprevistosPct = it)) }
            Text("Un 5–10 % cubre desperdicio y pequeñas subidas de precio.", color = Gris, fontSize = 12.sp)
            Tarjeta {
                FilaDato("Materiales", rd(pr.materiales))
                FilaDato("Mano de obra", rd(pr.manoObra))
                if (pr.imprevistosPct > 0) FilaDato("Imprevistos", rd(pr.imprevistos))
                FilaDato("TOTAL", rd(pr.total), negrita = true)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
                Text("Mostrar al cliente el detalle de materiales", Modifier.weight(1f), color = Oscuro, fontSize = 14.sp)
                Switch(checked = pr.mostrarDetalle, onCheckedChange = { set(pr.copy(mostrarDetalle = it)) })
            }

            Spacer(Modifier.height(10.dp))
            BotonGrande("📤 Enviar al cliente", color = Ambar) {
                if (pr.cliente.isBlank()) { Toast.makeText(ctx, "Escribe el nombre del cliente", Toast.LENGTH_SHORT).show(); return@BotonGrande }
                val p2 = if (pr.estado == EstadoPresupuesto.BORRADOR) pr.copy(estado = EstadoPresupuesto.ENVIADO) else pr
                guardar(p2)
                val f = Reportes.presupuesto(ctx, p2)
                compartirArchivo(ctx, f, "application/pdf", "Saludos ${p2.cliente}, le envío el presupuesto: ${rd(p2.total)}.", p2.telefono)
            }
            Spacer(Modifier.height(8.dp))
            BotonSecundario("💾 Guardar") { guardar(); Toast.makeText(ctx, "Guardado", Toast.LENGTH_SHORT).show() }
            Spacer(Modifier.height(8.dp))
            when (pr.estado) {
                EstadoPresupuesto.ACEPTADO -> if (pr.obraId.isNotBlank()) BotonSecundario("🏗️ Ver la obra") { guardar(); reemplazar(P.Obra(pr.obraId)) }
                else -> {
                    BotonGrande("✅ El cliente aceptó → crear obra") { aceptar = true }
                    if (pr.estado != EstadoPresupuesto.RECHAZADO) {
                        TextButton(onClick = { guardar(pr.copy(estado = EstadoPresupuesto.RECHAZADO)) }, modifier = Modifier.fillMaxWidth()) {
                            Text("✖ El cliente no aceptó")
                        }
                    }
                }
            }
            TextButton(onClick = { borrar = true }, modifier = Modifier.fillMaxWidth()) { Text("🗑 Borrar presupuesto", color = Rojo) }
        }
    }

    if (pedir) DialogoPedirCotizacion(pr.lineas) { pedir = false }
    if (cargar) DialogoCargarCotizacion(pr.lineas, onClose = { cargar = false }) { nuevas ->
        guardar(pr.copy(lineas = nuevas)); cargar = false
        Toast.makeText(ctx, "✔ Precios actualizados en el presupuesto y en tu lista", Toast.LENGTH_LONG).show()
    }
    if (aceptar) {
        Confirmar(
            "¡Felicidades! 🎉",
            "Se creará la obra para ${pr.cliente} con el precio de ${rd(pr.total)} como ajuste.",
            "Crear obra", { aceptar = false }
        ) {
            val o = Obra(
                nombre = pr.descripcion.lineSequence().firstOrNull()?.take(40)?.ifBlank { null } ?: "Obra de ${pr.cliente}",
                cliente = pr.cliente, telefonoCliente = pr.telefono, direccion = pr.direccion, precioAjuste = pr.total
            )
            val p2 = pr.copy(estado = EstadoPresupuesto.ACEPTADO, obraId = o.id)
            pr = p2
            Repo.update { d -> d.copy(obras = d.obras + o, presupuestos = d.presupuestos.filter { it.id != p2.id } + p2) }
            aceptar = false
            reemplazar(P.Obra(o.id))
        }
    }
    if (borrar) {
        Confirmar("¿Borrar el presupuesto?", "No se puede deshacer.", "Borrar", { borrar = false }) {
            Repo.update { d -> d.copy(presupuestos = d.presupuestos.filter { it.id != pr.id }) }
            borrar = false
            atras()
        }
    }
}
