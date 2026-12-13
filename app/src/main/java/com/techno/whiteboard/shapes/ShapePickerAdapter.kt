package com.techno.whiteboard.shapes

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ShapePickerAdapter(
    private var items: List<ShapeCatalogItem>,
    private var selectedId: String?,
    private val onSelect: (ShapeCatalogItem) -> Unit
) : RecyclerView.Adapter<ShapePickerAdapter.VH>() {

    class VH(
        val card: LinearLayout,
        val thumb: ShapeThumbnailView,
        val label: TextView
    ) : RecyclerView.ViewHolder(card)

    fun submitList(newItems: List<ShapeCatalogItem>, newSelectedId: String?) {
        items = newItems
        selectedId = newSelectedId
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val dm = ctx.resources.displayMetrics
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (50 * dm.density).toInt()
            ).apply {
                val m = (2.5f * dm.density).toInt()
                setMargins(m, m, m, m)
            }
            val p = (3 * dm.density).toInt()
            setPadding(p, p, p, p)
        }
        val thumb = ShapeThumbnailView(ctx, "RECTANGLE").apply {
            layoutParams = LinearLayout.LayoutParams(
                (26 * dm.density).toInt(),
                (20 * dm.density).toInt()
            )
        }
        val label = TextView(ctx).apply {
            textSize = 9.5f
            maxLines = 1
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (2 * dm.density).toInt()
            }
        }
        card.addView(thumb)
        card.addView(label)
        return VH(card, thumb, label)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        val isSelected = item.id == selectedId
        val dm = holder.card.resources.displayMetrics
        val activeGreen = Color.parseColor("#22C55E")
        val inactiveColor = Color.parseColor("#94A3B8")

        holder.card.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 8f * dm.density
            if (isSelected) {
                setColor(Color.parseColor("#132B20"))
                setStroke((1.5f * dm.density).toInt(), activeGreen)
            } else {
                setColor(Color.parseColor("#232938"))
            }
        }
        holder.thumb.setShape(item.customShapeId ?: item.id, if (isSelected) activeGreen else inactiveColor)
        holder.label.text = item.label
        holder.label.setTextColor(if (isSelected) activeGreen else Color.parseColor("#CBD5E1"))
        holder.label.setTypeface(null, if (isSelected) Typeface.BOLD else Typeface.NORMAL)

        holder.card.setOnClickListener {
            selectedId = item.id
            notifyDataSetChanged()
            onSelect(item)
        }
    }

    override fun getItemCount(): Int = items.size
}
