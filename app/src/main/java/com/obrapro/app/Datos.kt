package com.obrapro.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.GsonBuilder
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

// Todos los campos tienen valor por defecto para que Gson pueda leer datos de versiones anteriores.

data class Perfil(
    val nombre: String = "",
    val telefono: String = "",
    val negocio: String = ""
)

data class Obra(
    val id: String = nuevoId(),
    val nombre: String = "",
    val cliente: String = "",
    val telefonoCliente: String = "",
    val direccion: String = "",
    val precioAjuste: Double = 0.0,
    val creada: Long = System.currentTimeMillis(),
    val activa: Boolean = true
)

data class Trabajador(
    val id: String = nuevoId(),
    val nombre: String = "",
    val telefono: String = "",
    val oficio: String = "Ayudante",
    val pagoDia: Double = 0.0,
    val activo: Boolean = true
)

/** tipo: "D" día completo, "M" medio día. Sin registro = no vino. */
data class Asistencia(
    val id: String = nuevoId(),
    val obraId: String = "",
    val fecha: String = "",
    val trabajadorId: String = "",
    val tipo: String = "D"
)

/** Vale = adelanto de dinero a un trabajador, se descuenta el sábado. */
data class Vale(
    val id: String = nuevoId(),
    val trabajadorId: String = "",
    val fecha: String = "",
    val monto: Double = 0.0,
    val nota: String = "",
    val descontado: Boolean = false
)

data class Pago(
    val id: String = nuevoId(),
    val trabajadorId: String = "",
    val desde: String = "",
    val hasta: String = "",
    val dias: Double = 0.0,
    val bruto: Double = 0.0,
    val vales: Double = 0.0,
    val neto: Double = 0.0,
    val fechaPago: Long = System.currentTimeMillis()
)

object EstadoExtra {
    const val PENDIENTE = "pendiente"
    const val APROBADO = "aprobado"
    const val RECHAZADO = "rechazado"
}

data class Extra(
    val id: String = nuevoId(),
    val obraId: String = "",
    val numero: Int = 0,
    val fecha: Long = System.currentTimeMillis(),
    val descripcion: String = "",
    val material: Double = 0.0,
    val manoObra: Double = 0.0,
    val fotos: List<String> = emptyList(),
    val estado: String = EstadoExtra.PENDIENTE,
    val firma: String? = null,
    val aprobadoPor: String = "",
    val formaAprobacion: String = "",
    val fechaAprobado: Long = 0L,
    val cobrado: Boolean = false
) {
    val total: Double get() = material + manoObra
}

data class Bitacora(
    val id: String = nuevoId(),
    val obraId: String = "",
    val fecha: Long = System.currentTimeMillis(),
    val nota: String = "",
    val faltantes: String = "",
    val avance: Int = 0,
    val fotos: List<String> = emptyList()
)

/** Abono = dinero que el cliente le entrega al maestro. */
data class Abono(
    val id: String = nuevoId(),
    val obraId: String = "",
    val fecha: Long = System.currentTimeMillis(),
    val monto: Double = 0.0,
    val nota: String = ""
)

data class Datos(
    val perfil: Perfil = Perfil(),
    val obras: List<Obra> = emptyList(),
    val trabajadores: List<Trabajador> = emptyList(),
    val asistencias: List<Asistencia> = emptyList(),
    val vales: List<Vale> = emptyList(),
    val pagos: List<Pago> = emptyList(),
    val extras: List<Extra> = emptyList(),
    val bitacoras: List<Bitacora> = emptyList(),
    val abonos: List<Abono> = emptyList()
) {
    fun extrasDe(obraId: String) = extras.filter { it.obraId == obraId }.sortedByDescending { it.fecha }
    fun bitacoraDe(obraId: String) = bitacoras.filter { it.obraId == obraId }.sortedByDescending { it.fecha }
    fun abonosDe(obraId: String) = abonos.filter { it.obraId == obraId }.sortedByDescending { it.fecha }
    fun extrasAprobados(obraId: String) = extras.filter { it.obraId == obraId && it.estado == EstadoExtra.APROBADO }.sumOf { it.total }
    fun totalObra(o: Obra) = o.precioAjuste + extrasAprobados(o.id)
    fun cobrado(obraId: String) = abonos.filter { it.obraId == obraId }.sumOf { it.monto }
    fun pendiente(o: Obra) = totalObra(o) - cobrado(o.id)
    fun avance(obraId: String) = bitacoraDe(obraId).firstOrNull()?.avance ?: 0
    fun trabajador(id: String) = trabajadores.firstOrNull { it.id == id }
}

fun nuevoId(): String = UUID.randomUUID().toString().take(12)

/** Guarda todo en un archivo JSON dentro de la app. Simple y funciona sin internet. */
object Repo {
    private val gson = GsonBuilder().serializeNulls().create()
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var file: File
    lateinit var filesDir: File
        private set

    var datos by mutableStateOf(Datos())
        private set

    fun init(ctx: Context) {
        filesDir = ctx.filesDir
        file = File(ctx.filesDir, "datos.json")
        if (file.exists()) {
            datos = try {
                gson.fromJson(file.readText(), Datos::class.java) ?: Datos()
            } catch (e: Exception) {
                // Si el archivo se dañó, se guarda una copia y se empieza vacío.
                file.copyTo(File(ctx.filesDir, "datos_danado_${System.currentTimeMillis()}.json"), overwrite = true)
                Datos()
            }
        }
    }

    fun update(block: (Datos) -> Datos) {
        datos = block(datos)
        val json = gson.toJson(datos)
        io.execute {
            val tmp = File(file.parentFile, "datos.tmp")
            tmp.writeText(json)
            tmp.renameTo(file)
        }
    }

    fun toJson(): String = gson.toJson(datos)

    fun replaceAll(json: String): Boolean = try {
        val d = gson.fromJson(json, Datos::class.java) ?: throw IllegalArgumentException()
        update { d }
        true
    } catch (e: Exception) {
        false
    }
}
