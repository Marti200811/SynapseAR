package com.example.ar.link

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkCalcTest {

    @Test
    fun `fresnel coincide con la formula 17,31 raiz de d1 d2 sobre f D`() {
        // 10 km a 5,8 GHz, en el medio: 17,31·√(5·5/(5,8·10)) = 11,36 m
        assertEquals(11.36, LinkCalc.fresnelRadiusM(5_000.0, 5_000.0, 5.8), 0.02)
    }

    @Test
    fun `panza de la tierra con k 4 tercios`() {
        // 10 km: 5000·5000/(2·4/3·6371000) = 1,47 m
        assertEquals(1.47, LinkCalc.earthBulgeM(5_000.0, 5_000.0, 4.0 / 3.0), 0.01)
    }

    @Test
    fun `perdida en espacio libre`() {
        // 92,45 + 20·log(5,8) + 20·log(10) = 127,72 dB
        assertEquals(127.72, LinkCalc.fsplDb(10_000.0, 5.8), 0.01)
    }

    @Test
    fun `antenas altas en terreno plano dan enlace limpio`() {
        val r = LinkCalc.compute(LinkCalc.Input(10_000.0, 5.8, 30.0, 30.0))
        assertEquals(LinkCalc.Verdict.CLEAR, r.verdict)
        assertEquals(0.0, r.raiseBothM, 1e-9)
        assertEquals(5_000.0, r.worstAtM, 60.0)
    }

    @Test
    fun `antenas bajas con arboles piden subir`() {
        val r = LinkCalc.compute(LinkCalc.Input(10_000.0, 5.8, 8.0, 8.0, clutterM = 6.0))
        assertTrue(r.verdict == LinkCalc.Verdict.DIFFRACTION || r.verdict == LinkCalc.Verdict.BLOCKED)
        // Subiendo las dos lo que dice, el enlace llega justo al 60%
        val r2 = LinkCalc.compute(LinkCalc.Input(10_000.0, 5.8, 8.0 + r.raiseBothM, 8.0 + r.raiseBothM, clutterM = 6.0))
        assertEquals(0.6, r2.worstClearance, 0.01)
    }

    @Test
    fun `un obstaculo sobre la recta corta el enlace`() {
        val r = LinkCalc.compute(
            LinkCalc.Input(5_000.0, 5.8, 20.0, 20.0, obstacleDistM = 2_000.0, obstacleTopM = 25.0)
        )
        assertEquals(LinkCalc.Verdict.BLOCKED, r.verdict)
        assertEquals(2_000.0, r.worstAtM, 1e-9)
    }

    @Test
    fun `el tilt mira hacia la antena mas alta`() {
        val r = LinkCalc.compute(LinkCalc.Input(2_000.0, 5.8, 10.0, 10.0, groundAM = 0.0, groundBM = 100.0))
        assertTrue(r.tiltADeg > 2.5 && r.tiltADeg < 3.0)
        assertTrue(r.tiltBDeg < -2.5)
    }
}
