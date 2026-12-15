package com.example.msp_app.feature.garantias.domain.port

import com.example.msp_app.feature.garantias.domain.model.ComandoNuevo
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido

/**
 * Guarda el alta de un folio como un solo hecho.
 *
 * `abrir_folio`, la fila de "mis folios" y sus `agregar_articulo` (uno por
 * artículo elegido) no pueden quedar a medias: si el proceso muere después de escribir uno y antes
 * de escribir los otros, la bandeja muestra un folio sin artículo o la cola
 * intenta resolver una referencia que no existe. El adaptador Room los escribe
 * dentro de la misma transacción.
 *
 * [guardar] no reemplaza una fila ya existente: si el trabajador ya está
 * enviando ese folio, la fila conserva su `FOLIO_ID` y su estado local.
 */
interface AperturasDeFolioPort {

    suspend fun guardar(folio: FolioSeguido, abrir: ComandoNuevo, articulos: List<ComandoNuevo>)
}
