package com.hoshiraflow.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimedCountdownTest {

    @Test
    fun `tick descuenta tiempo real y acumula elapsed`() {
        val c = TimedCountdown(initialMs = 45_000L, capMs = 60_000L)
        assertFalse(c.tick(1_500L))
        assertEquals(43_500L, c.remainingMs)
        assertEquals(1_500L, c.elapsedMs)
    }

    @Test
    fun `el bonus no se pierde en el siguiente tick`() {
        val c = TimedCountdown(45_000L, 60_000L)
        c.tick(10_000L)
        c.addBonus(7_000L)
        c.tick(100L)
        assertEquals(45_000L - 10_000L + 7_000L - 100L, c.remainingMs)
    }

    @Test
    fun `el bonus respeta el techo`() {
        val c = TimedCountdown(45_000L, 60_000L)
        c.addBonus(30_000L)
        assertEquals(60_000L, c.remainingMs)
    }

    @Test
    fun `elapsed no retrocede al sumar bonus (dificultad de Sprint)`() {
        val c = TimedCountdown(45_000L, 60_000L)
        c.tick(25_000L)
        c.addBonus(10_000L)
        assertEquals(25, c.elapsedSeconds)
    }

    @Test
    fun `en pausa no descuenta y al reanudar sigue`() {
        val c = TimedCountdown(10_000L)
        c.pause()
        c.tick(5_000L)
        assertEquals(10_000L, c.remainingMs)
        c.resume()
        c.tick(5_000L)
        assertEquals(5_000L, c.remainingMs)
    }

    @Test
    fun `expira exactamente en 0 y no baja de 0`() {
        val c = TimedCountdown(1_000L)
        assertTrue(c.tick(5_000L))
        assertEquals(0L, c.remainingMs)
        assertEquals(1_000L, c.elapsedMs)
        c.addBonus(5_000L)
        assertEquals(0L, c.remainingMs)
    }
}
