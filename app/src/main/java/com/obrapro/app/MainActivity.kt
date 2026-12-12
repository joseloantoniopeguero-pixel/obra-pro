package com.obrapro.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Pantallas de la app. */
sealed class P {
    data object Inicio : P()
    data class Obra(val id: String) : P()
    data class EditarObra(val id: String?) : P()
    data class NuevoExtra(val obraId: String) : P()
    data class VerExtra(val id: String) : P()
    data class NuevoDiario(val obraId: String) : P()
    data class EditarTrabajador(val id: String?) : P()
    data class EditarPresupuesto(val id: String?) : P()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Repo.init(this)
        setContent { TemaObra { App() } }
    }
}

@Composable
fun App() {
    val pila = remember { mutableStateListOf<P>(P.Inicio) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val ir: (P) -> Unit = { pila.add(it) }
    val atras: () -> Unit = { if (pila.size > 1) pila.removeAt(pila.lastIndex) }
    val reemplazar: (P) -> Unit = { p -> if (pila.size > 1) pila.removeAt(pila.lastIndex); pila.add(p) }
    BackHandler(enabled = pila.size > 1) { atras() }

    Column(Modifier.fillMaxSize().background(Color(0xFFF4F5F7)).systemBarsPadding().imePadding()) {
        when (val p = pila.last()) {
            P.Inicio -> {
                Box(Modifier.weight(1f)) {
                    when (tab) {
                        0 -> PantallaObras(ir)
                        1 -> PantallaPresupuestos(ir)
                        2 -> PantallaPrecios()
                        3 -> PantallaCuadrilla(ir)
                        else -> PantallaAjustes()
                    }
                }
                NavigationBar(containerColor = Color.White) {
                    listOf("🏗️" to "Obras", "🧾" to "Presup.", "📦" to "Precios", "👷" to "Cuadrilla", "⚙️" to "Ajustes").forEachIndexed { i, (ic, label) ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Text(ic, fontSize = 22.sp) },
                            label = { Text(label, fontSize = 11.sp, maxLines = 1, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal) }
                        )
                    }
                }
            }
            is P.Obra -> PantallaObra(p.id, ir, atras)
            is P.EditarObra -> PantallaEditarObra(p.id, atras, reemplazar)
            is P.NuevoExtra -> PantallaNuevoExtra(p.obraId, atras, reemplazar)
            is P.VerExtra -> PantallaVerExtra(p.id, atras)
            is P.NuevoDiario -> PantallaNuevoDiario(p.obraId, atras)
            is P.EditarTrabajador -> PantallaEditarTrabajador(p.id, atras)
            is P.EditarPresupuesto -> PantallaEditarPresupuesto(p.id, atras, reemplazar)
        }
    }
}

/** Barra superior con botón de volver. */
@Composable
fun Barra(titulo: String, subtitulo: String = "", onBack: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().background(Oscuro).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable { onBack() },
                contentAlignment = Alignment.Center
            ) { Text("←", color = Color.White, fontSize = 24.sp) }
        } else Box(Modifier.size(8.dp))
        Column(Modifier.weight(1f).padding(start = 6.dp)) {
            Text(titulo, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitulo.isNotBlank()) Text(subtitulo, color = Color(0xFFD1D5DB), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    Box(Modifier.fillMaxWidth().height(3.dp).background(Ambar))
}
