package com.techno.whiteboard.elements

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.util.Base64
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.techno.whiteboard.R
import com.techno.whiteboard.ui.UiScaleHelper

class ElementsDialog(
    context: Context,
    private val onElementSelected: (Bitmap) -> Unit,
    private val onRequestImportLibrary: () -> Unit,
    private val onRequestImport3D: () -> Unit,
    private val onRequestSketchfab: (() -> Unit)? = null,
    private val onRequestOnlineExcalidraw: (() -> Unit)? = null,
    private val onInteractive3DSelected: ((String) -> Unit)? = null,
    private val initialTabIsIcons: Boolean = false
) : Dialog(context) {

    private lateinit var btnTabIcons: TextView
    private lateinit var btnTab3D: TextView
    private lateinit var llTab3DContent: LinearLayout
    private lateinit var llTabIconsContent: LinearLayout
    private lateinit var btnCloseElements: ImageButton

    // 3D Tab Views
    private lateinit var rv3DModels: RecyclerView
    private lateinit var wv3DViewer: WebView
    private lateinit var pb3DViewerLoading: ProgressBar
    private lateinit var tvActive3DModelName: TextView
    private lateinit var btnInsert3DToCanvas: Button
    private lateinit var btnImport3D: TextView
    private lateinit var btnOpenSketchfabSearch: TextView

    // Icons Tab Views (Excallicon)
    private lateinit var rvIconsGrid: RecyclerView
    private lateinit var btnOnlineExcalidrawPacks: TextView
    private lateinit var btnImportLibrary: TextView
    private lateinit var btnDeleteLibrary: ImageButton
    private lateinit var tvIconsCount: TextView
    private lateinit var llCategoryChips: LinearLayout

    private val models3DList = mutableListOf<ElementItem>()
    private val iconsList = mutableListOf<ElementItem>()
    private val displayedIconsList = mutableListOf<ElementItem>()

    private var selected3DIndex = 0
    private var activeCategory = "All"
    private var is3DViewerLoaded = false

    inner class ThreeDJsBridge {
        @JavascriptInterface
        fun on3DSnapshot(dataUrl: String) {
            wv3DViewer.post {
                try {
                    val cleanBase64 = if (dataUrl.contains(",")) {
                        dataUrl.substringAfter(",")
                    } else {
                        dataUrl
                    }
                    val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bmp != null) {
                        onElementSelected(bmp)
                        Toast.makeText(context, "3D Element inserted to whiteboard!", Toast.LENGTH_SHORT).show()
                        dismiss()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(R.layout.dialog_elements)

        window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        UiScaleHelper.applyDialogRootZoom(
            this,
            baseWidthDp = 440,
            baseHeightDp = 275,
            maxWidthFraction = 0.88f,
            maxHeightFraction = 0.85f
        )

        initViews()
        setupTabs()
        setup3DSection()
        setupIconsSection()

        switchTab(is3D = !initialTabIsIcons)
    }

    private fun initViews() {
        btnTabIcons = findViewById(R.id.btnTabIcons)
        btnTab3D = findViewById(R.id.btnTab3D)
        llTab3DContent = findViewById(R.id.llTab3DContent)
        llTabIconsContent = findViewById(R.id.llTabIconsContent)
        btnCloseElements = findViewById(R.id.btnCloseElements)

        rv3DModels = findViewById(R.id.rv3DModels)
        wv3DViewer = findViewById(R.id.wv3DViewer)
        pb3DViewerLoading = findViewById(R.id.pb3DViewerLoading)
        tvActive3DModelName = findViewById(R.id.tvActive3DModelName)
        btnInsert3DToCanvas = findViewById(R.id.btnInsert3DToCanvas)
        btnImport3D = findViewById(R.id.btnImport3D)
        btnOpenSketchfabSearch = findViewById(R.id.btnOpenSketchfabSearch)
        btnOpenSketchfabSearch.setOnClickListener {
            dismiss()
            onRequestSketchfab?.invoke()
        }

        rvIconsGrid = findViewById(R.id.rvIconsGrid)
        btnOnlineExcalidrawPacks = findViewById(R.id.btnOnlineExcalidrawPacks)
        btnImportLibrary = findViewById(R.id.btnImportLibrary)
        btnDeleteLibrary = findViewById(R.id.btnDeleteLibrary)
        tvIconsCount = findViewById(R.id.tvIconsCount)
        llCategoryChips = findViewById(R.id.llCategoryChips)

        btnCloseElements.setOnClickListener { dismiss() }
    }

    private fun setupTabs() {
        btnTabIcons.setOnClickListener {
            switchTab(is3D = false)
        }
        btnTab3D.setOnClickListener {
            switchTab(is3D = true)
        }
    }

    private fun switchTab(is3D: Boolean) {
        if (is3D) {
            btnTab3D.setBackgroundResource(R.drawable.bg_timer_tab_active)
            btnTab3D.setTextColor(Color.parseColor("#38BDF8"))
            btnTabIcons.setBackgroundResource(R.drawable.bg_timer_tab_inactive)
            btnTabIcons.setTextColor(Color.parseColor("#94A3B8"))
            llTab3DContent.visibility = View.VISIBLE
            llTabIconsContent.visibility = View.GONE
        } else {
            btnTabIcons.setBackgroundResource(R.drawable.bg_timer_tab_active)
            btnTabIcons.setTextColor(Color.parseColor("#38BDF8"))
            btnTab3D.setBackgroundResource(R.drawable.bg_timer_tab_inactive)
            btnTab3D.setTextColor(Color.parseColor("#94A3B8"))
            llTab3DContent.visibility = View.GONE
            llTabIconsContent.visibility = View.VISIBLE
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setup3DSection() {
        models3DList.clear()
        models3DList.addAll(ElementsManager.getBuiltIn3DModels())

        rv3DModels.layoutManager = LinearLayoutManager(context)
        val adapter3D = Models3DAdapter(models3DList) { index, item ->
            selected3DIndex = index
            tvActive3DModelName.text = "Model: ${item.name} (Rotate 360°)"
            val modelId = item.model3DId ?: "cube"
            wv3DViewer.evaluateJavascript("loadModel('$modelId');", null)
        }
        rv3DModels.adapter = adapter3D

        val settings = wv3DViewer.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = true
        settings.allowContentAccess = true
        settings.cacheMode = WebSettings.LOAD_DEFAULT

        wv3DViewer.addJavascriptInterface(ThreeDJsBridge(), "AndroidBridge")
        wv3DViewer.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(consoleMessage: android.webkit.ConsoleMessage?): Boolean {
                return true
            }
        }
        wv3DViewer.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                is3DViewerLoaded = true
                pb3DViewerLoading.visibility = View.GONE
            }
        }

        pb3DViewerLoading.visibility = View.VISIBLE
        wv3DViewer.loadUrl("file:///android_asset/3d_viewer/viewer.html")

        btnInsert3DToCanvas.setOnClickListener {
            val selectedModel = models3DList.getOrNull(selected3DIndex)?.model3DId ?: "cube"
            if (onInteractive3DSelected != null) {
                onInteractive3DSelected.invoke(selectedModel)
                dismiss()
            } else {
                wv3DViewer.evaluateJavascript("captureSnapshot();") { res ->
                    android.util.Log.d("3DViewerJS", "captureSnapshot result: $res")
                }
            }
        }

        btnImport3D.setOnClickListener {
            onRequestImport3D()
        }
    }

    private fun setupIconsSection() {
        val dm = context.resources.displayMetrics
        val spanCount = if (dm.widthPixels > 1100) 5 else 4
        rvIconsGrid.layoutManager = GridLayoutManager(context, spanCount)
        val iconsAdapter = IconsAdapter(displayedIconsList) { item ->
            onElementSelected(item.previewBitmap)
            dismiss()
        }
        rvIconsGrid.adapter = iconsAdapter

        btnOnlineExcalidrawPacks.setOnClickListener {
            dismiss()
            onRequestOnlineExcalidraw?.invoke()
        }

        btnImportLibrary.setOnClickListener {
            onRequestImportLibrary()
        }

        btnDeleteLibrary.setOnClickListener {
            showDeleteConfirmDialog(activeCategory)
        }

        refreshIconsData()
    }

    fun refreshIconsData() {
        iconsList.clear()
        iconsList.addAll(ElementsManager.getBuiltInIcons())
        iconsList.addAll(ElementsManager.loadImportedLibraries(context))

        val importedCats = ElementsManager.getImportedCategories(context)
        val allCats = mutableListOf("All", "Education", "Diagrams", "Science & Math")
        allCats.addAll(importedCats)

        if (!allCats.contains(activeCategory)) {
            activeCategory = "All"
        }

        buildCategoryChips(allCats)
        filterIconsByCategory(activeCategory)

        if (::rvIconsGrid.isInitialized && rvIconsGrid.adapter != null) {
            rvIconsGrid.adapter?.notifyDataSetChanged()
        }
    }

    private fun buildCategoryChips(categories: List<String>) {
        llCategoryChips.removeAllViews()
        val density = context.resources.displayMetrics.density
        val padH = (7 * density).toInt()
        val padV = (3 * density).toInt()
        val marginEnd = (4 * density).toInt()

        categories.forEach { cat ->
            val chip = TextView(context).apply {
                val isImported = isImportedCategory(cat)
                text = if (isImported) "📦 $cat" else cat
                textSize = 9.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(padH, padV, padH, padV)
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    (22 * density).toInt()
                ).apply {
                    this.marginEnd = marginEnd
                }
                layoutParams = lp

                val isActive = (cat == activeCategory)
                setBackgroundResource(if (isActive) R.drawable.bg_element_chip_active else R.drawable.bg_element_chip_inactive)
                setTextColor(if (isActive) Color.WHITE else Color.parseColor("#94A3B8"))

                setOnClickListener {
                    activeCategory = cat
                    updateChipStates()
                    filterIconsByCategory(cat)
                    rvIconsGrid.adapter?.notifyDataSetChanged()
                }

                if (isImported) {
                    setOnLongClickListener {
                        showDeleteConfirmDialog(cat)
                        true
                    }
                }
            }
            llCategoryChips.addView(chip)
        }
        updateDeleteButtonVisibility()
    }

    private fun updateChipStates() {
        for (i in 0 until llCategoryChips.childCount) {
            val child = llCategoryChips.getChildAt(i) as? TextView ?: continue
            val rawText = child.text.toString().removePrefix("📦 ")
            val isActive = (rawText == activeCategory)
            child.setBackgroundResource(if (isActive) R.drawable.bg_element_chip_active else R.drawable.bg_element_chip_inactive)
            child.setTextColor(if (isActive) Color.WHITE else Color.parseColor("#94A3B8"))
        }
        updateDeleteButtonVisibility()
    }

    private fun isImportedCategory(cat: String): Boolean {
        return cat != "All" && cat != "Education" && cat != "Diagrams" && cat != "Science & Math"
    }

    private fun updateDeleteButtonVisibility() {
        if (isImportedCategory(activeCategory)) {
            btnDeleteLibrary.visibility = View.VISIBLE
        } else {
            btnDeleteLibrary.visibility = View.GONE
        }
    }

    private fun showDeleteConfirmDialog(cat: String) {
        val confirmDialog = Dialog(context).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(R.layout.dialog_confirm_delete)
            window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val dm = context.resources.displayMetrics
            val density = dm.density
            val widthPx = minOf((dm.widthPixels * 0.45f).toInt(), (290 * density).toInt())
            window?.setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        val tvTitle = confirmDialog.findViewById<TextView>(R.id.tvDeleteTitle)
        val tvMsg = confirmDialog.findViewById<TextView>(R.id.tvDeleteMessage)
        val btnCancel = confirmDialog.findViewById<TextView>(R.id.btnCancelDelete)
        val btnConfirm = confirmDialog.findViewById<TextView>(R.id.btnConfirmDelete)

        tvTitle.text = "Delete Library?"
        tvMsg.text = "Remove the \"$cat\" icon library from your whiteboard?"

        btnCancel.setOnClickListener {
            confirmDialog.dismiss()
        }

        btnConfirm.setOnClickListener {
            confirmDialog.dismiss()
            ElementsManager.deleteLibrary(context, cat)
            Toast.makeText(context, "Deleted \"$cat\" library", Toast.LENGTH_SHORT).show()
            activeCategory = "All"
            refreshIconsData()
        }

        confirmDialog.show()
    }

    private fun filterIconsByCategory(category: String) {
        displayedIconsList.clear()
        if (category == "All") {
            displayedIconsList.addAll(iconsList)
        } else {
            displayedIconsList.addAll(iconsList.filter { it.category.equals(category, ignoreCase = true) })
        }
        tvIconsCount.text = "${displayedIconsList.size} elements • Tap to insert"
    }

    fun loadCustomGLBIntoViewer(base64Data: String) {
        switchTab(is3D = true)
        tvActive3DModelName.text = "Custom Imported 3D Model"
        wv3DViewer.evaluateJavascript("loadGLBBase64('$base64Data');", null)
    }

    // --- Adapters ---

    private inner class Models3DAdapter(
        private val items: List<ElementItem>,
        private val onClick: (Int, ElementItem) -> Unit
    ) : RecyclerView.Adapter<Models3DAdapter.VH>() {

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val card: CardView = v.findViewById(R.id.card3DItem)
            val ivThumb: ImageView = v.findViewById(R.id.iv3DThumb)
            val tvName: TextView = v.findViewById(R.id.tv3DName)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_3d_model_card, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.tvName.text = item.name
            holder.ivThumb.setImageBitmap(item.previewBitmap)

            if (position == selected3DIndex) {
                holder.card.setCardBackgroundColor(Color.parseColor("#334155"))
            } else {
                holder.card.setCardBackgroundColor(Color.parseColor("#1E293B"))
            }

            holder.itemView.setOnClickListener {
                val old = selected3DIndex
                selected3DIndex = position
                notifyItemChanged(old)
                notifyItemChanged(selected3DIndex)
                onClick(position, item)
            }
        }

        override fun getItemCount(): Int = items.size
    }

    private inner class IconsAdapter(
        private val items: List<ElementItem>,
        private val onClick: (ElementItem) -> Unit
    ) : RecyclerView.Adapter<IconsAdapter.VH>() {

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val ivThumb: ImageView = v.findViewById(R.id.ivElementThumb)
            val tvName: TextView = v.findViewById(R.id.tvElementName)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_element_grid, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.tvName.text = item.name
            holder.ivThumb.setImageBitmap(item.previewBitmap)
            holder.itemView.setOnClickListener {
                onClick(item)
            }
        }

        override fun getItemCount(): Int = items.size
    }
}
