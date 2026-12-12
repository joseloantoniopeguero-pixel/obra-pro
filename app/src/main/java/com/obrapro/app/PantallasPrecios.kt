package com.obrapro.app

import android.widget.Toast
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import kotlin.math.abs

const val DIAS_PRECIO_VIEJO = 30

fun textoAntiguedad(m: Material): String {
    val d = m.diasSinActualizar ?: return "Sin precio"
    return when (d) {
        0 -> "Hoy"
        1 -> "Ayer"
        else -> "Hace $d días"
    }
}

/** Guarda un precio nuevo de un material en una ferretería. */
fun registrarPrecio(materialId: String, ferreteria: String, precio: Double) {
    if (precio <= 0) return
    Repo.update { d ->
        val ferr = ferreteria.trim().ifBlank { "Sin ferretería" }
        val nuevasFerr = if (ferr != "Sin ferretería" && d.ferreterias.none { it.nombre.equals(ferr, true) })
            d.ferreterias + Ferreteria(nombre = ferr) else d.ferreterias
        d.copy(
            ferreterias = nuevasFerr,
            materiales = d.materiales.map { m ->
                if (m.id == materialId) m.copy(precios = m.precios + PrecioMat(ferr, precio)) else m
            }
        )
    }
}

// ------------------------------------------------------------------ lista de precios

@Composable
fun PantallaPrecios() {
    val ctx = LocalContext.current
    val d = Repo.datos
    var buscar by remember { mutableStateOf("") }
    var editar by remember { mutableStateOf<Material?>(null) }
    var nuevo by remember { mutableStateOf(false) }
    var ferreteriaEdit by remember { mutableStateOf<Ferreteria?>(null) }
    val lista = d.materiales.filter { buscar.isBlank() || it.nombre.contains(buscar.trim(), true) }
        .sortedWith(compareBy({ Catalogo.categorias.indexOf(it.categoria).let { i -> if (i < 0) 99 else i } }, { it.nombre }))
    val viejos = d.materiales.count { (it.diasSinActualizar ?: -1) > DIAS_PRECIO_VIEJO }
    val sinPrecio = d.materiales.count { it.actual == null }

    Column(Modifier.fillMaxSize()) {
        Barra("Mis precios", "Materiales y ferreterías")
        LazyColumn(contentPadding = PaddingValues(16.dp)) {
            item {
                if (viejos > 0) {
                    Tarjeta {
                        Text("⚠ $viejos precio${if (viejos > 1) "s" else ""} con más de $DIAS_PRECIO_VIEJO días", fontWeight = FontWeight.Bold, color = Rojo)
                        Text("Confírmalos antes de dar un presupuesto.", fontSize = 13.sp, color = Oscuro)
                    }
                }
                if (sinPrecio > 0) Text("$sinPrecio materiales sin precio todavía. Tócalos para poner el tuyo.", color = Gris, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp))
                CampoTexto("🔍 Buscar material", buscar, { buscar = it })
            }
            var categoriaAnterior = ""
            lista.forEach { m ->
                if (m.categoria != categoriaAnterior) {
                    val cat = m.categoria
                    item(key = "cat_$cat") { Titulo(cat) }
                    categoriaAnterior = cat
                }
                item(key = m.id) { FilaMaterial(m) { editar = m } }
            }
            item {
                Spacer(Modifier.height(8.dp))
                BotonSecundario("+ Agregar material") { nuevo = true }
                Titulo("🏪 Mis ferreterías")
                if (d.ferreterias.isEmpty()) Vacio("Se agregan solas cuando pones un precio con el nombre de la ferretería.")
                d.ferreterias.sortedBy { it.nombre }.forEach { f ->
                    Tarjeta(onClick = { ferreteriaEdit = f }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(f.nombre, fontWeight = FontWeight.Bold, color = Oscuro)
                                Text(f.telefono.ifBlank { "Sin teléfono (tócala para agregarlo)" }, color = Gris, fontSize = 13.sp)
                            }
                            val n = d.materiales.count { m -> m.porFerreteria.any { it.ferreteria == f.nombre } }
                            Text("$n precios", color = Gris, fontSize = 13.sp)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                BotonSecundario("+ Agregar ferretería") { ferreteriaEdit = Ferreteria() }
            }
        }
    }

    editar?.let { m -> DialogoPrecio(m) { editar = null } }
    if (nuevo) DialogoNuevoMaterial { nuevo = false }
    ferreteriaEdit?.let { f ->
        var nombre by remember(f.id) { mutableStateOf(f.nombre) }
        var tel by remember(f.id) { mutableStateOf(f.telefono) }
        AlertDialog(
            onDismissRequest = { ferreteriaEdit = null },
            title = { Text(if (f.nombre.isBlank()) "Nueva ferretería" else f.nombre) },
            text = {
                Column {
                    CampoTexto("Nombre", nombre, { nombre = it })
                    CampoTexto("Teléfono / WhatsApp", tel, { tel = it }, teclado = KeyboardType.Phone)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (nombre.isNotBlank()) Repo.update { dd ->
                        val viejo = f.nombre
                        val nf = f.copy(nombre = nombre.trim(), telefono = tel.trim())
                        dd.copy(
                            ferreterias = dd.ferreterias.filter { it.id != f.id } + nf,
                            // Si cambió el nombre, se renombra en los precios guardados.
                            materiales = if (viejo.isNotBlank() && viejo != nf.nombre) dd.materiales.map { m ->
                                m.copy(precios = m.precios.map { if (it.ferreteria == viejo) it.copy(ferreteria = nf.nombre) else it })
                            } else dd.materiales
                        )
                    }
                    ferreteriaEdit = null
                }) { Text("Guardar") }
            },
            dismissButton = {
                Row {
                    if (f.nombre.isNotBlank()) TextButton(onClick = {
                        Repo.update { dd -> dd.copy(ferreterias = dd.ferreterias.filter { it.id != f.id }) }
                        ferreteriaEdit = null
                        Toast.makeText(ctx, "Ferretería quitada (sus precios se conservan)", Toast.LENGTH_SHORT).show()
                    }) { Text("Quitar", color = Rojo) }
                    TextButton(onClick = { ferreteriaEdit = null }) { Text("Cancelar") }
                }
            }
        )
    }
}

