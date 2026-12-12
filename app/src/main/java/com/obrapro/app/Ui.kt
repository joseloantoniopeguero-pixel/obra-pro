package com.obrapro.app

import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

val Oscuro = Color(0xFF1F2A37)
val Ambar = Color(0xFFF59E0B)
val Verde = Color(0xFF16A34A)
val Rojo = Color(0xFFDC2626)
val Gris = Color(0xFF6B7280)

@Composable
fun TemaObra(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Oscuro,
            onPrimary = Color.White,
            secondary = Ambar,
            onSecondary = Oscuro,
            background = Color(0xFFF4F5F7),
            surface = Color.White
        ),
        content = content
    )
}

@Composable
fun BotonGrande(texto: String, modifier: Modifier = Modifier, color: Color = Oscuro, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = if (color == Ambar) Oscuro else Color.White)
    ) { Text(texto, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
}

@Composable
fun BotonSecundario(texto: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, Oscuro)
    ) { Text(texto, fontSize = 15.sp, color = Oscuro, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun Tarjeta(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth().padding(vertical = 5.dp).let { if (onClick != null) it.clickable { onClick() } else it },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) { Column(Modifier.padding(14.dp)) { content() } }
}

@Composable
fun Etiqueta(texto: String, color: Color) {
    Text(
        texto, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(color).padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
fun FilaDato(izq: String, der: String, negrita: Boolean = false, colorDer: Color = Oscuro) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(izq, Modifier.weight(1f), fontSize = 15.sp, color = Gris, fontWeight = if (negrita) FontWeight.Bold else FontWeight.Normal)
        Text(der, fontSize = if (negrita) 18.sp else 15.sp, color = colorDer, fontWeight = if (negrita) FontWeight.Bold else FontWeight.SemiBold)
    }
}

/** Campo de texto con botón de micrófono para dictar. */
@Composable
fun CampoTexto(
    label: String,
    valor: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    voz: Boolean = false,
    lineas: Int = 1,
    teclado: KeyboardType = KeyboardType.Text
) {
    val ctx = LocalContext.current
    val lanzador = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val dicho = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!dicho.isNullOrBlank()) {
                val frase = dicho.replaceFirstChar { it.uppercase() }
                onChange(if (valor.isBlank()) frase else "$valor. $frase")
            }
        }
    }
    OutlinedTextField(
        value = valor,
        onValueChange = onChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        minLines = lineas,
        singleLine = lineas == 1,
        keyboardOptions = KeyboardOptions(keyboardType = teclado),
        trailingIcon = if (voz) {
            {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(Ambar).clickable {
                        try { lanzador.launch(intentVoz(label)) } catch (e: Exception) {
                            Toast.makeText(ctx, "Tu teléfono no tiene dictado por voz", Toast.LENGTH_SHORT).show()
                        }
                    },
                    contentAlignment = Alignment.Center
                ) { Text("🎙️", fontSize = 20.sp) }
            }
        } else null
    )
}

@Composable
fun CampoMonto(label: String, valor: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = valor,
        onValueChange = { nuevo -> onChange(nuevo.filter { it.isDigit() || it == '.' || it == ',' }) },
        label = { Text(label) },
        prefix = { Text("RD$ ") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp)
    )
}

@Composable
fun Miniatura(nombre: String, lado: Int = 88, onClick: (() -> Unit)? = null) {
    val bmp by produceState<Bitmap?>(null, nombre) { value = withContext(Dispatchers.IO) { miniatura(nombre) } }
    Box(
        Modifier.size(lado.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFE5E7EB))
            .let { if (onClick != null) it.clickable { onClick() } else it }
    ) {
        bmp?.let { Image(it.asImageBitmap(), null, Modifier.size(lado.dp), contentScale = ContentScale.Crop) }
    }
}

@Composable
fun FilaFotos(fotos: List<String>, lado: Int = 88) {
    if (fotos.isEmpty()) return
    var grande by remember { mutableStateOf<String?>(null) }
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        fotos.forEach { Miniatura(it, lado) { grande = it } }
    }
    grande?.let { FotoGrande(it) { grande = null } }
}

@Composable
fun FotoGrande(nombre: String, onClose: () -> Unit) {
    val bmp by produceState<Bitmap?>(null, nombre) { value = withContext(Dispatchers.IO) { miniatura(nombre, 1200) } }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } },
        text = { bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.Fit) } }
    )
}

