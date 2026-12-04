package com.scoredeck.core.cast

import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.scoredeck.core.R
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.ExternalDisplayInfo

/**
 * Shared external/wireless display controller used by every ScoreDeck sub-app.
 * Discovers secondary displays and projects any sub-app's [CastScoreboardState].
 */
class CastDisplayController(
    private val context: Context,
    private val appTitle: String,
    private val onDisplaysChanged: (List<ExternalDisplayInfo>) -> Unit,
    private val onActiveDisplayChanged: (Int?) -> Unit
) {
    private val displayManager =
        context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager

    private var activePresentation: ScoreboardPresentation? = null
    private var latestScoreboard: CastScoreboardState? = null

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refreshDisplays()
        override fun onDisplayRemoved(displayId: Int) {
            if (activePresentation?.display?.displayId == displayId) {
                stopCasting()
            }
            refreshDisplays()
        }

        override fun onDisplayChanged(displayId: Int) = refreshDisplays()
    }

    fun startListening() {
        displayManager.registerDisplayListener(displayListener, null)
        refreshDisplays()
    }

    fun stopListening() {
        displayManager.unregisterDisplayListener(displayListener)
        stopCasting()
    }

    fun refreshDisplays() {
        val displays = displayManager
            .getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .map { ExternalDisplayInfo(displayId = it.displayId, name = it.name) }
        onDisplaysChanged(displays)
    }

    fun startCastingTo(displayId: Int) {
        val targetDisplay = displayManager
            .getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .firstOrNull { it.displayId == displayId } ?: return

        stopCasting()
        val presentation = ScoreboardPresentation(context, targetDisplay, appTitle).apply {
            setOnDismissListener {
                activePresentation = null
                onActiveDisplayChanged(null)
            }
        }
        presentation.show()
        presentation.updateScoreboard(latestScoreboard)
        activePresentation = presentation
        onActiveDisplayChanged(displayId)
    }

    fun stopCasting() {
        activePresentation?.dismiss()
        activePresentation = null
        onActiveDisplayChanged(null)
    }

    fun updateScoreboard(scoreboard: CastScoreboardState?) {
        latestScoreboard = scoreboard
        activePresentation?.updateScoreboard(scoreboard)
    }
}

private class ScoreboardPresentation(
    outerContext: Context,
    display: Display,
    private val appTitle: String
) : Presentation(outerContext, display) {

    private lateinit var titleView: TextView
    private lateinit var subtitleView: TextView
    private lateinit var playersContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0C1017"))
            setPadding(48, 42, 48, 42)
        }

        titleView = TextView(context).apply {
            setTextColor(Color.parseColor("#F1F5F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 34f)
            typeface = Typeface.DEFAULT_BOLD
            text = appTitle
        }

        subtitleView = TextView(context).apply {
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setPadding(0, 8, 0, 28)
            text = context.getString(R.string.cast_tv_waiting)
        }

        playersContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        val scroll = ScrollView(context).apply {
            addView(playersContainer)
        }

        root.addView(titleView)
        root.addView(subtitleView)
        root.addView(scroll)

        setContentView(root)
    }

    fun updateScoreboard(scoreboard: CastScoreboardState?) {
        if (!::playersContainer.isInitialized) return
        playersContainer.removeAllViews()

        if (scoreboard == null) {
            titleView.text = appTitle
            subtitleView.text = context.getString(R.string.cast_tv_waiting)
            return
        }

        val roundLabel = context.getString(R.string.game_round_label, scoreboard.roundNumber)
        titleView.text = "${scoreboard.gameTitle} • ${scoreboard.groupName}"
        subtitleView.text = buildString {
            append(roundLabel)
            scoreboard.targetScore?.let {
                append("   •   ")
                append(context.getString(R.string.game_target_badge, it))
            }
        }

        scoreboard.rankedScores.forEachIndexed { index, entry ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(32, 24, 32, 24)
                background = GradientDrawable().apply {
                    cornerRadius = 40f
                    setColor(Color.parseColor(if (entry.isLeader) "#1E293B" else "#141A24"))
                    setStroke(
                        if (entry.isLeader) 3 else 1,
                        Color.parseColor(if (entry.isLeader) "#FBBF24" else "#243044")
                    )
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = 16
                }
            }

            val rankView = TextView(context).apply {
                text = "#${index + 1}"
                setTextColor(Color.parseColor(if (entry.isLeader) "#FBBF24" else "#94A3B8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(0, 0, 24, 0)
            }

            val nameView = TextView(context).apply {
                text = entry.player.name
                setTextColor(Color.parseColor("#F1F5F9"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
                typeface = Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val scoreView = TextView(context).apply {
                text = entry.score.toString()
                setTextColor(Color.parseColor(if (entry.isLeader) "#34D399" else "#F1F5F9"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 32f)
                typeface = Typeface.DEFAULT_BOLD
            }

            row.addView(rankView)
            row.addView(nameView)
            row.addView(scoreView)
            playersContainer.addView(row)
        }
    }
}