@Composable
fun FilaMaterial(m: Material, onClick: () -> Unit) {
    val a = m.actual
    val viejo = (m.diasSinActualizar ?: 0) > DIAS_PRECIO_VIEJO
    Tarjeta(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(m.nombre, fontWeight = FontWeight.SemiBold, color = Oscuro, fontSize = 15.sp)
                Text(
                    if (a == null) "por ${m.unidad}" else "por ${m.unidad} · ${a.ferreteria} · ${textoAntiguedad(m)}",
                    color = if (viejo) Rojo else Gris, fontSize = 12.sp
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(a?.let { rd(it.precio) } ?: "—", fontWeight = FontWeight.Bold, color = Oscuro)
                m.cambio?.takeIf { abs(it) >= 0.5 }?.let { c ->
                    Text(
                        (if (c > 0) "▲ " else "▼ ") + "%.1f %%".format(abs(c)),
                        color = if (c > 0) Rojo else Verde, fontSize = 12.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun SelectorFerreteria(valor: String, onChange: (String) -> Unit) {
    val nombres = Repo.datos.ferreterias.map { it.nombre }.sorted()
    CampoTexto("Ferretería", valor, onChange)
    if (nombres.isNotEmpty()) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            nombres.forEach { n ->
                val sel = n == valor
                Text(
                    n, fontSize = 13.sp, color = if (sel) Color.White else Oscuro,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (sel) Oscuro else Color(0xFFE5E7EB))
                        .clickable { onChange(n) }.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
fun DialogoPrecio(m: Material, onClose: () -> Unit) {
    var precio by remember { mutableStateOf("") }
    var ferr by remember { mutableStateOf(m.actual?.ferreteria?.takeIf { it != "Sin ferretería" } ?: "") }
    var borrar by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("${m.nombre} (${m.unidad})") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                m.porFerreteria.takeIf { it.isNotEmpty() }?.let { lista ->
                    Text("Último precio por ferretería", fontWeight = FontWeight.SemiBold, color = Oscuro)
                    lista.forEachIndexed { i, p ->
                        FilaDato(
                            (if (i == 0 && lista.size > 1) "⭐ " else "") + "${p.ferreteria} · ${fechaCorta(p.fecha)}",
                            rd(p.precio)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                CampoMonto("Precio nuevo", precio, { precio = it })
                SelectorFerreteria(ferr) { ferr = it }
                if (m.precios.size > 1) {
                    Spacer(Modifier.height(10.dp))
                    Text("Historial", fontWeight = FontWeight.SemiBold, color = Oscuro)
                    m.precios.sortedByDescending { it.fecha }.take(8).forEach {
                        Text("${fechaCorta(it.fecha)} · ${it.ferreteria}: ${rd(it.precio)}", color = Gris, fontSize = 13.sp)
                    }
                }
                TextButton(onClick = { borrar = true }) { Text("🗑 Quitar este material de la lista", color = Rojo) }
            }
        },
        confirmButton = {
            TextButton(onClick = { registrarPrecio(m.id, ferr, parseMonto(precio)); onClose() }) { Text("Guardar precio") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cerrar") } }
    )
    if (borrar) {
        Confirmar("¿Quitar ${m.nombre}?", "Los presupuestos ya hechos no cambian.", "Quitar", { borrar = false }) {
            Repo.update { d -> d.copy(materiales = d.materiales.filter { it.id != m.id }) }
            borrar = false
            onClose()
        }
    }
}

@Composable
fun DialogoNuevoMaterial(onClose: () -> Unit) {
    var nombre by remember { mutableStateOf("") }
    var unidad by remember { mutableStateOf("unidad") }
    var cat by remember { mutableStateOf("Otros") }
    val unidades = listOf("unidad", "funda", "m³", "m²", "metro", "pie", "libra", "quintal", "galón", "cubeta", "plancha", "tubo", "rollo", "caja")
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Nuevo material") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                CampoTexto("Nombre (ej. Varilla 1/4\")", nombre, { nombre = it }, voz = true)
                Text("Se vende por:", fontWeight = FontWeight.SemiBold, color = Oscuro)
                Chips(unidades, unidad) { unidad = it }
                Text("Categoría:", fontWeight = FontWeight.SemiBold, color = Oscuro, modifier = Modifier.padding(top = 6.dp))
                Chips(Catalogo.categorias, cat) { cat = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (nombre.isNotBlank()) Repo.update { d -> d.copy(materiales = d.materiales + Material(nombre = nombre.trim(), unidad = unidad, categoria = cat)) }
                onClose()
            }) { Text("Agregar") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
    )
}

@Composable
fun Chips(opciones: List<String>, sel: String, onSel: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        opciones.forEach { o ->
            val s = o == sel
            Text(
                o, fontSize = 13.sp, color = if (s) Color.White else Oscuro,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (s) Oscuro else Color(0xFFE5E7EB))
                    .clickable { onSel(o) }.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

// ------------------------------------------------------------------ líneas de materiales (presupuestos y extras)

/** Editor de una lista de materiales con cantidades y precios. */
@Composable
fun EditorLineas(lineas: List<LineaMat>, onChange: (List<LineaMat>) -> Unit) {
    var agregar by remember { mutableStateOf(false) }
    Column {
        lineas.forEachIndexed { i, l ->
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(l.nombre, fontWeight = FontWeight.SemiBold, color = Oscuro, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onChange(lineas.filterIndexed { k, _ -> k != i }) }) { Text("✕", color = Rojo) }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampoNumero("Cantidad (${l.unidad})", l.cantidad, Modifier.weight(1f)) { v ->
                        onChange(lineas.mapIndexed { k, x -> if (k == i) x.copy(cantidad = v) else x })
                    }
                    CampoNumero("Precio RD$", l.precio, Modifier.weight(1f)) { v ->
                        onChange(lineas.mapIndexed { k, x -> if (k == i) x.copy(precio = v) else x })
                    }
                }
                Text("Subtotal: ${rd(l.subtotal)}", color = Gris, fontSize = 13.sp)
                val m = Repo.datos.material(l.materialId)
                if (m != null && (m.diasSinActualizar ?: 0) > DIAS_PRECIO_VIEJO) {
                    Text("⚠ Precio de hace ${m.diasSinActualizar} días: confírmalo", color = Rojo, fontSize = 12.sp)
                }
                if (m?.actual == null && l.precio == 0.0) Text("⚠ Sin precio: escríbelo aquí o en 📦 Precios", color = Rojo, fontSize = 12.sp)
            }
        }
        BotonSecundario("+ Añadir material") { agregar = true }
        if (lineas.isNotEmpty()) Tarjeta { FilaDato("Total materiales", rd(lineas.sumOf { it.subtotal }), negrita = true) }
    }
    if (agregar) {
        SelectorMaterial(onClose = { agregar = false }) { m ->
            onChange(lineas + LineaMat(m.id, m.nombre, m.unidad, 1.0, m.actual?.precio ?: 0.0))
            agregar = false
        }
    }
}

@Composable
fun CampoNumero(label: String, valor: Double, modifier: Modifier = Modifier, onChange: (Double) -> Unit) {
    var texto by remember(valor) { mutableStateOf(if (valor == 0.0) "" else fmtCant(valor)) }
    OutlinedTextField(
        value = texto,
        onValueChange = { t ->
            texto = t.filter { it.isDigit() || it == '.' || it == ',' }
            onChange(parseMonto(texto))
        },
        label = { Text(label, fontSize = 12.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}

@Composable
fun SelectorMaterial(onClose: () -> Unit, onElegir: (Material) -> Unit) {
    var buscar by remember { mutableStateOf("") }
    val lista = Repo.datos.materiales.filter { buscar.isBlank() || it.nombre.contains(buscar.trim(), true) }.sortedBy { it.nombre }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Elegir material") },
        text = {
            Column {
                CampoTexto("🔍 Buscar", buscar, { buscar = it }, voz = true)
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(lista, key = { it.id }) { m ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onElegir(m) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(m.nombre, color = Oscuro, fontWeight = FontWeight.SemiBold)
                                Text("por ${m.unidad}", color = Gris, fontSize = 12.sp)
                            }
                            Text(m.actual?.let { rd(it.precio) } ?: "sin precio", color = if (m.actual == null) Rojo else Oscuro, fontSize = 13.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onClose) { Text("Cerrar") } }
    )
}

// ------------------------------------------------------------------ pedir precios a la ferretería

fun textoCotizacion(lineas: List<LineaMat>): String {
    val p = Repo.datos.perfil
    val sb = StringBuilder("Buenas")
    if (p.nombre.isNotBlank()) sb.append(", le habla ${p.nombre}")
    sb.append(". ¿Me puede cotizar estos materiales?\n\n")
    lineas.forEach { sb.append("• ${fmtCant(it.cantidad)} ${it.unidad} — ${it.nombre}\n") }
    sb.append("\nGracias.")
    return sb.toString()
}

/** Elegir ferretería y mandarle la lista por WhatsApp. */
@Composable
fun DialogoPedirCotizacion(lineas: List<LineaMat>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val ferrs = Repo.datos.ferreterias.sortedBy { it.nombre }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("¿A qué ferretería?") },
        text = {
            Column {
                Text("Se le enviará la lista de materiales por WhatsApp.", color = Gris, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                ferrs.forEach { f ->
                    Text(
                        "🏪 ${f.nombre}" + if (f.telefono.isBlank()) "  (sin teléfono)" else "",
                        fontSize = 16.sp, color = Oscuro,
                        modifier = Modifier.fillMaxWidth().clickable {
                            compartirTexto(ctx, textoCotizacion(lineas), f.telefono); onClose()
                        }.padding(vertical = 12.dp)
                    )
                }
                Text(
                    "📤 Elegir contacto en WhatsApp…", fontSize = 16.sp, color = Oscuro, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth().clickable { compartirTexto(ctx, textoCotizacion(lineas)); onClose() }.padding(vertical = 12.dp)
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
    )
}

/** Pantalla rápida para meter los precios que respondió la ferretería. Actualiza la lista de precios y las líneas. */
@Composable
fun DialogoCargarCotizacion(lineas: List<LineaMat>, onClose: () -> Unit, onListo: (List<LineaMat>) -> Unit) {
    var ferr by remember { mutableStateOf("") }
    val precios = remember { mutableStateMapOf<Int, String>() }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Precios de la ferretería") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SelectorFerreteria(ferr) { ferr = it }
                Spacer(Modifier.height(8.dp))
                Text("Escribe el precio por unidad de cada material. Deja en blanco el que no tengan.", color = Gris, fontSize = 13.sp)
                lineas.forEachIndexed { i, l ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${l.nombre}\n(${l.unidad})", Modifier.weight(1f), fontSize = 14.sp, color = Oscuro)
                        OutlinedTextField(
                            value = precios[i] ?: "",
                            onValueChange = { t -> precios[i] = t.filter { it.isDigit() || it == '.' || it == ',' } },
                            singleLine = true,
                            placeholder = { Text(if (l.precio > 0) fmtCant(l.precio) else "RD$") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.width(120.dp).padding(vertical = 3.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val nuevas = lineas.mapIndexed { i, l ->
                    val v = parseMonto(precios[i] ?: "")
                    if (v > 0) {
                        if (l.materialId.isNotBlank()) registrarPrecio(l.materialId, ferr, v)
                        l.copy(precio = v)
                    } else l
                }
                onListo(nuevas)
            }) { Text("Guardar precios") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
    )
}
