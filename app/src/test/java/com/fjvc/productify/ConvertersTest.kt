package com.fjvc.productify

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

/** Tests for the Room TypeConverters: every conversion must round-trip without loss. */
class ConvertersTest {

    private val converters = Converters()

    // ---------- List<Long> <-> String ----------

    @Test
    fun timestampList_roundTrips() {
        val original = listOf(0L, 1_735_689_600_000L, 1_767_225_600_000L, Long.MAX_VALUE, -1L)

        val stored = converters.toTimestampList(original)
        val restored = converters.fromTimestampList(stored)

        assertThat(restored).containsExactlyElementsIn(original).inOrder()
    }

    @Test
    fun emptyList_roundTrips() {
        val stored = converters.toTimestampList(emptyList())

        assertThat(stored).isEqualTo("[]")
        assertThat(converters.fromTimestampList(stored)).isEmpty()
    }

    @Test
    fun storedList_isJsonArrayOfNumbers() {
        assertThat(converters.toTimestampList(listOf(1L, 2L, 3L))).isEqualTo("[1,2,3]")
    }

    @Test
    fun storedJsonArray_isReadAsLongList() {
        // if Gson lost the type, it would read Double (42.0) and the comparison with Long would fail
        val restored = converters.fromTimestampList("[1767225600000,42]")

        assertThat(restored).containsExactly(1_767_225_600_000L, 42L).inOrder()
    }

    @Test
    fun nullList_convertsToNullBothWays() {
        assertThat(converters.toTimestampList(null)).isNull()
        assertThat(converters.fromTimestampList(null)).isNull()
    }

    // ---------- Priority <-> String ----------

    @Test
    fun eachPriority_roundTrips() {
        for (priority in Priority.entries) {
            val stored = converters.fromPriority(priority)

            assertThat(converters.toPriority(stored)).isEqualTo(priority)
        }
    }

    @Test
    fun priority_isStoredByConstantName() {
        assertThat(converters.fromPriority(Priority.HIGH)).isEqualTo("HIGH")
        assertThat(converters.fromPriority(Priority.MEDIUM)).isEqualTo("MEDIUM")
        assertThat(converters.fromPriority(Priority.LOW)).isEqualTo("LOW")
    }

    @Test
    fun nullPriority_convertsToNullBothWays() {
        assertThat(converters.fromPriority(null)).isNull()
        assertThat(converters.toPriority(null)).isNull()
    }

    @Test
    fun unknownPriorityText_throwsException() {
        assertThrows(IllegalArgumentException::class.java) {
            converters.toPriority("URGENT")
        }
    }
}
