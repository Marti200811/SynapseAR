package com.example.ar.link

import android.app.Dialog
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import com.example.ar.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Calculadora de enlace punto a punto: zona de Fresnel, curvatura y despeje ([LinkCalc]).
 *
 * Constructor vacío a propósito (ver DialogosConstructorVacioTest): la distancia al objetivo
 * entra por [newInstance] y todo lo demás lo escribe el usuario. Recalcula con cada tecla.
 */
class LinkCalcDialog : DialogFragment() {

    companion object {
        private const val ARG_DISTANCE_M = "distance_m"

        /** @param distanceM Distancia del GPS al objetivo; null si todavía no hay ubicación. */
        fun newInstance(distanceM: Double?) = LinkCalcDialog().apply {
            arguments = Bundle().apply { distanceM?.let { putDouble(ARG_DISTANCE_M, it) } }
        }

        private val K_VALUES = doubleArrayOf(4.0 / 3.0, 1.0, 2.0 / 3.0)
    }

    private lateinit var etDistance: EditText
    private lateinit var etFreq: EditText
    private lateinit var etAntA: EditText
    private lateinit var etAntB: EditText
    private lateinit var etGroundA: EditText
    private lateinit var etGroundB: EditText
    private lateinit var etClutter: EditText
    private lateinit var etObsDist: EditText
    private lateinit var etObsTop: EditText
    private lateinit var spK: Spinner
    private lateinit var tvResult: TextView

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val ctx = requireContext()
        val pad = (16 * resources.displayMetrics.density).toInt()
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
        }

        val distKm = arguments?.takeIf { it.containsKey(ARG_DISTANCE_M) }
            ?.getDouble(ARG_DISTANCE_M)?.div(1000.0)

        // El resultado arriba, para verlo sin bajar mientras se cambian los datos.
        tvResult = TextView(ctx).apply {
            setPadding(0, 0, 0, pad / 2)
            textSize = 15f
            setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
        }
        col.addView(tvResult)

        etDistance = field(col, R.string.link_distance, distKm?.let { fmt(it, 2) } ?: "")
        etFreq     = field(col, R.string.link_freq, "5.8")
        etAntA     = field(col, R.string.link_ant_a, "10")
        etAntB     = field(col, R.string.link_ant_b, "10")
        etGroundA  = field(col, R.string.link_ground_a, "0", signed = true)
        etGroundB  = field(col, R.string.link_ground_b, "0", signed = true)
        etClutter  = field(col, R.string.link_clutter, "0")
        etObsDist  = field(col, R.string.link_obs_dist, "")
        etObsTop   = field(col, R.string.link_obs_top, "", signed = true)

        col.addView(label(R.string.link_k_label))
        spK = Spinner(ctx).apply {
            adapter = ArrayAdapter(
                ctx, android.R.layout.simple_spinner_dropdown_item,
                listOf(getString(R.string.link_k_normal), getString(R.string.link_k_one), getString(R.string.link_k_worst))
            )
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) = recompute()
                override fun onNothingSelected(p: AdapterView<*>?) = Unit
            }
        }
        col.addView(spK)

        col.addView(TextView(ctx).apply {
            text = getString(R.string.link_note)
            textSize = 12f
            setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
            setPadding(0, pad, 0, pad)
        })

        recompute()
        return MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.link_title)
            .setView(ScrollView(ctx).apply { addView(col) })
            .setPositiveButton(android.R.string.ok, null)
            .create()
    }

    private fun label(res: Int) = TextView(requireContext()).apply {
        text = getString(res)
        textSize = 12f
        setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
        setPadding(0, (8 * resources.displayMetrics.density).toInt(), 0, 0)
    }

    private fun field(col: LinearLayout, res: Int, value: String, signed: Boolean = false): EditText {
        col.addView(label(res))
        val et = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or
                (if (signed) InputType.TYPE_NUMBER_FLAG_SIGNED else 0)
            setText(value)
            setSingleLine()
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun afterTextChanged(s: Editable?) = recompute()
            })
        }
        col.addView(et)
        return et
    }

    /** Acepta coma o punto decimal, que es lo que escribe la gente según el teclado. */
    private fun num(et: EditText): Double? =
        et.text?.toString()?.trim()?.replace(',', '.')?.takeIf { it.isNotEmpty() }?.toDoubleOrNull()

    private fun fmt(v: Double, decimals: Int): String {
        val s = String.format(Locale.getDefault(), "%.${decimals}f", v)
        // "-0,00" queda feo: si redondea a cero, sin signo.
        return if (s.trimStart('-').all { it == '0' || it == '.' || it == ',' }) s.trimStart('-') else s
    }

    private fun recompute() {
        if (!::tvResult.isInitialized || !::spK.isInitialized) return
        val dKm = num(etDistance); val f = num(etFreq); val a = num(etAntA); val b = num(etAntB)
        if (dKm == null || dKm <= 0 || f == null || f <= 0 || a == null || b == null) {
            tvResult.text = getString(R.string.link_incomplete)
            return
        }
        val obsKm = num(etObsDist)
        val r = LinkCalc.compute(
            LinkCalc.Input(
                distanceM     = dKm * 1000.0,
                freqGHz       = f,
                antennaAM     = a,
                antennaBM     = b,
                groundAM      = num(etGroundA) ?: 0.0,
                groundBM      = num(etGroundB) ?: 0.0,
                clutterM      = num(etClutter) ?: 0.0,
                obstacleDistM = obsKm?.times(1000.0),
                obstacleTopM  = num(etObsTop),
                k             = K_VALUES[spK.selectedItemPosition.coerceIn(0, K_VALUES.size - 1)]
            )
        )
        val lines = mutableListOf(
            getString(
                when (r.verdict) {
                    LinkCalc.Verdict.CLEAR       -> R.string.link_verdict_clear
                    LinkCalc.Verdict.ACCEPTABLE  -> R.string.link_verdict_ok
                    LinkCalc.Verdict.DIFFRACTION -> R.string.link_verdict_diff
                    LinkCalc.Verdict.BLOCKED     -> R.string.link_verdict_blocked
                }
            ),
            getString(R.string.link_res_clear, (r.worstClearance * 100).roundToInt(), fmt(r.worstAtM / 1000.0, 2))
        )
        if (r.raiseBothM > 0.05) lines += getString(R.string.link_raise, fmt(r.raiseBothM, 1))
        lines += ""
        lines += getString(R.string.link_res_f1, fmt(r.f1MidM, 1), fmt(r.f1MidM * 0.6, 1))
        lines += getString(R.string.link_res_bulge, fmt(r.bulgeMidM, 1))
        lines += getString(R.string.link_fspl, fmt(r.fsplDb, 1))
        lines += getString(R.string.link_tilt, fmt(r.tiltADeg, 2), fmt(r.tiltBDeg, 2))
        tvResult.text = lines.joinToString("\n")
    }
}
