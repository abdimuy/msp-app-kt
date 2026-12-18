package com.example.msp_app.feature.garantias.ui

import java.time.LocalDate

/**
 * Los textos de una venta en "abrir folio" y en la ficha del cliente.
 */
internal object TextosDeVenta {

    /** "Abrir folio con 1 artículo" / "Abrir folio con 3 artículos". */
    fun abrirConArticulos(cuantos: Int): String =
        if (cuantos == 1) "Abrir folio con 1 artículo" else "Abrir folio con $cuantos artículos"

    /** "Venta del 14 mar 2026"; sin fecha, el folio. */
    fun tituloDeVenta(fecha: LocalDate?, folio: String): String =
        fecha?.let { "Venta del ${FechasDeGarantia.corta(it)}" } ?: "Venta $folio"

    /** "Folio S00118233 · 2 artículos". */
    fun pieDeVenta(folio: String, articulos: Int): String {
        val cuantos = if (articulos == 1) "1 artículo" else "$articulos artículos"
        return if (folio.isBlank()) cuantos else "Folio $folio · $cuantos"
    }
}

/**
 * Fechas cortas para la pantalla: `14 mar 2026`.
 *
 * Se arma a mano y no con `DateTimeFormatter("d MMM yyyy")`: el mes abreviado
 * de `es-MX` depende de los datos CLDR de la JVM (`mar.` con punto en unas,
 * `mar` en otras) y la captura de pantalla cambiaría según la máquina.
 */
internal object FechasDeGarantia {

    private val MESES = listOf(
        "ene", "feb", "mar", "abr", "may", "jun",
        "jul", "ago", "sep", "oct", "nov", "dic"
    )

    fun corta(fecha: LocalDate): String =
        "${fecha.dayOfMonth} ${MESES[fecha.monthValue - 1]} ${fecha.year}"
}
