package com.example.ar.link

import kotlin.math.atan
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Cálculo de un radioenlace punto a punto sin internet: primera zona de Fresnel, curvatura
 * de la Tierra con factor k, despeje en el punto más comprometido y pérdida en espacio libre.
 *
 * No hay perfil de terreno (eso necesita un modelo de elevación descargado): el suelo se
 * toma como una recta entre las cotas de los dos extremos, más la curvatura, más una altura
 * pareja de cosas sobre el suelo (árboles, casas), más un obstáculo puntual opcional.
 *
 * Sugerencia de Jeremías Palazzesi (consultor MikroTik, Rosario), 2026-12-01.
 */
object LinkCalc {

    const val EARTH_RADIUS_M = 6_371_000.0
    private const val SAMPLES = 200

    data class Input(
        val distanceM: Double,
        val freqGHz: Double,
        val antennaAM: Double,
        val antennaBM: Double,
        val groundAM: Double = 0.0,
        val groundBM: Double = 0.0,
        val clutterM: Double = 0.0,
        /** Distancia del obstáculo desde A, en metros. Null = no hay obstáculo puntual. */
        val obstacleDistM: Double? = null,
        /** Cota del tope del obstáculo, en la misma referencia que las cotas del suelo. */
        val obstacleTopM: Double? = null,
        val k: Double = 4.0 / 3.0
    )

    enum class Verdict { CLEAR, ACCEPTABLE, DIFFRACTION, BLOCKED }

    data class Result(
        val f1MidM: Double,
        val bulgeMidM: Double,
        /** Despeje en el peor punto como fracción de F1 (1.0 = 100%). Negativo = obstruido. */
        val worstClearance: Double,
        /** Distancia desde A del peor punto, en metros. */
        val worstAtM: Double,
        val verdict: Verdict,
        /** Cuánto subir LAS DOS antenas para llegar al 60% de F1. 0 si ya llega. */
        val raiseBothM: Double,
        val fsplDb: Double,
        /** Inclinación de la antena A hacia B (grados, + hacia arriba), con curvatura. */
        val tiltADeg: Double,
        val tiltBDeg: Double
    )

    /** Radio de la primera zona de Fresnel, en metros. */
    fun fresnelRadiusM(d1M: Double, d2M: Double, freqGHz: Double): Double {
        val d = d1M + d2M
        if (d <= 0 || freqGHz <= 0) return 0.0
        val lambda = 0.299_792_458 / freqGHz
        return sqrt(lambda * d1M * d2M / d)
    }

    /** Cuánto sube la Tierra sobre la cuerda en un punto del vano, en metros. */
    fun earthBulgeM(d1M: Double, d2M: Double, k: Double): Double =
        d1M * d2M / (2 * k * EARTH_RADIUS_M)

    /** Pérdida en espacio libre, en dB. */
    fun fsplDb(distanceM: Double, freqGHz: Double): Double =
        92.45 + 20 * log10(freqGHz) + 20 * log10(distanceM / 1000.0)

    fun verdictFor(clearance: Double): Verdict = when {
        clearance >= 1.0 -> Verdict.CLEAR
        clearance >= 0.6 -> Verdict.ACCEPTABLE
        clearance >= 0.0 -> Verdict.DIFFRACTION
        else             -> Verdict.BLOCKED
    }

    fun compute(i: Input): Result {
        require(i.distanceM > 0 && i.freqGHz > 0 && i.k > 0)
        val d = i.distanceM
        val topA = i.groundAM + i.antennaAM
        val topB = i.groundBM + i.antennaBM

        var worst = Double.POSITIVE_INFINITY
        var worstAt = d / 2
        var raise = 0.0

        fun check(d1: Double, obstacleTop: Double) {
            val d2 = d - d1
            val f1 = fresnelRadiusM(d1, d2, i.freqGHz)
            if (f1 <= 0) return
            val los = topA + (topB - topA) * d1 / d
            val clearanceM = los - (obstacleTop + earthBulgeM(d1, d2, i.k))
            val ratio = clearanceM / f1
            if (ratio < worst) { worst = ratio; worstAt = d1 }
            raise = max(raise, 0.6 * f1 - clearanceM)
        }

        for (s in 1 until SAMPLES) {
            val d1 = d * s / SAMPLES
            val ground = i.groundAM + (i.groundBM - i.groundAM) * d1 / d
            check(d1, ground + i.clutterM)
        }
        val od = i.obstacleDistM
        val ot = i.obstacleTopM
        if (od != null && ot != null && od > 0 && od < d) check(od, ot)

        val bulgeFull = d / (2 * i.k * EARTH_RADIUS_M)   // caída de la Tierra, en radianes
        val slope = (topB - topA) / d
        return Result(
            f1MidM         = fresnelRadiusM(d / 2, d / 2, i.freqGHz),
            bulgeMidM      = earthBulgeM(d / 2, d / 2, i.k),
            worstClearance = worst,
            worstAtM       = worstAt,
            verdict        = verdictFor(worst),
            raiseBothM     = raise,
            fsplDb         = fsplDb(d, i.freqGHz),
            tiltADeg       = Math.toDegrees(atan(slope) - bulgeFull),
            tiltBDeg       = Math.toDegrees(atan(-slope) - bulgeFull)
        )
    }
}
