package com.materialapps.gallery.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesCodecTest {

    @Test
    fun roundTripPreservesPositiveIds() {
        val ids = setOf(3L, 1L, 42L, 7L)
        val encoded = FavoritesCodec.encode(ids)
        assertEquals(ids, FavoritesCodec.decode(encoded))
    }

    @Test
    fun encodeSortsAscendingAndJoinsWithCommas() {
        assertEquals("1,2,3,42", FavoritesCodec.encode(setOf(42L, 3L, 1L, 2L)))
        assertEquals("7", FavoritesCodec.encode(setOf(7L)))
        assertEquals("", FavoritesCodec.encode(emptySet()))
    }

    @Test
    fun decodeNullOrBlankReturnsEmptySet() {
        assertTrue(FavoritesCodec.decode(null).isEmpty())
        assertTrue(FavoritesCodec.decode("").isEmpty())
        assertTrue(FavoritesCodec.decode("   ").isEmpty())
        assertTrue(FavoritesCodec.decode("\t\n").isEmpty())
    }

    @Test
    fun decodeTrimsWhitespaceAroundTokens() {
        assertEquals(setOf(1L, 2L, 3L), FavoritesCodec.decode(" 1 , 2 ,\t3\n"))
    }

    @Test
    fun decodeIgnoresInvalidTokens() {
        assertEquals(setOf(1L, 3L, 9L), FavoritesCodec.decode("abc,1,,2.5,3, 9 ,x,1e3,+-4"))
        assertTrue(FavoritesCodec.decode("abc,def").isEmpty())
    }

    @Test
    fun decodeDropsZeroAndNegativeValues() {
        assertEquals(setOf(5L), FavoritesCodec.decode("0,-1,-99,5,0"))
        assertTrue(FavoritesCodec.decode("0,-1,-2").isEmpty())
    }

    @Test
    fun encodeDropsZeroAndNegativeValues() {
        assertEquals("1,5", FavoritesCodec.encode(setOf(-3L, 0L, 5L, 1L)))
        assertEquals("", FavoritesCodec.encode(setOf(0L, -1L)))
        assertTrue(FavoritesCodec.decode(FavoritesCodec.encode(setOf(0L, -1L))).isEmpty())
    }

    @Test
    fun decodeCollapsesDuplicates() {
        assertEquals(setOf(4L, 8L), FavoritesCodec.decode("4,8,4,8,4"))
    }

    @Test
    fun decodeIsOrderIndependent() {
        val a = FavoritesCodec.decode("10,2,33")
        val b = FavoritesCodec.decode("33,10,2")
        assertEquals(setOf(2L, 10L, 33L), a)
        assertEquals(a, b)
    }

    @Test
    fun roundTripLargeSet() {
        val ids = (1L..1000L).toSet()
        val encoded = FavoritesCodec.encode(ids)
        assertEquals(ids, FavoritesCodec.decode(encoded))
        assertEquals(1L, encoded.substringBefore(',').toLong())
        assertEquals(1000L, encoded.substringAfterLast(',').toLong())
    }

    @Test
    fun decodeHandlesVeryLargeIds() {
        val large = Long.MAX_VALUE
        assertEquals(setOf(large), FavoritesCodec.decode(large.toString()))
        assertEquals(setOf(large), FavoritesCodec.decode(FavoritesCodec.encode(setOf(large))))
    }

    @Test
    fun decodeIgnoresOverflowTokensAndKeepsLongBounds() {
        assertTrue(FavoritesCodec.decode("99999999999999999999").isEmpty())
        assertTrue(FavoritesCodec.decode("9223372036854775808").isEmpty())
        assertTrue(FavoritesCodec.decode("-9223372036854775808").isEmpty())
        assertEquals(setOf(1L, 2L), FavoritesCodec.decode("1,99999999999999999999, 2 "))
        assertEquals(
            setOf(Long.MAX_VALUE, 42L),
            FavoritesCodec.decode("${Long.MAX_VALUE}, 42"),
        )
        assertEquals(
            "1,42,${Long.MAX_VALUE}",
            FavoritesCodec.encode(setOf(Long.MAX_VALUE, 42L, 1L)),
        )
    }
}
