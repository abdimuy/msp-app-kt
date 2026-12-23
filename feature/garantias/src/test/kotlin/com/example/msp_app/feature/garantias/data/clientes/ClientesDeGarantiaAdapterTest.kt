package com.example.msp_app.feature.garantias.data.clientes

import com.example.msp_app.core.database.entities.ClienteEntity
import com.example.msp_app.core.testing.RoomTestBase
import com.example.msp_app.feature.garantias.domain.model.ClienteDeGarantia
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * La búsqueda por nombre en el padrón del teléfono.
 *
 * ## Qué protege
 *
 * El adaptador sólo encuentra al cliente: id y nombre. Las ventas, el estado
 * de cuenta y la vigencia ya no se calculan con el saldo de Room; llegan de
 * `GET /v2/garantias/clientes/{cliente_id}/ventas`.
 */
class ClientesDeGarantiaAdapterTest : RoomTestBase() {

    private lateinit var clientes: ClientesDeGarantiaAdapter

    @Before
    fun crearAdaptador() {
        clientes = ClientesDeGarantiaAdapter(db.clienteDao())
    }

    @Test
    fun `un nombre en blanco no busca nada`() = runTest {
        db.clienteDao().insertAll(listOf(cliente(id = 1, nombre = "JUAN PÉREZ HERNÁNDEZ")))

        assertTrue(clientes.buscar("   ", 10).isEmpty())
    }

    @Test
    fun `buscar devuelve solo id y nombre del cliente`() = runTest {
        db.clienteDao().insertAll(
            listOf(
                cliente(id = 24037, nombre = "JOSÉ LUIS RAMÍREZ OCHOA"),
                cliente(id = 9, nombre = "MARÍA GUADALUPE TORRES")
            )
        )

        val encontrados = clientes.buscar("ramírez", 10)

        assertEquals(listOf(ClienteDeGarantia(24037, "JOSÉ LUIS RAMÍREZ OCHOA")), encontrados)
    }

    @Test
    fun `buscar respeta el limite`() = runTest {
        db.clienteDao().insertAll(
            (1..5).map { cliente(id = it, nombre = "CLIENTE $it") }
        )

        assertEquals(2, clientes.buscar("cliente", 2).size)
    }

    private fun cliente(id: Int, nombre: String): ClienteEntity = ClienteEntity(
        CLIENTE_ID = id,
        NOMBRE = nombre,
        ESTATUS = "A",
        CAUSA_SUSP = null
    )
}
