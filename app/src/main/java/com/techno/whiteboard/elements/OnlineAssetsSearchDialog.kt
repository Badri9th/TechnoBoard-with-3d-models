package com.techno.whiteboard.elements

import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.techno.whiteboard.R
import com.techno.whiteboard.ui.UiScaleHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class OnlineAssetMode {
    SVG_ICONS,
    EXCALIDRAW_PACKS
}

/**
 * Right-side docked online asset browser (matching the Sketchfab 3D Models drawer) supporting:
 * 1. SVG Repo icon search + automatic Iconify fallback with 1-click high-res canvas insert.
 * 2. Excalidraw community packs search (libraries.excalidraw.com) with 1-click download,
 *    automatic local library import, and immediate inline element browsing/insertion.
 */
class OnlineAssetsSearchDialog(
    context: Context,
    initialMode: OnlineAssetMode = OnlineAssetMode.SVG_ICONS,
    private val isDarkCanvasProvider: () -> Boolean,
    private val onInsertBitmap: (Bitmap, String) -> Unit,
    private val onPackImported: ((String) -> Unit)? = null
) : Dialog(context) {

    private var currentMode: OnlineAssetMode = initialMode
    private var svgSource: SvgIconSource = SvgIconSource.AUTO

    private lateinit var btnBackToPacks: ImageButton
    private lateinit var tvDrawerTitle: TextView
    private lateinit var btnModeSvg: TextView
    private lateinit var btnModeExcalidraw: TextView
    private lateinit var btnCloseDrawer: ImageButton
    private lateinit var etAssetSearch: EditText
    private lateinit var btnClearAssetSearch: ImageButton
    private lateinit var btnSvgSourceToggle: TextView
    private lateinit var llAssetQuickChips: LinearLayout
    private lateinit var tvDrawerStatus: TextView
    private lateinit var llAssetEmptyState: LinearLayout
    private lateinit var tvEmptyTitle: TextView
    private lateinit var tvEmptySubtitle: TextView
    private lateinit var pbAssetLoading: ProgressBar
    private lateinit var rvAssetResults: RecyclerView

    private val dialogJob = Job()
    private val scope = CoroutineScope(Dispatchers.Main + dialogJob)
    private var activeJob: Job? = null

    private val svgResults = mutableListOf<OnlineSvgIcon>()
    private val fullCatalog = mutableListOf<OnlineExcalidrawPack>()
    private val filteredPacks = mutableListOf<OnlineExcalidrawPack>()
    private val openedPackItems = mutableListOf<ElementItem>()
    private var openedPackName: String? = null
    private var downloadingPackId: String? = null

    private sealed class DrawerRow {
        data class SvgItem(val icon: OnlineSvgIcon) : DrawerRow()
        data class ExcalidrawPack(val pack: OnlineExcalidrawPack) : DrawerRow()
        data class PackElement(val item: ElementItem) : DrawerRow()
    }

    private val displayRows = mutableListOf<DrawerRow>()
    private lateinit var adapter: DrawerAdapter
    private var activeExcalidrawChip: String = "Recent"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(R.layout.dialog_online_assets)

        setupWindow()
        initViews()
        setupListeners()
        switchMode(currentMode)
    }

    override fun onStop() {
        super.onStop()
        dialogJob.cancel()
    }

    private fun setupWindow() {
        val win = window ?: return
        win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        win.setGravity(Gravity.END or Gravity.CENTER_VERTICAL)
        win.setDimAmount(0f)
        win.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        win.setFlags(
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        )

        val dm = context.resources.displayMetrics
        val responsiveScale = UiScaleHelper.computeResponsiveScale(context)
        val width = (400 * dm.density * responsiveScale).toInt()
            .coerceIn((340 * dm.density).toInt(), (dm.widthPixels * 0.48f).toInt())
        val height = (dm.heightPixels * 0.86f).toInt()
        win.setLayout(width, height)
    }

    private fun initViews() {
        btnBackToPacks = findViewById(R.id.btnBackToPacks)
        tvDrawerTitle = findViewById(R.id.tvDrawerTitle)
        btnModeSvg = findViewById(R.id.btnModeSvg)
        btnModeExcalidraw = findViewById(R.id.btnModeExcalidraw)
        btnCloseDrawer = findViewById(R.id.btnCloseDrawer)
        etAssetSearch = findViewById(R.id.etAssetSearch)
        btnClearAssetSearch = findViewById(R.id.btnClearAssetSearch)
        btnSvgSourceToggle = findViewById(R.id.btnSvgSourceToggle)
        llAssetQuickChips = findViewById(R.id.llAssetQuickChips)
        tvDrawerStatus = findViewById(R.id.tvDrawerStatus)
        llAssetEmptyState = findViewById(R.id.llAssetEmptyState)
        tvEmptyTitle = findViewById(R.id.tvEmptyTitle)
        tvEmptySubtitle = findViewById(R.id.tvEmptySubtitle)
        pbAssetLoading = findViewById(R.id.pbAssetLoading)
        rvAssetResults = findViewById(R.id.rvAssetResults)

        adapter = DrawerAdapter(displayRows)
        rvAssetResults.layoutManager = GridLayoutManager(context, 2)
        rvAssetResults.adapter = adapter
    }

    private fun setupListeners() {
        btnCloseDrawer.setOnClickListener { dismiss() }

        btnBackToPacks.setOnClickListener {
            openedPackName = null
            openedPackItems.clear()
            updateHeaderAndChips()
            renderPackRows()
        }

        btnModeSvg.setOnClickListener {
            if (currentMode != OnlineAssetMode.SVG_ICONS) switchMode(OnlineAssetMode.SVG_ICONS)
        }
        btnModeExcalidraw.setOnClickListener {
            if (currentMode != OnlineAssetMode.EXCALIDRAW_PACKS) switchMode(OnlineAssetMode.EXCALIDRAW_PACKS)
        }

        btnSvgSourceToggle.setOnClickListener {
            svgSource = when (svgSource) {
                SvgIconSource.AUTO -> SvgIconSource.SVGREPO
                SvgIconSource.SVGREPO -> SvgIconSource.ICONIFY
                SvgIconSource.ICONIFY -> SvgIconSource.AUTO
            }
            updateSvgSourceBadge()
            val q = etAssetSearch.text.toString().trim().ifEmpty { "education" }
            performSearch(q)
        }

        btnClearAssetSearch.setOnClickListener {
            etAssetSearch.setText("")
            btnClearAssetSearch.visibility = View.GONE
            if (currentMode == OnlineAssetMode.EXCALIDRAW_PACKS && openedPackName == null) {
                filteredPacks.clear()
                filteredPacks.addAll(fullCatalog)
                renderPackRows()
            }
        }

        etAssetSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val query = s?.toString().orEmpty()
                btnClearAssetSearch.visibility = if (query.isEmpty()) View.GONE else View.VISIBLE
                if (currentMode == OnlineAssetMode.EXCALIDRAW_PACKS && openedPackName == null && fullCatalog.isNotEmpty()) {
                    filteredPacks.clear()
                    filteredPacks.addAll(ExcalidrawRegistryService.filterCatalog(fullCatalog, query))
                    renderPackRows()
                }
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        })

        etAssetSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                val q = etAssetSearch.text.toString().trim()
                if (q.isNotEmpty()) {
                    performSearch(q)
                }
                true
            } else false
        }
    }

    private fun updateSvgSourceBadge() {
        btnSvgSourceToggle.text = when (svgSource) {
            SvgIconSource.AUTO -> "Auto"
            SvgIconSource.SVGREPO -> "SVG Repo"
            SvgIconSource.ICONIFY -> "Iconify"
        }
    }

    private fun switchMode(mode: OnlineAssetMode) {
        currentMode = mode
        openedPackName = null
        openedPackItems.clear()
        etAssetSearch.setText("")
        btnClearAssetSearch.visibility = View.GONE

        if (mode == OnlineAssetMode.SVG_ICONS) {
            btnModeSvg.setBackgroundResource(R.drawable.bg_pill_button)
            btnModeSvg.backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#0284C7"))
            btnModeSvg.setTextColor(Color.WHITE)
            btnModeExcalidraw.background = null
            btnModeExcalidraw.setTextColor(Color.parseColor("#475569"))
        } else {
            btnModeExcalidraw.setBackgroundResource(R.drawable.bg_pill_button)
            btnModeExcalidraw.backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#0284C7"))
            btnModeExcalidraw.setTextColor(Color.WHITE)
            btnModeSvg.background = null
            btnModeSvg.setTextColor(Color.parseColor("#475569"))
        }

        updateHeaderAndChips()
        updateSvgSourceBadge()

        if (mode == OnlineAssetMode.SVG_ICONS) {
            if (svgResults.isEmpty()) {
                performSearch("education")
            } else {
                renderSvgRows()
            }
        } else {
            activeExcalidrawChip = "Recent"
            if (fullCatalog.isEmpty()) {
                loadExcalidrawCatalog()
            } else {
                applyExcalidrawFilterForChip("Recent")
            }
        }
    }

    private fun updateHeaderAndChips() {
        val inPackView = currentMode == OnlineAssetMode.EXCALIDRAW_PACKS && openedPackName != null
        btnBackToPacks.visibility = if (inPackView) View.VISIBLE else View.GONE
        btnSvgSourceToggle.visibility = if (currentMode == OnlineAssetMode.SVG_ICONS) View.VISIBLE else View.GONE

        tvDrawerTitle.text = when {
            inPackView -> openedPackName ?: "Pack"
            currentMode == OnlineAssetMode.SVG_ICONS -> "SVG Icons"
            else -> "Excallicon"
        }
        etAssetSearch.hint = when {
            inPackView -> "Filter items in pack..."
            currentMode == OnlineAssetMode.SVG_ICONS -> "Search SVG Repo icons..."
            else -> "Search Excalidraw packs..."
        }
        tvDrawerStatus.text = when {
            inPackView -> "Single-click any element to insert onto canvas"
            currentMode == OnlineAssetMode.SVG_ICONS -> "Single-click any SVG icon to insert onto canvas"
            else -> "Click any pack to download, import & insert elements"
        }

        buildQuickChips(inPackView)
    }

    private fun buildQuickChips(inPackView: Boolean) {
        llAssetQuickChips.removeAllViews()
        if (inPackView) {
            llAssetQuickChips.visibility = View.GONE
            return
        }
        llAssetQuickChips.visibility = View.VISIBLE
        val topics = if (currentMode == OnlineAssetMode.SVG_ICONS) {
            listOf("Education", "Science", "Arrows", "Math", "Business", "Chemistry", "Clock")
        } else {
            listOf("Recent", "All", "Architecture", "Diagrams", "Icons", "Science", "UI", "Charts", "Arrows")
        }
        val density = context.resources.displayMetrics.density
        val padH = (12 * density).toInt()
        val heightPx = (30 * density).toInt()
        val marginEnd = (6 * density).toInt()

        for (topic in topics) {
            val isSelectedChip = currentMode == OnlineAssetMode.EXCALIDRAW_PACKS && topic == activeExcalidrawChip
            val chip = TextView(context).apply {
                text = topic
                textSize = 11.5f
                setTextColor(if (isSelectedChip) Color.WHITE else Color.parseColor("#334155"))
                gravity = Gravity.CENTER
                setPadding(padH, 0, padH, 0)
                setBackgroundResource(R.drawable.bg_pill_button)
                backgroundTintList = android.content.res.ColorStateList.valueOf(
                    Color.parseColor(if (isSelectedChip) "#0284C7" else "#F1F5F9")
                )
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    heightPx
                ).apply {
                    this.marginEnd = marginEnd
                }
                setOnClickListener {
                    if (currentMode == OnlineAssetMode.EXCALIDRAW_PACKS) {
                        activeExcalidrawChip = topic
                        buildQuickChips(inPackView = false)
                        applyExcalidrawFilterForChip(topic)
                    } else {
                        etAssetSearch.setText(topic)
                        performSearch(topic)
                    }
                }
            }
            llAssetQuickChips.addView(chip)
        }
    }

    private fun performSearch(query: String) {
        if (currentMode == OnlineAssetMode.SVG_ICONS) {
            activeJob?.cancel()
            pbAssetLoading.visibility = View.VISIBLE
            llAssetEmptyState.visibility = View.GONE
            rvAssetResults.visibility = View.GONE
            activeJob = scope.launch {
                val results = SvgIconSearchService.searchIcons(query, svgSource, limit = 36)
                pbAssetLoading.visibility = View.GONE
                svgResults.clear()
                svgResults.addAll(results)
                renderSvgRows()
            }
        } else if (openedPackName == null) {
            if (fullCatalog.isEmpty()) {
                loadExcalidrawCatalog(initialQuery = query)
            } else {
                filteredPacks.clear()
                filteredPacks.addAll(ExcalidrawRegistryService.filterCatalog(fullCatalog, query))
                renderPackRows()
            }
        } else {
            val q = query.trim().lowercase()
            val rows = if (q.isEmpty()) openedPackItems else openedPackItems.filter { it.name.lowercase().contains(q) }
            showRows(rows.map { DrawerRow.PackElement(it) }, "No matching elements", "Try clearing the filter text")
        }
    }

    private fun loadExcalidrawCatalog(initialQuery: String = "") {
        activeJob?.cancel()
        pbAssetLoading.visibility = View.VISIBLE
        llAssetEmptyState.visibility = View.GONE
        rvAssetResults.visibility = View.GONE
        activeJob = scope.launch {
            val catalog = ExcalidrawRegistryService.fetchCatalog()
            pbAssetLoading.visibility = View.GONE
            fullCatalog.clear()
            fullCatalog.addAll(catalog)
            if (initialQuery.isBlank() && activeExcalidrawChip == "Recent") {
                applyExcalidrawFilterForChip("Recent")
            } else {
                filteredPacks.clear()
                filteredPacks.addAll(
                    if (initialQuery.isBlank()) catalog
                    else ExcalidrawRegistryService.filterCatalog(catalog, initialQuery)
                )
                renderPackRows()
            }
        }
    }

    private fun applyExcalidrawFilterForChip(topic: String) {
        when (topic) {
            "Recent" -> {
                etAssetSearch.setText("")
                val recentIds = getRecentPackIds()
                filteredPacks.clear()
                if (recentIds.isNotEmpty()) {
                    val byId = fullCatalog.associateBy { it.id }
                    recentIds.mapNotNullTo(filteredPacks) { byId[it] }
                }
                showRows(
                    filteredPacks.map { DrawerRow.ExcalidrawPack(it) },
                    "No recent packs yet",
                    "Tap 'All' or search above to download an Excalidraw pack"
                )
            }
            "All" -> {
                etAssetSearch.setText("")
                filteredPacks.clear()
                filteredPacks.addAll(fullCatalog)
                renderPackRows()
            }
            else -> {
                etAssetSearch.setText(topic)
                performSearch(topic)
            }
        }
    }

    private fun getRecentPackIds(): List<String> {
        val raw = context.getSharedPreferences("techno_whiteboard_prefs", Context.MODE_PRIVATE)
            .getString("recent_excalidraw_packs", "") ?: ""
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun recordRecentPack(packId: String) {
        val updated = (listOf(packId) + getRecentPackIds().filter { it != packId }).take(20)
        context.getSharedPreferences("techno_whiteboard_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("recent_excalidraw_packs", updated.joinToString(","))
            .apply()
    }

    private fun renderSvgRows() {
        val rows = svgResults.map { DrawerRow.SvgItem(it) }
        showRows(
            rows,
            "No SVG icons found",
            "Try another keyword or tap 'Auto' to switch between SVG Repo & Iconify"
        )
    }

    private fun renderPackRows() {
        val rows = filteredPacks.map { DrawerRow.ExcalidrawPack(it) }
        showRows(
            rows,
            "No Excalidraw packs found",
            "Check your internet connection or try a broader search word"
        )
    }

    private fun showRows(rows: List<DrawerRow>, emptyTitle: String, emptySubtitle: String) {
        displayRows.clear()
        displayRows.addAll(rows)
        adapter.notifyDataSetChanged()
        if (displayRows.isEmpty()) {
            tvEmptyTitle.text = emptyTitle
            tvEmptySubtitle.text = emptySubtitle
            llAssetEmptyState.visibility = View.VISIBLE
            rvAssetResults.visibility = View.GONE
        } else {
            llAssetEmptyState.visibility = View.GONE
            rvAssetResults.visibility = View.VISIBLE
        }
    }

    private fun handleSvgIconClick(icon: OnlineSvgIcon) {
        scope.launch {
            val highResBmp = SvgIconSearchService.fetchAndRenderSvg(icon.svgUrl, targetSizePx = 320)
            if (highResBmp == null) {
                return@launch
            }
            val adapted = SvgRasterizer.adaptBitmapForCanvasBackground(highResBmp, isDarkCanvasProvider())
            onInsertBitmap(adapted, icon.name)
        }
    }

    private fun handlePackClick(pack: OnlineExcalidrawPack) {
        if (downloadingPackId != null) return
        downloadingPackId = pack.id
        adapter.notifyDataSetChanged()
        tvDrawerStatus.text = "Downloading ${pack.name}..."

        scope.launch {
            val result = ExcalidrawRegistryService.downloadAndOpenPack(context, pack)
            downloadingPackId = null
            if (result == null) {
                tvDrawerStatus.text = "Click any pack to download, import & insert elements"
                adapter.notifyDataSetChanged()
                return@launch
            }
            recordRecentPack(pack.id)
            val (categoryName, items) = result
            onPackImported?.invoke(categoryName)
            openedPackName = categoryName
            openedPackItems.clear()
            openedPackItems.addAll(items)
            etAssetSearch.setText("")
            updateHeaderAndChips()
            showRows(
                openedPackItems.map { DrawerRow.PackElement(it) },
                "Empty pack",
                "No drawable elements found inside this Excalidraw pack"
            )
        }
    }

    private inner class DrawerAdapter(
        private val items: List<DrawerRow>
    ) : RecyclerView.Adapter<DrawerAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val card: CardView = view.findViewById(R.id.cardOnlineAssetItem)
            val ivThumb: ImageView = view.findViewById(R.id.ivAssetThumb)
            val pbLoading: ProgressBar = view.findViewById(R.id.pbAssetThumbLoading)
            val tvBadge: TextView = view.findViewById(R.id.tvAssetBadge)
            val tvTitle: TextView = view.findViewById(R.id.tvAssetTitle)
            val tvSubtitle: TextView = view.findViewById(R.id.tvAssetSubtitle)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_online_asset, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val row = items[position]
            holder.ivThumb.setImageBitmap(null)
            holder.ivThumb.tag = position
            holder.pbLoading.visibility = View.GONE

            when (row) {
                is DrawerRow.SvgItem -> {
                    val icon = row.icon
                    holder.tvTitle.text = icon.name
                    holder.tvSubtitle.text = "Click to insert"
                    holder.tvBadge.text = icon.sourceLabel
                    holder.tvBadge.backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#E2E8F0"))
                    holder.tvBadge.setTextColor(Color.parseColor("#334155"))
                    holder.pbLoading.visibility = View.VISIBLE

                    val bindTag = icon.svgUrl
                    holder.ivThumb.tag = bindTag
                    scope.launch {
                        val bmp = SvgIconSearchService.fetchAndRenderSvg(icon.svgUrl, targetSizePx = 160)
                        if (holder.ivThumb.tag == bindTag) {
                            holder.pbLoading.visibility = View.GONE
                            if (bmp != null) {
                                holder.ivThumb.setImageBitmap(bmp)
                                holder.ivThumb.scaleType = ImageView.ScaleType.FIT_CENTER
                            }
                        }
                    }
                    holder.card.setOnClickListener { handleSvgIconClick(icon) }
                }

                is DrawerRow.ExcalidrawPack -> {
                    val pack = row.pack
                    val installed = ExcalidrawRegistryService.isPackInstalled(context, pack)
                    val isBusy = downloadingPackId == pack.id
                    holder.tvTitle.text = pack.name
                    holder.tvSubtitle.text = pack.authors
                    holder.tvBadge.text = when {
                        isBusy -> "Loading..."
                        installed -> "Installed"
                        else -> "Download"
                    }
                    holder.tvBadge.backgroundTintList = android.content.res.ColorStateList.valueOf(
                        Color.parseColor(if (installed) "#DCFCE7" else "#E0F2FE")
                    )
                    holder.tvBadge.setTextColor(
                        Color.parseColor(if (installed) "#166534" else "#0369A1")
                    )

                    if (isBusy) {
                        holder.pbLoading.visibility = View.VISIBLE
                    } else if (pack.previewUrl.isNotEmpty()) {
                        holder.pbLoading.visibility = View.VISIBLE
                        val bindTag = pack.previewUrl
                        holder.ivThumb.tag = bindTag
                        scope.launch {
                            val bmp = SketchfabSearchService.downloadThumbnail(pack.previewUrl)
                            if (holder.ivThumb.tag == bindTag) {
                                holder.pbLoading.visibility = View.GONE
                                if (bmp != null) {
                                    holder.ivThumb.setImageBitmap(bmp)
                                    holder.ivThumb.scaleType = ImageView.ScaleType.CENTER_CROP
                                }
                            }
                        }
                    }
                    holder.card.setOnClickListener { handlePackClick(pack) }
                }

                is DrawerRow.PackElement -> {
                    val el = row.item
                    holder.tvTitle.text = el.name
                    holder.tvSubtitle.text = "Click to insert"
                    holder.tvBadge.text = "Insert"
                    holder.tvBadge.backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#E0F2FE"))
                    holder.tvBadge.setTextColor(Color.parseColor("#0369A1"))
                    holder.ivThumb.clearColorFilter()
                    val previewForLightCard = SvgRasterizer.adaptBitmapForCanvasBackground(
                        el.previewBitmap,
                        isDarkCanvas = false
                    )
                    holder.ivThumb.setImageBitmap(previewForLightCard)
                    holder.ivThumb.scaleType = ImageView.ScaleType.FIT_CENTER
                    holder.card.setOnClickListener {
                        val adapted = SvgRasterizer.adaptBitmapForCanvasBackground(el.previewBitmap, isDarkCanvasProvider())
                        onInsertBitmap(adapted, el.name)
                    }
                }
            }
        }

        override fun getItemCount(): Int = items.size
    }
}
