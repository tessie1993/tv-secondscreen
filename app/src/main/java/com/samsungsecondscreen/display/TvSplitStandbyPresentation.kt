package com.samsungsecondscreen.display

import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Display
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.samsungsecondscreen.R
import com.samsungsecondscreen.apps.LaunchableApp

/**
 * Lightweight standby preview dock shown on the Samsung 7 TV wireless display ONLY before
 * the user launches their picked real Android apps onto the TV.
 * Automatically dismissed the moment real apps are launched so your apps fill the TV unobstructed.
 */
class TvSplitStandbyPresentation(
    outerContext: Context,
    display: Display
) : Presentation(outerContext, display) {

    private var splitCount: Int = 2
    private var assignedApps: List<LaunchableApp?> = listOf(null, null, null)
    private lateinit var slotsRow: LinearLayout

    fun updatePreview(count: Int, slots: List<LaunchableApp?>) {
        splitCount = count.coerceIn(1, 3)
        assignedApps = slots
        if (::slotsRow.isInitialized) {
            rebuildSlots()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#070B16"))
            setPadding(40, 32, 40, 32)
        }

        val header = TextView(context).apply {
            text = context.getString(R.string.tv_standby_header)
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#F1F5F9"))
            setPadding(8, 0, 8, 20)
        }

        slotsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        root.addView(header)
        root.addView(slotsRow)
        setContentView(root)
        rebuildSlots()
    }

    private fun rebuildSlots() {
        slotsRow.removeAllViews()
        val count = splitCount.coerceIn(1, 3)
        for (i in 0 until count) {
            val app = assignedApps.getOrNull(i)
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(24, 24, 24, 24)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#10182B"))
                    cornerRadius = 28f
                    setStroke(3, Color.parseColor(if (app != null) "#38BDF8" else "#334155"))
                }
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    marginStart = if (i == 0) 0 else 18
                }
            }

            val badge = TextView(context).apply {
                text = context.getString(R.string.tv_standby_screen_badge, i + 1)
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#38BDF8"))
                gravity = Gravity.CENTER
            }
            val title = TextView(context).apply {
                text = app?.label ?: context.getString(R.string.tv_standby_pick_app)
                textSize = 26f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(if (app != null) "#FFFFFF" else "#94A3B8"))
                gravity = Gravity.CENTER
                setPadding(0, 14, 0, 8)
            }
            val hint = TextView(context).apply {
                text = context.getString(
                    if (app != null) R.string.tv_standby_launch_hint else R.string.tv_standby_empty_hint
                )
                textSize = 15f
                setTextColor(Color.parseColor("#94A3B8"))
                gravity = Gravity.CENTER
            }

            card.addView(badge)
            card.addView(title)
            card.addView(hint)
            slotsRow.addView(card)
        }
    }
}
