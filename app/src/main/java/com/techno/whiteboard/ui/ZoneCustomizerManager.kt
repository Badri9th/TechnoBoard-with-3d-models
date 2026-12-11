package com.techno.whiteboard.ui

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.techno.whiteboard.R
import com.techno.whiteboard.model.EraserMode
import com.techno.whiteboard.model.PenStyle
import com.techno.whiteboard.model.SplitMode
import com.techno.whiteboard.model.ToolType

enum class ZoneCustomizerType {
    NONE,
    PEN,
    HIGHLIGHTER,
    ERASER,
    COLOR
}

private data class CustomizerLayoutConfig(
    val cardW: Int,
    val cardH: Int,
    val dotSize: Int,
    val margin: Int,
    val padH: Int,
    val padV: Int
)

class ZoneCustomizerManager(
    private val zoneHolder: SplitBoardContainer.ZoneHolder,
    private val splitBoardContainer: SplitBoardContainer
) {
    var currentType: ZoneCustomizerType = ZoneCustomizerType.NONE
        private set

    val customizerHost: FrameLayout = FrameLayout(zoneHolder.container.context).apply {
        visibility = View.GONE
        elevation = 25f * resources.displayMetrics.density
        isClickable = true
        isFocusable = true
    }

    init {
        val density = zoneHolder.container.resources.displayMetrics.density
        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ).apply {
            bottomMargin = (52 * density).toInt()
            marginStart = (4 * density).toInt()
            marginEnd = (4 * density).toInt()
        }
        zoneHolder.container.addView(customizerHost, lp)
    }

    fun isVisible(): Boolean = customizerHost.visibility == View.VISIBLE

    fun toggle(type: ZoneCustomizerType) {
        if (currentType == type && isVisible()) {
            hide()
        } else {
            show(type)
        }
    }

    fun hide() {
        currentType = ZoneCustomizerType.NONE
        customizerHost.visibility = View.GONE
        customizerHost.removeAllViews()
    }

    fun show(type: ZoneCustomizerType) {
        customizerHost.removeAllViews()
        currentType = type
        val context = zoneHolder.container.context
        val mode = splitBoardContainer.splitMode

        val view = when (type) {
            ZoneCustomizerType.PEN -> {
                val v = LayoutInflater.from(context).inflate(R.layout.dialog_pen_customizer, customizerHost, false)
                adaptPenCustomizer(v, mode)
                setupPenCustomizer(v)
                v
            }
            ZoneCustomizerType.HIGHLIGHTER -> {
                val v = LayoutInflater.from(context).inflate(R.layout.dialog_highlighter_customizer, customizerHost, false)
                adaptHighlighterCustomizer(v, mode)
                setupHighlighterCustomizer(v)
                v
            }
            ZoneCustomizerType.ERASER -> {
                val v = LayoutInflater.from(context).inflate(R.layout.dialog_eraser_customizer, customizerHost, false)
                adaptEraserCustomizer(v, mode)
                setupEraserCustomizer(v)
                v
            }
            ZoneCustomizerType.COLOR -> {
                val v = LayoutInflater.from(context).inflate(R.layout.dialog_color_picker, customizerHost, false)
                adaptColorPickerCustomizer(v, mode)
                setupColorPickerCustomizer(v)
                v
            }
            ZoneCustomizerType.NONE -> return
        }

        customizerHost.addView(view)
        customizerHost.visibility = View.VISIBLE
        customizerHost.bringToFront()
    }

    // ==========================================
    // PEN CUSTOMIZER
    // ==========================================
    private fun setupPenCustomizer(view: View) {
        val dm = view.resources.displayMetrics
        val targetCanvas = zoneHolder.canvas

        val cardNormal = view.findViewById<View>(R.id.cardPenNormal)
        val ivNormal = view.findViewById<ImageView>(R.id.ivPenNormal)
        val tvNormal = view.findViewById<TextView>(R.id.tvPenNormal)

        val cardDotted = view.findViewById<View>(R.id.cardPenDotted)
        val ivDotted = view.findViewById<ImageView>(R.id.ivPenDotted)
        val tvDotted = view.findViewById<TextView>(R.id.tvPenDotted)

        val cardWavy = view.findViewById<View>(R.id.cardPenWavy)
        val ivWavy = view.findViewById<ImageView>(R.id.ivPenWavy)
        val tvWavy = view.findViewById<TextView>(R.id.tvPenWavy)

        val dotContainers = listOf(
            view.findViewById<FrameLayout>(R.id.dotContainer1),
            view.findViewById<FrameLayout>(R.id.dotContainer2),
            view.findViewById<FrameLayout>(R.id.dotContainer3),
            view.findViewById<FrameLayout>(R.id.dotContainer4),
            view.findViewById<FrameLayout>(R.id.dotContainer5),
            view.findViewById<FrameLayout>(R.id.dotContainer6)
        )
        val dotRings = listOf(
            view.findViewById<View>(R.id.dotRing1),
            view.findViewById<View>(R.id.dotRing2),
            view.findViewById<View>(R.id.dotRing3),
            view.findViewById<View>(R.id.dotRing4),
            view.findViewById<View>(R.id.dotRing5),
            view.findViewById<View>(R.id.dotRing6)
        )
        val dotInners = listOf(
            view.findViewById<View>(R.id.dotInner1),
            view.findViewById<View>(R.id.dotInner2),
            view.findViewById<View>(R.id.dotInner3),
            view.findViewById<View>(R.id.dotInner4),
            view.findViewById<View>(R.id.dotInner5),
            view.findViewById<View>(R.id.dotInner6)
        )

        val dotSizes = floatArrayOf(2f, 5f, 10f, 16f, 24f, 36f)
        val activeGreen = Color.parseColor("#22C55E")
        val activeGreenTint = Color.parseColor("#1A22C55E")
        val inactiveRingColor = Color.parseColor("#334155")
        val inactiveRingFill = Color.parseColor("#1E293B")
        val inactiveIcon = Color.parseColor("#94A3B8")
        val inactiveText = Color.parseColor("#CBD5E1")
        val inactiveDotColor = Color.parseColor("#CBD5E1")

        fun selectedBg() = ContextCompat.getDrawable(view.context, R.drawable.bg_eraser_mode_selected)
        fun unselectedBg() = ContextCompat.getDrawable(view.context, R.drawable.bg_eraser_mode_unselected)

        fun updateStyleUI(style: PenStyle) {
            targetCanvas.toolState.penStyle = style

            cardNormal.background = if (style == PenStyle.NORMAL) selectedBg() else unselectedBg()
            ivNormal.setColorFilter(if (style == PenStyle.NORMAL) activeGreen else inactiveIcon)
            tvNormal.setTextColor(if (style == PenStyle.NORMAL) activeGreen else inactiveText)
            tvNormal.setTypeface(null, if (style == PenStyle.NORMAL) Typeface.BOLD else Typeface.NORMAL)

            cardDotted.background = if (style == PenStyle.DOTTED) selectedBg() else unselectedBg()
            ivDotted.setColorFilter(if (style == PenStyle.DOTTED) activeGreen else inactiveIcon)
            tvDotted.setTextColor(if (style == PenStyle.DOTTED) activeGreen else inactiveText)
            tvDotted.setTypeface(null, if (style == PenStyle.DOTTED) Typeface.BOLD else Typeface.NORMAL)

            cardWavy.background = if (style == PenStyle.WAVY) selectedBg() else unselectedBg()
            ivWavy.setColorFilter(if (style == PenStyle.WAVY) activeGreen else inactiveIcon)
            tvWavy.setTextColor(if (style == PenStyle.WAVY) activeGreen else inactiveText)
            tvWavy.setTypeface(null, if (style == PenStyle.WAVY) Typeface.BOLD else Typeface.NORMAL)

            zoneHolder.updateButtonStates()
        }

        fun updateDotUI(selectedIdx: Int) {
            targetCanvas.toolState.strokeWidth = dotSizes[selectedIdx]

            for (i in dotContainers.indices) {
                val isSelected = (i == selectedIdx)
                val ringBg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (isSelected) activeGreenTint else inactiveRingFill)
                    if (isSelected) {
                        setStroke((1.5f * dm.density).toInt(), activeGreen)
                    } else {
                        setStroke((1f * dm.density).toInt(), inactiveRingColor)
                    }
                }
                dotRings[i].background = ringBg

                val innerBg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (isSelected) activeGreen else inactiveDotColor)
                }
                dotInners[i].background = innerBg
            }
            zoneHolder.updateButtonStates()
        }

        updateStyleUI(targetCanvas.toolState.penStyle)
        val initialIdx = dotSizes.indices.minByOrNull { kotlin.math.abs(dotSizes[it] - targetCanvas.toolState.strokeWidth) } ?: 2
        updateDotUI(initialIdx)

        cardNormal.setOnClickListener { updateStyleUI(PenStyle.NORMAL) }
        cardDotted.setOnClickListener { updateStyleUI(PenStyle.DOTTED) }
        cardWavy.setOnClickListener { updateStyleUI(PenStyle.WAVY) }

        for (i in dotContainers.indices) {
            dotContainers[i].setOnClickListener { updateDotUI(i) }
        }
    }

    private fun adaptPenCustomizer(view: View, mode: SplitMode) {
        val density = view.resources.displayMetrics.density
        val config = when (mode) {
            SplitMode.SPLIT_4 -> CustomizerLayoutConfig(48, 42, 24, 3, 6, 6)
            SplitMode.SPLIT_3 -> CustomizerLayoutConfig(58, 46, 28, 4, 8, 8)
            else -> CustomizerLayoutConfig(68, 52, 34, 6, 12, 10)
        }

        val cards = listOf(R.id.cardPenNormal, R.id.cardPenDotted, R.id.cardPenWavy)
        for (id in cards) {
            val c = view.findViewById<View>(id)
            val lp = c?.layoutParams as? ViewGroup.MarginLayoutParams
            if (lp != null) {
                lp.width = (config.cardW * density).toInt()
                lp.height = (config.cardH * density).toInt()
                lp.marginEnd = (config.margin * density).toInt()
                c.layoutParams = lp
            }
        }

        val dots = listOf(R.id.dotContainer1, R.id.dotContainer2, R.id.dotContainer3, R.id.dotContainer4, R.id.dotContainer5, R.id.dotContainer6)
        for (id in dots) {
            val d = view.findViewById<View>(id)
            val lp = d?.layoutParams as? ViewGroup.MarginLayoutParams
            if (lp != null) {
                lp.width = (config.dotSize * density).toInt()
                lp.height = (config.dotSize * density).toInt()
                lp.marginEnd = (config.margin * density).toInt()
                d.layoutParams = lp
            }
        }

        val inner = (view as? ViewGroup)?.getChildAt(0) as? ViewGroup
        inner?.setPadding((config.padH * density).toInt(), (config.padV * density).toInt(), (config.padH * density).toInt(), (config.padV * density).toInt())
    }

    // ==========================================
    // HIGHLIGHTER CUSTOMIZER
    // ==========================================
    private fun setupHighlighterCustomizer(view: View) {
        val dm = view.resources.displayMetrics
        val targetCanvas = zoneHolder.canvas

        val cardSimple = view.findViewById<View>(R.id.cardHlSimple)
        val ivSimple = view.findViewById<ImageView>(R.id.ivHlSimple)
        val tvSimple = view.findViewById<TextView>(R.id.tvHlSimple)

        val cardWavy = view.findViewById<View>(R.id.cardHlWavy)
        val ivWavy = view.findViewById<ImageView>(R.id.ivHlWavy)
        val tvWavy = view.findViewById<TextView>(R.id.tvHlWavy)

        val cardDotted = view.findViewById<View>(R.id.cardHlDotted)
        val ivDotted = view.findViewById<ImageView>(R.id.ivHlDotted)
        val tvDotted = view.findViewById<TextView>(R.id.tvHlDotted)

        val cardLaser = view.findViewById<View>(R.id.cardHlLaser)
        val ivLaser = view.findViewById<ImageView>(R.id.ivHlLaser)
        val tvLaser = view.findViewById<TextView>(R.id.tvHlLaser)

        val cardColor = view.findViewById<View>(R.id.cardHlColor)
        val viewColorDot = view.findViewById<View>(R.id.viewHlColorDot)

        val dotContainers = listOf(
            view.findViewById<FrameLayout>(R.id.dotContainer1),
            view.findViewById<FrameLayout>(R.id.dotContainer2),
            view.findViewById<FrameLayout>(R.id.dotContainer3),
            view.findViewById<FrameLayout>(R.id.dotContainer4),
            view.findViewById<FrameLayout>(R.id.dotContainer5),
            view.findViewById<FrameLayout>(R.id.dotContainer6)
        )
        val dotRings = listOf(
            view.findViewById<View>(R.id.dotRing1),
            view.findViewById<View>(R.id.dotRing2),
            view.findViewById<View>(R.id.dotRing3),
            view.findViewById<View>(R.id.dotRing4),
            view.findViewById<View>(R.id.dotRing5),
            view.findViewById<View>(R.id.dotRing6)
        )
        val dotInners = listOf(
            view.findViewById<View>(R.id.dotInner1),
            view.findViewById<View>(R.id.dotInner2),
            view.findViewById<View>(R.id.dotInner3),
            view.findViewById<View>(R.id.dotInner4),
            view.findViewById<View>(R.id.dotInner5),
            view.findViewById<View>(R.id.dotInner6)
        )

        val hlSizes = listOf(12f, 18f, 28f, 40f, 56f, 75f)
        val laserSizes = listOf(6f, 10f, 14f, 20f, 28f, 38f)

        fun isLaser() = targetCanvas.toolState.toolType == ToolType.LASER_PEN

        fun updateColorDotUI() {
            val color = if (isLaser()) targetCanvas.toolState.laserColor else targetCanvas.toolState.highlighterColor
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                setStroke((1.5f * dm.density).toInt(), Color.parseColor("#94A3B8"))
            }
            viewColorDot?.background = bg
        }

        fun updateDotUI(selectedIdx: Int) {
            val sizes = if (isLaser()) laserSizes else hlSizes
            val thickness = sizes[selectedIdx.coerceIn(0, sizes.size - 1)]
            if (isLaser()) {
                targetCanvas.toolState.laserWidth = thickness
            } else {
                targetCanvas.toolState.highlighterWidth = thickness
            }

            val activeGreen = Color.parseColor("#22C55E")
            val activeGreenTint = Color.parseColor("#132B20")
            val inactiveRingColor = Color.parseColor("#2A3245")
            val inactiveRingFill = Color.parseColor("#181E2E")
            val inactiveDotColor = Color.parseColor("#E2E8F0")

            for (i in dotContainers.indices) {
                val isSelected = (i == selectedIdx)
                val ringBg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (isSelected) {
                        setColor(activeGreenTint)
                        setStroke((1.5f * dm.density).toInt(), activeGreen)
                    } else {
                        setColor(inactiveRingFill)
                        setStroke((1f * dm.density).toInt(), inactiveRingColor)
                    }
                }
                dotRings[i].background = ringBg

                val innerBg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (isSelected) activeGreen else inactiveDotColor)
                }
                dotInners[i].background = innerBg
            }
            zoneHolder.updateButtonStates()
        }

        fun updateModeUI() {
            val laser = isLaser()
            val style = targetCanvas.toolState.highlighterStyle

            val activeGreen = Color.parseColor("#22C55E")
            val inactiveIcon = Color.parseColor("#94A3B8")
            val inactiveText = Color.parseColor("#CBD5E1")

            val selectedBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 8f * dm.density
                setColor(Color.parseColor("#132B20"))
                setStroke((1.5f * dm.density).toInt(), activeGreen)
            }

            fun unselectedBg() = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 8f * dm.density
                setColor(Color.TRANSPARENT)
            }

            val isSimpleSelected = !laser && style == PenStyle.NORMAL
            cardSimple?.background = if (isSimpleSelected) selectedBg else unselectedBg()
            ivSimple?.setColorFilter(if (isSimpleSelected) activeGreen else inactiveIcon)
            tvSimple?.setTextColor(if (isSimpleSelected) activeGreen else inactiveText)
            tvSimple?.setTypeface(null, if (isSimpleSelected) Typeface.BOLD else Typeface.NORMAL)

            val isWavySelected = !laser && style == PenStyle.WAVY
            cardWavy?.background = if (isWavySelected) selectedBg else unselectedBg()
            ivWavy?.setColorFilter(if (isWavySelected) activeGreen else inactiveIcon)
            tvWavy?.setTextColor(if (isWavySelected) activeGreen else inactiveText)
            tvWavy?.setTypeface(null, if (isWavySelected) Typeface.BOLD else Typeface.NORMAL)

            val isDottedSelected = !laser && style == PenStyle.DOTTED
            cardDotted?.background = if (isDottedSelected) selectedBg else unselectedBg()
            ivDotted?.setColorFilter(if (isDottedSelected) activeGreen else inactiveIcon)
            tvDotted?.setTextColor(if (isDottedSelected) activeGreen else inactiveText)
            tvDotted?.setTypeface(null, if (isDottedSelected) Typeface.BOLD else Typeface.NORMAL)

            cardLaser?.background = if (laser) selectedBg else unselectedBg()
            ivLaser?.setColorFilter(if (laser) activeGreen else inactiveIcon)
            tvLaser?.setTextColor(if (laser) activeGreen else inactiveText)
            tvLaser?.setTypeface(null, if (laser) Typeface.BOLD else Typeface.NORMAL)

            updateColorDotUI()

            val currentWidth = if (laser) targetCanvas.toolState.laserWidth else targetCanvas.toolState.highlighterWidth
            val sizes = if (laser) laserSizes else hlSizes
            val idx = sizes.indices.minByOrNull { kotlin.math.abs(sizes[it] - currentWidth) } ?: 2
            updateDotUI(idx)

            zoneHolder.updateButtonStates()
        }

        updateModeUI()

        cardSimple?.setOnClickListener {
            targetCanvas.toolState.toolType = ToolType.HIGHLIGHTER
            targetCanvas.toolState.highlighterStyle = PenStyle.NORMAL
            updateModeUI()
        }

        cardWavy?.setOnClickListener {
            targetCanvas.toolState.toolType = ToolType.HIGHLIGHTER
            targetCanvas.toolState.highlighterStyle = PenStyle.WAVY
            updateModeUI()
        }

        cardDotted?.setOnClickListener {
            targetCanvas.toolState.toolType = ToolType.HIGHLIGHTER
            targetCanvas.toolState.highlighterStyle = PenStyle.DOTTED
            updateModeUI()
        }

        cardLaser?.setOnClickListener {
            targetCanvas.toolState.toolType = ToolType.LASER_PEN
            updateModeUI()
        }

        cardColor?.setOnClickListener {
            val laser = isLaser()
            val currentColor = if (laser) targetCanvas.toolState.laserColor else targetCanvas.toolState.highlighterColor
            val title = if (laser) "Laser Color" else "Highlighter Color"
            val loc = IntArray(2)
            cardColor.getLocationOnScreen(loc)
            val anchorX = if (loc[0] > 0) loc[0] + cardColor.width / 2 else null
            hide()
            splitBoardContainer.onCustomColorWheelRequested?.invoke(currentColor, title, anchorX) { pickedColor ->
                if (laser) {
                    targetCanvas.toolState.laserColor = pickedColor
                } else {
                    targetCanvas.toolState.highlighterColor = pickedColor
                }
                updateColorDotUI()
                zoneHolder.updateButtonStates()
            }
        }

        for (i in dotContainers.indices) {
            dotContainers[i].setOnClickListener {
                updateDotUI(i)
            }
        }
    }

    private fun adaptHighlighterCustomizer(view: View, mode: SplitMode) {
        val density = view.resources.displayMetrics.density
        val config = when (mode) {
            SplitMode.SPLIT_4 -> CustomizerLayoutConfig(32, 38, 24, 2, 5, 5)
            SplitMode.SPLIT_3 -> CustomizerLayoutConfig(44, 44, 28, 3, 8, 8)
            else -> CustomizerLayoutConfig(58, 52, 34, 5, 12, 10)
        }

        val cards = listOf(R.id.cardHlSimple, R.id.cardHlWavy, R.id.cardHlDotted, R.id.cardHlLaser, R.id.cardHlColor)
        for (id in cards) {
            val c = view.findViewById<View>(id)
            val lp = c?.layoutParams as? ViewGroup.MarginLayoutParams
            if (lp != null) {
                lp.width = (config.cardW * density).toInt()
                lp.height = (config.cardH * density).toInt()
                lp.marginEnd = (config.margin * density).toInt()
                c.layoutParams = lp
            }
        }

        val dots = listOf(R.id.dotContainer1, R.id.dotContainer2, R.id.dotContainer3, R.id.dotContainer4, R.id.dotContainer5, R.id.dotContainer6)
        for (id in dots) {
            val d = view.findViewById<View>(id)
            val lp = d?.layoutParams as? ViewGroup.MarginLayoutParams
            if (lp != null) {
                lp.width = (config.dotSize * density).toInt()
                lp.height = (config.dotSize * density).toInt()
                lp.marginEnd = (config.margin * density).toInt()
                d.layoutParams = lp
            }
        }

        val inner = (view as? ViewGroup)?.getChildAt(0) as? ViewGroup
        inner?.setPadding((config.padH * density).toInt(), (config.padV * density).toInt(), (config.padH * density).toInt(), (config.padV * density).toInt())
    }

    // ==========================================
    // ERASER CUSTOMIZER
    // ==========================================
    private fun setupEraserCustomizer(view: View) {
        val dm = view.resources.displayMetrics
        val targetCanvas = zoneHolder.canvas

        val cardPixel = view.findViewById<View>(R.id.cardEraserPixel)
        val ivPixel = view.findViewById<ImageView>(R.id.ivEraserPixel)
        val tvPixel = view.findViewById<TextView>(R.id.tvEraserPixel)

        val cardElement = view.findViewById<View>(R.id.cardEraserElement)
        val ivElement = view.findViewById<ImageView>(R.id.ivEraserElement)
        val tvElement = view.findViewById<TextView>(R.id.tvEraserElement)

        val cardSelection = view.findViewById<View>(R.id.cardEraserSelection)
        val ivSelection = view.findViewById<ImageView>(R.id.ivEraserSelection)
        val tvSelection = view.findViewById<TextView>(R.id.tvEraserSelection)

        val cardClearAll = view.findViewById<View>(R.id.btnClearAllZoneStrokes)

        val dotContainers = listOf(
            view.findViewById<FrameLayout>(R.id.dotContainer1),
            view.findViewById<FrameLayout>(R.id.dotContainer2),
            view.findViewById<FrameLayout>(R.id.dotContainer3),
            view.findViewById<FrameLayout>(R.id.dotContainer4),
            view.findViewById<FrameLayout>(R.id.dotContainer5),
            view.findViewById<FrameLayout>(R.id.dotContainer6)
        )
        val dotRings = listOf(
            view.findViewById<View>(R.id.dotRing1),
            view.findViewById<View>(R.id.dotRing2),
            view.findViewById<View>(R.id.dotRing3),
            view.findViewById<View>(R.id.dotRing4),
            view.findViewById<View>(R.id.dotRing5),
            view.findViewById<View>(R.id.dotRing6)
        )
        val dotInners = listOf(
            view.findViewById<View>(R.id.dotInner1),
            view.findViewById<View>(R.id.dotInner2),
            view.findViewById<View>(R.id.dotInner3),
            view.findViewById<View>(R.id.dotInner4),
            view.findViewById<View>(R.id.dotInner5),
            view.findViewById<View>(R.id.dotInner6)
        )

        val dotSizes = floatArrayOf(10f, 20f, 35f, 50f, 75f, 100f)
        val activeGreen = Color.parseColor("#22C55E")
        val activeGreenTint = Color.parseColor("#1A22C55E")
        val inactiveRingColor = Color.parseColor("#334155")
        val inactiveRingFill = Color.parseColor("#1E293B")
        val inactiveIcon = Color.parseColor("#94A3B8")
        val inactiveText = Color.parseColor("#CBD5E1")
        val inactiveDotColor = Color.parseColor("#CBD5E1")

        fun selectedBg() = ContextCompat.getDrawable(view.context, R.drawable.bg_eraser_mode_selected)
        fun unselectedBg() = ContextCompat.getDrawable(view.context, R.drawable.bg_eraser_mode_unselected)

        fun updateModeUI(mode: EraserMode) {
            targetCanvas.toolState.eraserMode = mode
            if (mode == EraserMode.SELECTION) {
                targetCanvas.toolState.toolType = ToolType.ERASER_AREA
            } else {
                targetCanvas.toolState.toolType = ToolType.ERASER_STROKE
            }

            cardPixel.background = if (mode == EraserMode.PIXEL) selectedBg() else unselectedBg()
            ivPixel.setColorFilter(if (mode == EraserMode.PIXEL) activeGreen else inactiveIcon)
            tvPixel.setTextColor(if (mode == EraserMode.PIXEL) activeGreen else inactiveText)
            tvPixel.setTypeface(null, if (mode == EraserMode.PIXEL) Typeface.BOLD else Typeface.NORMAL)

            cardElement.background = if (mode == EraserMode.ELEMENT) selectedBg() else unselectedBg()
            ivElement.setColorFilter(if (mode == EraserMode.ELEMENT) activeGreen else inactiveIcon)
            tvElement.setTextColor(if (mode == EraserMode.ELEMENT) activeGreen else inactiveText)
            tvElement.setTypeface(null, if (mode == EraserMode.ELEMENT) Typeface.BOLD else Typeface.NORMAL)

            cardSelection?.background = if (mode == EraserMode.SELECTION) selectedBg() else unselectedBg()
            ivSelection?.setColorFilter(if (mode == EraserMode.SELECTION) activeGreen else inactiveIcon)
            tvSelection?.setTextColor(if (mode == EraserMode.SELECTION) activeGreen else inactiveText)
            tvSelection?.setTypeface(null, if (mode == EraserMode.SELECTION) Typeface.BOLD else Typeface.NORMAL)

            zoneHolder.updateButtonStates()
        }

        fun updateDotUI(selectedIdx: Int) {
            targetCanvas.toolState.strokeWidth = dotSizes[selectedIdx]

            for (i in dotContainers.indices) {
                val isSelected = (i == selectedIdx)
                val ringBg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (isSelected) activeGreenTint else inactiveRingFill)
                    if (isSelected) {
                        setStroke((1.5f * dm.density).toInt(), activeGreen)
                    } else {
                        setStroke((1f * dm.density).toInt(), inactiveRingColor)
                    }
                }
                dotRings[i].background = ringBg

                val innerBg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (isSelected) activeGreen else inactiveDotColor)
                }
                dotInners[i].background = innerBg
            }
            zoneHolder.updateButtonStates()
        }

        updateModeUI(targetCanvas.toolState.eraserMode)
        val initialIdx = dotSizes.indices.minByOrNull { kotlin.math.abs(dotSizes[it] - targetCanvas.toolState.strokeWidth) } ?: 2
        updateDotUI(initialIdx)

        cardPixel.setOnClickListener { updateModeUI(EraserMode.PIXEL) }
        cardElement.setOnClickListener { updateModeUI(EraserMode.ELEMENT) }
        cardSelection?.setOnClickListener { updateModeUI(EraserMode.SELECTION) }

        cardClearAll.setOnClickListener {
            targetCanvas.clearCanvas()
            hide()
        }

        for (i in dotContainers.indices) {
            dotContainers[i].setOnClickListener { updateDotUI(i) }
        }
    }

    private fun adaptEraserCustomizer(view: View, mode: SplitMode) {
        val density = view.resources.displayMetrics.density
        val config = when (mode) {
            SplitMode.SPLIT_4 -> CustomizerLayoutConfig(48, 42, 24, 3, 6, 6)
            SplitMode.SPLIT_3 -> CustomizerLayoutConfig(52, 46, 28, 4, 8, 8)
            else -> CustomizerLayoutConfig(62, 52, 34, 6, 12, 10)
        }

        val lassoCard = view.findViewById<View>(R.id.cardEraserSelection)
        lassoCard?.visibility = if (mode == SplitMode.SPLIT_4) View.GONE else View.VISIBLE

        val cards = listOf(R.id.cardEraserPixel, R.id.cardEraserElement, R.id.btnClearAllZoneStrokes)
        for (id in cards) {
            val c = view.findViewById<View>(id)
            val lp = c?.layoutParams as? ViewGroup.MarginLayoutParams
            if (lp != null) {
                lp.width = (config.cardW * density).toInt()
                lp.height = (config.cardH * density).toInt()
                lp.marginEnd = (config.margin * density).toInt()
                c.layoutParams = lp
            }
        }

        val dots = listOf(R.id.dotContainer1, R.id.dotContainer2, R.id.dotContainer3, R.id.dotContainer4, R.id.dotContainer5, R.id.dotContainer6)
        for (id in dots) {
            val d = view.findViewById<View>(id)
            val lp = d?.layoutParams as? ViewGroup.MarginLayoutParams
            if (lp != null) {
                lp.width = (config.dotSize * density).toInt()
                lp.height = (config.dotSize * density).toInt()
                lp.marginEnd = (config.margin * density).toInt()
                d.layoutParams = lp
            }
        }

        val inner = (view as? ViewGroup)?.getChildAt(0) as? ViewGroup
        inner?.setPadding((config.padH * density).toInt(), (config.padV * density).toInt(), (config.padH * density).toInt(), (config.padV * density).toInt())
    }

    // ==========================================
    // COLOR PICKER CUSTOMIZER
    // ==========================================
    private fun setupColorPickerCustomizer(view: View) {
        val dm = view.resources.displayMetrics
        val targetCanvas = zoneHolder.canvas

        val swatchContainers = listOf(
            view.findViewById<FrameLayout>(R.id.swatchContainer1),
            view.findViewById<FrameLayout>(R.id.swatchContainer2),
            view.findViewById<FrameLayout>(R.id.swatchContainer3),
            view.findViewById<FrameLayout>(R.id.swatchContainer4),
            view.findViewById<FrameLayout>(R.id.swatchContainer5),
            view.findViewById<FrameLayout>(R.id.swatchContainer6),
            view.findViewById<FrameLayout>(R.id.swatchContainer7),
            view.findViewById<FrameLayout>(R.id.swatchContainer8),
            view.findViewById<FrameLayout>(R.id.swatchContainer9),
            view.findViewById<FrameLayout>(R.id.swatchContainer10),
            view.findViewById<FrameLayout>(R.id.swatchContainer11),
            view.findViewById<FrameLayout>(R.id.swatchContainer12),
            view.findViewById<FrameLayout>(R.id.swatchContainer13)
        )

        val swatchRings = listOf(
            view.findViewById<View>(R.id.swatchRing1),
            view.findViewById<View>(R.id.swatchRing2),
            view.findViewById<View>(R.id.swatchRing3),
            view.findViewById<View>(R.id.swatchRing4),
            view.findViewById<View>(R.id.swatchRing5),
            view.findViewById<View>(R.id.swatchRing6),
            view.findViewById<View>(R.id.swatchRing7),
            view.findViewById<View>(R.id.swatchRing8),
            view.findViewById<View>(R.id.swatchRing9),
            view.findViewById<View>(R.id.swatchRing10),
            view.findViewById<View>(R.id.swatchRing11),
            view.findViewById<View>(R.id.swatchRing12),
            view.findViewById<View>(R.id.swatchRing13)
        )

        val swatchInners = listOf(
            view.findViewById<View>(R.id.swatchInner1),
            view.findViewById<View>(R.id.swatchInner2),
            view.findViewById<View>(R.id.swatchInner3),
            view.findViewById<View>(R.id.swatchInner4),
            view.findViewById<View>(R.id.swatchInner5),
            view.findViewById<View>(R.id.swatchInner6),
            view.findViewById<View>(R.id.swatchInner7),
            view.findViewById<View>(R.id.swatchInner8),
            view.findViewById<View>(R.id.swatchInner9),
            view.findViewById<View>(R.id.swatchInner10),
            view.findViewById<View>(R.id.swatchInner11),
            view.findViewById<View>(R.id.swatchInner12),
            view.findViewById<View>(R.id.swatchInner13)
        )

        val btnWheel = view.findViewById<FrameLayout>(R.id.btnCustomWheelShortcut)
        val wheelRing = view.findViewById<View>(R.id.wheelRing)

        val paletteColors = listOf(
            Color.WHITE,
            Color.parseColor("#EF4444"), // Red
            Color.parseColor("#F97316"), // Orange
            Color.parseColor("#EAB308"), // Yellow
            Color.parseColor("#10B981"), // Green
            Color.parseColor("#06B6D4"), // Cyan
            Color.parseColor("#3B82F6"), // Blue
            Color.parseColor("#8B5CF6"), // Purple
            Color.parseColor("#EC4899"), // Pink
            Color.parseColor("#14B8A6"), // Teal
            Color.parseColor("#F59E0B"), // Amber
            Color.parseColor("#64748B"), // Slate Gray
            Color.BLACK
        )

        for (i in swatchInners.indices) {
            val c = paletteColors[i]
            val gd = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(c)
                if (c == Color.WHITE) {
                    setStroke((1f * dm.density).toInt(), Color.parseColor("#94A3B8"))
                }
            }
            swatchInners[i].background = gd
        }

        val activeGreen = Color.parseColor("#22C55E")
        val activeGreenTint = Color.parseColor("#1A22C55E")
        val inactiveRingColor = Color.parseColor("#334155")
        val inactiveRingFill = Color.parseColor("#1E293B")

        fun updateUI() {
            val curColor = targetCanvas.toolState.color
            var matchedPreset = false

            for (i in swatchContainers.indices) {
                val isSelected = (curColor == paletteColors[i])
                if (isSelected) matchedPreset = true

                val ringBg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (isSelected) {
                        setColor(activeGreenTint)
                        setStroke((1.5f * dm.density).toInt(), activeGreen)
                    } else {
                        setColor(inactiveRingFill)
                        setStroke((1f * dm.density).toInt(), inactiveRingColor)
                    }
                }
                swatchRings[i].background = ringBg
            }

            val wheelRingBg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                if (!matchedPreset) {
                    setColor(activeGreenTint)
                    setStroke((1.5f * dm.density).toInt(), activeGreen)
                } else {
                    setColor(inactiveRingFill)
                    setStroke((1f * dm.density).toInt(), inactiveRingColor)
                }
            }
            wheelRing?.background = wheelRingBg
            zoneHolder.updateButtonStates()
        }

        updateUI()

        for (i in swatchContainers.indices) {
            swatchContainers[i].setOnClickListener {
                targetCanvas.toolState.color = paletteColors[i]
                updateUI()
            }
        }

        btnWheel?.setOnClickListener {
            val loc = IntArray(2)
            btnWheel.getLocationOnScreen(loc)
            val anchorX = if (loc[0] > 0) loc[0] + btnWheel.width / 2 else null
            hide()
            splitBoardContainer.onCustomColorWheelRequested?.invoke(targetCanvas.toolState.color, "Pen Color", anchorX) { pickedColor ->
                targetCanvas.toolState.color = pickedColor
                updateUI()
            }
        }
    }

    private fun adaptColorPickerCustomizer(view: View, mode: SplitMode) {
        val density = view.resources.displayMetrics.density
        val config = when (mode) {
            SplitMode.SPLIT_4 -> CustomizerLayoutConfig(20, 20, 20, 2, 5, 5)
            SplitMode.SPLIT_3 -> CustomizerLayoutConfig(26, 26, 26, 3, 8, 8)
            else -> CustomizerLayoutConfig(34, 34, 34, 5, 12, 10)
        }

        for (i in 1..13) {
            val id = view.resources.getIdentifier("swatchContainer$i", "id", view.context.packageName)
            if (id != 0) {
                val s = view.findViewById<View>(id)
                val lp = s?.layoutParams as? ViewGroup.MarginLayoutParams
                if (lp != null) {
                    lp.width = (config.cardW * density).toInt()
                    lp.height = (config.cardH * density).toInt()
                    lp.marginEnd = (config.margin * density).toInt()
                    s.layoutParams = lp
                }
            }
        }

        val btnWheel = view.findViewById<View>(R.id.btnCustomWheelShortcut)
        val wheelLp = btnWheel?.layoutParams as? ViewGroup.MarginLayoutParams
        if (wheelLp != null) {
            wheelLp.width = (config.cardW * density).toInt()
            wheelLp.height = (config.cardH * density).toInt()
            wheelLp.marginEnd = (config.margin * density).toInt()
            btnWheel.layoutParams = wheelLp
        }

        val inner = (view as? ViewGroup)?.getChildAt(0) as? ViewGroup
        inner?.setPadding((config.padH * density).toInt(), (config.padV * density).toInt(), (config.padH * density).toInt(), (config.padV * density).toInt())
    }
}