/** Editor de fotos: tomar con la cámara o elegir de la galería. */
@Composable
fun EditorFotos(fotos: List<String>, onChange: (List<String>) -> Unit) {
    val ctx = LocalContext.current
    var pendiente by remember { mutableStateOf<File?>(null) }
    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = pendiente
        if (ok && f != null) {
            val nombre = guardarFotoReducida(ctx, Uri.fromFile(f))
            f.delete()
            if (nombre != null) onChange(fotos + nombre)
        }
        pendiente = null
    }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(6)) { uris ->
        val nuevos = uris.mapNotNull { guardarFotoReducida(ctx, it) }
        if (nuevos.isNotEmpty()) onChange(fotos + nuevos)
    }
    Column(Modifier.padding(vertical = 6.dp)) {
        Text("Fotos (${fotos.size})", fontWeight = FontWeight.SemiBold, color = Oscuro)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            fotos.forEach { nombre ->
                Box {
                    Miniatura(nombre)
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(3.dp).size(26.dp).clip(CircleShape).background(Color(0xCC000000))
                            .clickable { onChange(fotos - nombre) },
                        contentAlignment = Alignment.Center
                    ) { Text("✕", color = Color.White, fontSize = 13.sp) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotonSecundario("📷 Tomar foto", Modifier.weight(1f)) {
                val tmp = File(ctx.cacheDir, "cam_${System.currentTimeMillis()}.jpg")
                pendiente = tmp
                try { camara.launch(uriDe(ctx, tmp)) } catch (e: Exception) {
                    Toast.makeText(ctx, "No se pudo abrir la cámara", Toast.LENGTH_SHORT).show()
                }
            }
            BotonSecundario("🖼️ Galería", Modifier.weight(1f)) {
                galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
    }
}

/** El cliente firma con el dedo. Devuelve el nombre del archivo de la firma y el nombre de quien firma. */
@Composable
fun DialogoFirma(clienteInicial: String, onCancel: () -> Unit, onFirmado: (String, String) -> Unit) {
    var trazos by remember { mutableStateOf(listOf<List<Offset>>()) }
    var tam by remember { mutableStateOf(IntSize(1, 1)) }
    var nombre by remember { mutableStateOf(clienteInicial) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Firma del cliente") },
        text = {
            Column {
                Text("El cliente firma aquí con el dedo para aprobar el extra.", fontSize = 14.sp, color = Gris)
                Spacer(Modifier.height(8.dp))
                Canvas(
                    Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF3F4F6))
                        .onSizeChanged { tam = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { p -> trazos = trazos + listOf(listOf(p)) },
                                onDrag = { change, _ ->
                                    change.consume()
                                    if (trazos.isNotEmpty()) trazos = trazos.dropLast(1) + listOf(trazos.last() + change.position)
                                }
                            )
                        }
                ) {
                    trazos.forEach { t ->
                        if (t.size > 1) {
                            val path = Path().apply { moveTo(t[0].x, t[0].y); t.drop(1).forEach { lineTo(it.x, it.y) } }
                            drawPath(path, Oscuro, style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }
                }
                CampoTexto("Nombre de quien firma", nombre, { nombre = it })
            }
        },
        confirmButton = {
            TextButton(enabled = trazos.isNotEmpty(), onClick = {
                val archivo = guardarFirma(trazos, tam)
                if (archivo != null) onFirmado(archivo, nombre)
            }) { Text("Aprobar con firma") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { trazos = emptyList() }) { Text("Borrar") }
                TextButton(onClick = onCancel) { Text("Cancelar") }
            }
        }
    )
}

private fun guardarFirma(trazos: List<List<Offset>>, tam: IntSize): String? = try {
    val w = tam.width.coerceAtLeast(1)
    val h = tam.height.coerceAtLeast(1)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    c.drawColor(android.graphics.Color.WHITE)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(31, 42, 55); strokeWidth = 5f
        style = android.graphics.Paint.Style.STROKE; strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
    }
    trazos.forEach { t ->
        val path = android.graphics.Path()
        t.forEachIndexed { i, o -> if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
        c.drawPath(path, p)
    }
    val f = File(dirFotos(), "firma_${System.currentTimeMillis()}.png")
    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    f.name
} catch (e: Exception) { null }

@Composable
fun Confirmar(titulo: String, texto: String, si: String = "Sí", onNo: () -> Unit, onSi: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = { TextButton(onClick = onSi) { Text(si) } },
        dismissButton = { TextButton(onClick = onNo) { Text("Cancelar") } }
    )
}

@Composable
fun Vacio(texto: String) {
    Text(texto, color = Gris, fontSize = 15.sp, modifier = Modifier.fillMaxWidth().padding(24.dp))
}

@Composable
fun Titulo(texto: String) {
    Text(texto, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Oscuro, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
}

@Composable
fun Separador() = Spacer(Modifier.height(10.dp).width(1.dp))
