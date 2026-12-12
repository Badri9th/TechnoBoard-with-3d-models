package com.techno.whiteboard.pdf

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.techno.whiteboard.R
import com.techno.whiteboard.ui.UiScaleHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Interactive "Import pages" modal dialog matching smartboard/canvas document import:
 * supports selecting All/None or page ranges ("1-3, 5"), horizontal page previews,
 * Arrange mode (In a row / In a grid / Stacked), Quality (Standard / High / Maximum),
 * and an optional "Open PDF Reader" shortcut for PDFs.
 */
class ImportPagesDialog(
    context: Context,
    private val session: DocumentImportSession,
    private val onImportPages: (List<Bitmap>, ImportArrangeMode) -> Unit,
    private val onOpenPdfReader: (() -> Unit)? = null
) : Dialog(context) {

    private val dialogJob = Job()
    private val scope = CoroutineScope(Dispatchers.Main + dialogJob)

    private val totalPages = session.pageCount
    private val selectedPages = linkedSetOf<Int>().apply {
        for (p in 1..totalPages) add(p)
    }
    private val previewCache = mutableMapOf<Int, Bitmap>()

    private var arrangeMode = ImportArrangeMode.ROW
    private var quality = ImportQuality.HIGH
    private var suppressRangeWatcher = false

    private lateinit var tvSubtitle: TextView
    private lateinit var btnAll: TextView
    private lateinit var btnNone: TextView
    private lateinit var etPageRange: EditText
    private lateinit var tvSelectedCount: TextView
    private lateinit var rvThumbs: RecyclerView
    private lateinit var pbThumbsLoading: ProgressBar

    private lateinit var btnArrangeRow: TextView
    private lateinit var btnArrangeGrid: TextView
    private lateinit var btnArrangeStacked: TextView

    private lateinit var btnQualityStandard: TextView
    private lateinit var btnQualityHigh: TextView
    private lateinit var btnQualityMaximum: TextView
    private lateinit var tvQualityInfo: TextView

    private lateinit var btnOpenReader: TextView
    private lateinit var btnCancel: TextView
    private lateinit var btnConfirm: TextView

    private lateinit var thumbAdapter: ThumbAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(R.layout.dialog_import_pages)
        window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setCanceledOnTouchOutside(true)

        initViews()
        setupListeners()
        syncSelectionUi(updateEditText = true)
        updateArrangeUi()
        updateQualityUi()
        loadThumbnails()
    }

    override fun show() {
        super.show()
        UiScaleHelper.applyDialogRootZoom(this)
    }

    override fun onStop() {
        super.onStop()
        dialogJob.cancel()
    }

    private fun initViews() {
        tvSubtitle = findViewById(R.id.tvImportPagesSubtitle)
        btnAll = findViewById(R.id.btnImportAll)
        btnNone = findViewById(R.id.btnImportNone)
        etPageRange = findViewById(R.id.etImportPageRange)
        tvSelectedCount = findViewById(R.id.tvImportSelectedCount)
        rvThumbs = findViewById(R.id.rvImportPageThumbs)
        pbThumbsLoading = findViewById(R.id.pbImportThumbsLoading)

        btnArrangeRow = findViewById(R.id.btnArrangeRow)
        btnArrangeGrid = findViewById(R.id.btnArrangeGrid)
        btnArrangeStacked = findViewById(R.id.btnArrangeStacked)

        btnQualityStandard = findViewById(R.id.btnQualityStandard)
        btnQualityHigh = findViewById(R.id.btnQualityHigh)
        btnQualityMaximum = findViewById(R.id.btnQualityMaximum)
        tvQualityInfo = findViewById(R.id.tvImportQualityInfo)

        btnOpenReader = findViewById(R.id.btnImportOpenReader)
        btnCancel = findViewById(R.id.btnImportCancel)
        btnConfirm = findViewById(R.id.btnImportConfirm)

        val unit = if (totalPages == 1) "page" else "pages"
        tvSubtitle.text = "${session.fileName} — $totalPages $unit. Each page comes in as its own object you can move, resize and annotate separately."

        btnOpenReader.visibility = if (session.format == DocumentFormat.PDF && onOpenPdfReader != null) {
            View.VISIBLE
        } else {
            View.GONE
        }

        thumbAdapter = ThumbAdapter()
        rvThumbs.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
        rvThumbs.adapter = thumbAdapter
    }

    private fun setupListeners() {
        btnAll.setOnClickListener {
            selectedPages.clear()
            for (p in 1..totalPages) selectedPages.add(p)
            syncSelectionUi(updateEditText = true)
            thumbAdapter.notifyDataSetChanged()
        }

        btnNone.setOnClickListener {
            selectedPages.clear()
            syncSelectionUi(updateEditText = true)
            thumbAdapter.notifyDataSetChanged()
        }

        etPageRange.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                if (suppressRangeWatcher) return
                val parsed = DocumentImportParser.parsePageRangeExpression(s?.toString().orEmpty(), totalPages)
                selectedPages.clear()
                selectedPages.addAll(parsed)
                syncSelectionUi(updateEditText = false)
                thumbAdapter.notifyDataSetChanged()
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        })

        btnArrangeRow.setOnClickListener { arrangeMode = ImportArrangeMode.ROW; updateArrangeUi() }
        btnArrangeGrid.setOnClickListener { arrangeMode = ImportArrangeMode.GRID; updateArrangeUi() }
        btnArrangeStacked.setOnClickListener { arrangeMode = ImportArrangeMode.STACKED; updateArrangeUi() }

        btnQualityStandard.setOnClickListener { quality = ImportQuality.STANDARD; updateQualityUi() }
        btnQualityHigh.setOnClickListener { quality = ImportQuality.HIGH; updateQualityUi() }
        btnQualityMaximum.setOnClickListener { quality = ImportQuality.MAXIMUM; updateQualityUi() }

        btnOpenReader.setOnClickListener {
            dismiss()
            onOpenPdfReader?.invoke()
        }

        btnCancel.setOnClickListener {
            session.close()
            dismiss()
        }

        btnConfirm.setOnClickListener {
            if (selectedPages.isEmpty()) return@setOnClickListener
            btnConfirm.isEnabled = false
            btnConfirm.text = "Importing..."
            val orderedPages = selectedPages.sorted()
            val chosenQuality = quality
            val chosenArrange = arrangeMode
            scope.launch {
                val bitmaps = mutableListOf<Bitmap>()
                for (p in orderedPages) {
                    session.renderPageAtQuality(p, chosenQuality)?.let { bitmaps.add(it) }
                }
                session.close()
                if (bitmaps.isNotEmpty()) {
                    onImportPages(bitmaps, chosenArrange)
                }
                dismiss()
            }
        }
    }

    private fun loadThumbnails() {
        pbThumbsLoading.visibility = View.VISIBLE
        scope.launch {
            for (p in 1..totalPages) {
                val preview = session.renderThumbnail(p, thumbWidth = 220)
                if (preview != null) {
                    previewCache[p] = preview.thumbnail
                    thumbAdapter.notifyItemChanged(p - 1)
                }
                if (p == 1) pbThumbsLoading.visibility = View.GONE
            }
            pbThumbsLoading.visibility = View.GONE
        }
    }

    private fun syncSelectionUi(updateEditText: Boolean) {
        val count = selectedPages.size
        tvSelectedCount.text = "$count of $totalPages selected"
        val unit = if (count == 1) "page" else "pages"
        btnConfirm.text = if (count > 0) "Import $count $unit" else "Select pages"
        btnConfirm.alpha = if (count > 0) 1.0f else 0.45f
        btnConfirm.isEnabled = count > 0

        if (updateEditText) {
            suppressRangeWatcher = true
            etPageRange.setText(DocumentImportParser.formatPageRangeExpression(selectedPages))
            suppressRangeWatcher = false
        }
        updateQualityUi()
    }

    private fun stylePill(btn: TextView, selected: Boolean) {
        if (selected) {
            btn.setBackgroundResource(R.drawable.bg_pill_button)
            btn.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#3B82F6"))
            btn.setTextColor(Color.WHITE)
        } else {
            btn.setBackgroundResource(R.drawable.bg_eraser_mode_unselected)
            btn.backgroundTintList = null
            btn.setTextColor(Color.parseColor("#CBD5E1"))
        }
    }

    private fun updateArrangeUi() {
        stylePill(btnArrangeRow, arrangeMode == ImportArrangeMode.ROW)
        stylePill(btnArrangeGrid, arrangeMode == ImportArrangeMode.GRID)
        stylePill(btnArrangeStacked, arrangeMode == ImportArrangeMode.STACKED)
    }

    private fun updateQualityUi() {
        stylePill(btnQualityStandard, quality == ImportQuality.STANDARD)
        stylePill(btnQualityHigh, quality == ImportQuality.HIGH)
        stylePill(btnQualityMaximum, quality == ImportQuality.MAXIMUM)

        val estMbPerPage = when (quality) {
            ImportQuality.STANDARD -> 1.1f
            ImportQuality.HIGH -> 2.3f
            ImportQuality.MAXIMUM -> 4.0f
        }
        val totalEst = (selectedPages.size.coerceAtLeast(1) * estMbPerPage).toInt().coerceAtLeast(1)
        tvQualityInfo.text = "${quality.dpi} dpi · about $totalEst MB on the board"
    }

    private inner class ThumbAdapter : RecyclerView.Adapter<ThumbAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val root: FrameLayout = view.findViewById(R.id.flPageThumbRoot)
            val ivThumb: ImageView = view.findViewById(R.id.ivPageThumb)
            val tvNum: TextView = view.findViewById(R.id.tvPageThumbNum)
            val ivCheck: ImageView = view.findViewById(R.id.ivPageThumbCheck)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_import_page_thumb, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val pageNum = position + 1
            val isSelected = selectedPages.contains(pageNum)
            holder.tvNum.text = pageNum.toString()
            holder.ivCheck.visibility = if (isSelected) View.VISIBLE else View.GONE
            holder.root.setBackgroundResource(
                if (isSelected) R.drawable.bg_eraser_mode_selected else R.drawable.bg_eraser_mode_unselected
            )
            holder.root.alpha = if (isSelected) 1.0f else 0.65f

            val bmp = previewCache[pageNum]
            holder.ivThumb.setImageBitmap(bmp)

            holder.root.setOnClickListener {
                if (selectedPages.contains(pageNum)) {
                    selectedPages.remove(pageNum)
                } else {
                    selectedPages.add(pageNum)
                }
                syncSelectionUi(updateEditText = true)
                notifyItemChanged(position)
            }
        }

        override fun getItemCount(): Int = totalPages
    }
}
