package com.example.msp_app.feature.garantias.ui

import com.example.msp_app.feature.garantias.domain.model.BandaDelServidor
import com.example.msp_app.feature.garantias.domain.model.TonoDeGarantia

/** El color de la banda. [POR_ENVIAR] y [ATENCION] de una rechazada sólo los conoce el teléfono. */
enum class TonoDeLaBanda { EN_CURSO, TE_TOCA, LISTA, ATENCION, POR_ENVIAR }

/**
 * La banda de garantía ya redactada, lista para que `:app` la pase a
 * `:feature:pagos`, que sólo la pinta.
 *
 * [titulo] y [subtitulo] son los del detalle de venta. [estadoCorto] es lo que
 * sigue al nombre del artículo en el detalle de cliente ("en la oficina", "por
 * enviar"). [referencia] es lo que abre el detalle de la garantía. [ventaFolio]
 * es `null` en una garantía que todavía no tiene venta; [articulo] es el nombre
 * del primer artículo de la venta según el servidor, si se sabe.
 */
data class BandaParaPintar(
    val titulo: String,
    val subtitulo: String,
    val tono: TonoDeLaBanda,
    val paso: Int,
    val pasosTotal: Int,
    val referencia: String,
    val ventaFolio: String?,
    val estadoCorto: String,
    val articulo: String? = null
)

/** La banda del detalle de venta, o `null` si la venta no tiene garantía. */
fun EntradaDeGarantiaDeVenta.banda(ventaFolio: String): BandaParaPintar? = when (this) {
    EntradaDeGarantiaDeVenta.Abrir -> null
    is EntradaDeGarantiaDeVenta.Ver -> when (estado) {
        EstadoDeLaGarantia.POR_ENVIAR -> BandasDeGarantia.porEnviar(referencia, ventaFolio)
        EstadoDeLaGarantia.RECHAZADA -> BandasDeGarantia.rechazada(referencia, ventaFolio)
        EstadoDeLaGarantia.ABIERTA -> BandasDeGarantia.delServidor(banda, referencia, ventaFolio)
    }
}

/**
 * Cómo se redacta cada banda. El estado, el paso, la etiqueta, el color y lo
 * que le toca al cobrador **los decide el servidor**; aquí sólo se les pone
 * "Garantía" delante con la concordancia del español y el "paso N de 5".
 */
object BandasDeGarantia {

    const val NADA_POR_AHORA: String = "No te toca nada por ahora"
    const val SE_MANDA_SOLA: String = "Se manda sola al tener señal"

    fun porEnviar(referencia: String, ventaFolio: String?, articulo: String? = null) =
        BandaParaPintar(
            titulo = "Garantía por enviar",
            subtitulo = SE_MANDA_SOLA,
            tono = TonoDeLaBanda.POR_ENVIAR,
            paso = 1,
            pasosTotal = PASOS,
            referencia = referencia,
            ventaFolio = ventaFolio,
            estadoCorto = "por enviar",
            articulo = articulo
        )

    fun rechazada(referencia: String, ventaFolio: String?) = BandaParaPintar(
        titulo = "Garantía por revisar",
        subtitulo = "No se pudo registrar · ábrela para ver",
        tono = TonoDeLaBanda.ATENCION,
        paso = 0,
        pasosTotal = 0,
        referencia = referencia,
        ventaFolio = ventaFolio,
        estadoCorto = "por revisar"
    )

    /**
     * La banda que mandó el servidor. Sin ella (un API anterior, o una
     * garantía de este teléfono que no salió en la última lectura) se dice
     * sólo que está abierta: no se inventa un paso.
     */
    fun delServidor(
        banda: BandaDelServidor?,
        referencia: String,
        ventaFolio: String?,
        articulo: String? = null
    ): BandaParaPintar {
        if (banda == null) {
            return BandaParaPintar(
                titulo = "Garantía abierta",
                subtitulo = "Ábrela para ver cómo va",
                tono = TonoDeLaBanda.EN_CURSO,
                paso = 0,
                pasosTotal = 0,
                referencia = referencia,
                ventaFolio = ventaFolio,
                estadoCorto = "con garantía abierta",
                articulo = articulo
            )
        }
        val pasoValido = banda.pasosTotal > 0 && banda.paso in 1..banda.pasosTotal
        val queToca = banda.teToca.ifBlank { NADA_POR_AHORA }
        return BandaParaPintar(
            titulo = tituloDe(banda.etiqueta),
            subtitulo = if (pasoValido) "$queToca · paso ${banda.paso} de ${banda.pasosTotal}" else queToca,
            tono = when (banda.tono) {
                TonoDeGarantia.EN_CURSO -> TonoDeLaBanda.EN_CURSO
                TonoDeGarantia.TE_TOCA -> TonoDeLaBanda.TE_TOCA
                TonoDeGarantia.LISTA -> TonoDeLaBanda.LISTA
                TonoDeGarantia.ATENCION -> TonoDeLaBanda.ATENCION
            },
            paso = if (pasoValido) banda.paso else 0,
            pasosTotal = if (pasoValido) banda.pasosTotal else 0,
            referencia = referencia,
            ventaFolio = ventaFolio,
            estadoCorto = estadoCortoDe(banda),
            articulo = articulo
        )
    }

    /**
     * "Garantía" delante del paso, concordando: "Abierto" → "Garantía abierta",
     * "En la oficina" → "Garantía en la oficina". "Listo para entregar" ya se
     * entiende solo. Una etiqueta nueva del servidor sale como "Garantía · …".
     */
    internal fun tituloDe(etiqueta: String): String {
        val limpia = etiqueta.trim()
        val minuscula = limpia.replaceFirstChar { it.lowercase() }
        return when {
            limpia.equals("Abierto", ignoreCase = true) -> "Garantía abierta"
            limpia.equals("Recolectado", ignoreCase = true) -> "Garantía recolectada"
            limpia.equals("Entregado", ignoreCase = true) -> "Garantía entregada"
            limpia.startsWith("Listo", ignoreCase = true) -> limpia
            minuscula.startsWith("en ") -> "Garantía $minuscula"
            else -> "Garantía · $limpia"
        }
    }

    /**
     * Lo que sigue al nombre del artículo en el detalle de cliente ("Ropero en
     * la oficina"). Va por el grupo del servidor y no por la etiqueta para no
     * concordar con un artículo cuyo género no se sabe.
     */
    private fun estadoCortoDe(banda: BandaDelServidor): String = when (banda.estado) {
        "por_recolectar" -> "por recolectar"
        "en_oficina" -> "en la oficina"
        "por_entregar" -> "por entregar"
        "terminado" -> "ya se entregó"
        else -> banda.etiqueta.trim().replaceFirstChar { it.lowercase() }
    }

    private const val PASOS = 5
}
