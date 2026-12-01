package com.fjvc.productify

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

/** Testes dos TypeConverters do Room: cada conversão tem de fazer ida e volta sem perdas. */
class ConvertersTest {

    private val converters = Converters()

    // ---------- List<Long> <-> String ----------

    @Test
    fun `lista de timestamps faz ida e volta`() {
        val original = listOf(0L, 1_735_689_600_000L, 1_767_225_600_000L, Long.MAX_VALUE, -1L)

        val stored = converters.toTimestampList(original)
        val restored = converters.fromTimestampList(stored)

        assertThat(restored).containsExactlyElementsIn(original).inOrder()
    }

    @Test
    fun `lista vazia faz ida e volta`() {
        val stored = converters.toTimestampList(emptyList())

        assertThat(stored).isEqualTo("[]")
        assertThat(converters.fromTimestampList(stored)).isEmpty()
    }

    @Test
    fun `lista guardada e um array JSON de numeros`() {
        assertThat(converters.toTimestampList(listOf(1L, 2L, 3L))).isEqualTo("[1,2,3]")
    }

    @Test
    fun `array JSON guardado e lido como lista de Long`() {
        // se o Gson perdesse o tipo, leria Double (42.0) e a comparação com Long falhava
        val restored = converters.fromTimestampList("[1767225600000,42]")

        assertThat(restored).containsExactly(1_767_225_600_000L, 42L).inOrder()
    }

    @Test
    fun `lista nula converte para nulo nos dois sentidos`() {
        assertThat(converters.toTimestampList(null)).isNull()
        assertThat(converters.fromTimestampList(null)).isNull()
    }

    // ---------- Priority <-> String ----------

    @Test
    fun `cada prioridade faz ida e volta`() {
        for (priority in Priority.entries) {
            val stored = converters.fromPriority(priority)

            assertThat(converters.toPriority(stored)).isEqualTo(priority)
        }
    }

    @Test
    fun `prioridade e guardada pelo nome da constante`() {
        assertThat(converters.fromPriority(Priority.HIGH)).isEqualTo("HIGH")
        assertThat(converters.fromPriority(Priority.MEDIUM)).isEqualTo("MEDIUM")
        assertThat(converters.fromPriority(Priority.LOW)).isEqualTo("LOW")
    }

    @Test
    fun `prioridade nula converte para nulo nos dois sentidos`() {
        assertThat(converters.fromPriority(null)).isNull()
        assertThat(converters.toPriority(null)).isNull()
    }

    @Test
    fun `texto de prioridade desconhecido lanca excecao`() {
        assertThrows(IllegalArgumentException::class.java) {
            converters.toPriority("URGENT")
        }
    }
}
