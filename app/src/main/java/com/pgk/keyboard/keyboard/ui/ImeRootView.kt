package com.pgk.keyboard.keyboard.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.pgk.keyboard.R
import com.pgk.keyboard.design.theme.Palette
import com.pgk.keyboard.design.tokens.Dimens
import com.pgk.keyboard.design.tokens.dp
import com.pgk.keyboard.design.tokens.iconButton
import com.pgk.keyboard.design.tokens.rounded
import com.pgk.keyboard.keyboard.suggestions.SuggestionStripView
import com.pgk.keyboard.platform.locale.L
import com.pgk.keyboard.settings.data.KeyboardMode
import com.pgk.keyboard.settings.data.Prefs

/**
 * The input view. Docked and one-handed modes wrap the keyboard; floating mode makes
 * the view screen-tall and limits touches to the keyboard card (see onComputeInsets).
 */
@SuppressLint("ViewConstructor")
class ImeRootView(
    context: Context,
    private val onModeChange: (KeyboardMode) -> Unit,
    private val onFloatMoved: (Int, Int) -> Unit,
) : FrameLayout(context) {
    val popups = PopupLayer(context)
    val toolbar = ToolbarView(context)
    val suggestions = SuggestionStripView(context)
    val keyboard = KeyboardView(context, popups)
    /** Holds search UI above the keys (emoji search). */
    val searchArea = FrameLayout(context)
    private val content = FrameLayout(context)
    private val card = LinearLayout(context)
    private val handle = View(context)
    private val row = LinearLayout(context)
    private val side = LinearLayout(context)
    private var prefs = Prefs()
    private var navInset = 0
    private var panel: View? = null
    private var panelExtra = 0

    val floating get() = prefs.mode == KeyboardMode.FLOATING

    init {
        layoutDirection = LAYOUT_DIRECTION_LTR
        card.orientation = LinearLayout.VERTICAL
        card.addView(handle, LinearLayout.LayoutParams(context.dp(96), context.dp(Dimens.FLOAT_HANDLE)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        })
        card.addView(toolbar, LinearLayout.LayoutParams(MATCH, 0))
        card.addView(searchArea, LinearLayout.LayoutParams(MATCH, WRAP))
        card.addView(suggestions, LinearLayout.LayoutParams(MATCH, 0))
        content.addView(keyboard, LayoutParams(MATCH, WRAP))
        card.addView(content, LinearLayout.LayoutParams(MATCH, WRAP))
        side.orientation = LinearLayout.VERTICAL
        side.gravity = Gravity.CENTER
        row.orientation = LinearLayout.HORIZONTAL
        addView(row, LayoutParams(MATCH, WRAP, Gravity.BOTTOM))
        addView(popups, LayoutParams(MATCH, MATCH))
        installDrag()
        setOnApplyWindowInsetsListener { _, insets ->
            navInset = if (Build.VERSION.SDK_INT >= 30) {
                insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else 0
            applyPadding()
            insets
        }
    }

    private fun landscape() = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    private fun applyPadding() {
        if (floating) {
            row.setPadding(0, 0, 0, 0)
        } else {
            row.setPadding(0, 0, 0, navInset)
        }
    }

    fun apply(prefs: Prefs, palette: Palette) {
        this.prefs = prefs
        val width = resources.displayMetrics.widthPixels
        val land = landscape()
        setBackgroundColor(if (floating) 0 else palette.background)
        card.background = if (floating) rounded(palette.background, context.dp(Dimens.PANEL_RADIUS).toFloat()) else rounded(palette.background, 0f)
        card.clipToOutline = floating
        card.elevation = if (floating) context.dp(6).toFloat() else 0f
        handle.visibility = if (floating) View.VISIBLE else View.GONE
        handle.background = android.graphics.drawable.InsetDrawable(
            rounded(palette.textSecondary, context.dp(3).toFloat()), context.dp(28), context.dp(10), context.dp(28), context.dp(9),
        )
        handle.contentDescription = L.t("Drag to move keyboard", "برای جابه‌جایی بکشید")
        toolbar.layoutParams.height = context.dp(if (land) Dimens.TOOLBAR_HEIGHT_LANDSCAPE else Dimens.TOOLBAR_HEIGHT)
        suggestions.layoutParams.height = context.dp(if (land) Dimens.SUGGESTION_HEIGHT_LANDSCAPE else Dimens.SUGGESTION_HEIGHT)

        row.removeAllViews()
        side.removeAllViews()
        val oneHanded = prefs.mode == KeyboardMode.ONE_HANDED_LEFT || prefs.mode == KeyboardMode.ONE_HANDED_RIGHT
        when {
            oneHanded -> {
                val left = prefs.mode == KeyboardMode.ONE_HANDED_LEFT
                val cardWidth = width * prefs.oneHandedPercent / 100
                side.addView(
                    context.iconButton(if (left) R.drawable.ic_next else R.drawable.ic_back, L.t("Move to other side", "انتقال به سمت دیگر"), palette) {
                        onModeChange(if (left) KeyboardMode.ONE_HANDED_RIGHT else KeyboardMode.ONE_HANDED_LEFT)
                    },
                    LinearLayout.LayoutParams(context.dp(48), context.dp(56)),
                )
                side.addView(
                    context.iconButton(R.drawable.ic_expand, L.t("Full width", "تمام‌عرض"), palette) { onModeChange(KeyboardMode.STANDARD) },
                    LinearLayout.LayoutParams(context.dp(48), context.dp(56)),
                )
                val cardParams = LinearLayout.LayoutParams(cardWidth, WRAP)
                val sideParams = LinearLayout.LayoutParams(0, MATCH, 1f)
                if (left) { row.addView(card, cardParams); row.addView(side, sideParams) }
                else { row.addView(side, sideParams); row.addView(card, cardParams) }
            }
            floating -> {
                row.addView(card, LinearLayout.LayoutParams(width * prefs.floatingPercent / 100, WRAP))
            }
            else -> {
                val cardWidth = width * prefs.widthPercent / 100
                row.gravity = Gravity.CENTER_HORIZONTAL
                row.addView(card, LinearLayout.LayoutParams(if (prefs.widthPercent == 100) MATCH else cardWidth, WRAP))
            }
        }
        // A floating card moves inside the row, so the row must span the whole view
        // or touches outside it would be lost.
        row.layoutParams = LayoutParams(MATCH, if (floating) MATCH else WRAP, Gravity.BOTTOM)
        card.removeOnLayoutChangeListener(positionOnLayout)
        if (floating) {
            row.gravity = Gravity.BOTTOM
            card.addOnLayoutChangeListener(positionOnLayout)
        } else {
            card.translationX = 0f
            card.translationY = 0f
        }
        applyPadding()
        requestLayout()
        requestApplyInsets()
    }

    private val positionOnLayout = OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> if (floating) placeFloating() }

    private fun travelX() = maxOf(0, width - card.width)
    private fun travelY() = maxOf(0, height - card.height - navInset)

    private fun placeFloating() {
        // The card rests at the bottom, so vertical travel is a negative offset.
        card.translationX = travelX() * prefs.floatX / 100f
        card.translationY = -(navInset + travelY() * (100 - prefs.floatY) / 100f)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun installDrag() {
        var startX = 0f
        var startY = 0f
        var baseX = 0f
        var baseY = 0f
        handle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX; startY = event.rawY
                    baseX = card.translationX; baseY = card.translationY
                }
                MotionEvent.ACTION_MOVE -> {
                    card.translationX = (baseX + event.rawX - startX).coerceIn(0f, travelX().toFloat())
                    card.translationY = (baseY + event.rawY - startY)
                        .coerceIn(-(navInset + travelY()).toFloat(), -navInset.toFloat())
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val x = if (travelX() == 0) 50 else (card.translationX * 100 / travelX()).toInt()
                    val y = if (travelY() == 0) 100 else (100 + (card.translationY + navInset) * 100 / travelY()).toInt()
                    onFloatMoved(x.coerceIn(0, 100), y.coerceIn(0, 100))
                    requestLayout()
                }
            }
            true
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (floating) {
            val screen = resources.displayMetrics.heightPixels * 9 / 10
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(screen, MeasureSpec.EXACTLY))
            return
        }
        // Measure the keyboard first so the popup layer matches it instead of the whole screen.
        row.measure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(row.measuredHeight, MeasureSpec.EXACTLY))
    }

    /** The keyboard card's rectangle in window coordinates (floating mode touch region). */
    fun cardBounds(): Rect {
        val origin = IntArray(2)
        card.getLocationInWindow(origin)
        return Rect(origin[0], origin[1], origin[0] + card.width, origin[1] + card.height)
    }

    fun setToolbarVisible(visible: Boolean) { toolbar.visibility = if (visible) View.VISIBLE else View.GONE }
    fun setSuggestionsVisible(visible: Boolean) { suggestions.visibility = if (visible) View.VISIBLE else View.GONE }

    /** Replaces the keys with a panel of the same height, or restores the keys with null. */
    fun showPanel(view: View?, animate: Boolean) {
        val previous = panel
        previous?.let { content.removeView(it) }
        panel = view
        if (view == null) {
            keyboard.visibility = View.VISIBLE
            return
        }
        keyboard.cancelAll()
        // INVISIBLE keeps the keyboard's height, so panels never make the window jump.
        keyboard.visibility = View.INVISIBLE
        // Remember the strip's height once, so switching between panels keeps one size.
        if (previous == null) panelExtra = if (suggestions.visibility == View.VISIBLE) suggestions.layoutParams.height else 0
        setSuggestionsVisible(false)
        content.addView(view, LayoutParams(MATCH, keyboard.preferredHeight() + panelExtra))
        if (animate) { view.alpha = 0f; view.animate().alpha(1f).setDuration(120).start() }
    }

    val hasPanel get() = panel != null

    private companion object {
        const val MATCH = -1
        const val WRAP = -2
    }
}
