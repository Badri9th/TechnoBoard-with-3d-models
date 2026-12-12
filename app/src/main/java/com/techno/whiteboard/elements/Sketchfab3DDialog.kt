package com.techno.whiteboard.elements

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.techno.whiteboard.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class Sketchfab3DDialog(
    context: Context,
    private val onModelSelected: (SketchfabModelItem) -> Unit
) : Dialog(context) {

    private val scope = CoroutineScope(Dispatchers.Main + Job())

    private lateinit var et3DSearch: EditText
    private lateinit var btnClearSearch: ImageButton
    private lateinit var btnClose3D: ImageButton
    private lateinit var llEmptyState: LinearLayout
    private lateinit var pbSearchLoading: ProgressBar
    private lateinit var rv3DResults: RecyclerView

    private lateinit var chipMotherboard: TextView
    private lateinit var chipHeart: TextView
    private lateinit var chipSolar: TextView
    private lateinit var chipEngine: TextView
    private lateinit var chipSkeleton: TextView
    private lateinit var chipDNA: TextView
    private lateinit var chipLocal: TextView

    private val resultsList = mutableListOf<SketchfabModelItem>()
    private lateinit var adapter: SketchfabAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_3d_models)

        setupWindow()
        initViews()
        setupListeners()
    }

    private fun setupWindow() {
        val window = window ?: return
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.setGravity(Gravity.END or Gravity.CENTER_VERTICAL)
        window.setDimAmount(0f)
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)

        val dm = context.resources.displayMetrics
        val responsiveScale = com.techno.whiteboard.ui.UiScaleHelper.computeResponsiveScale(context)
        val width = (400 * dm.density * responsiveScale).toInt()
            .coerceIn((340 * dm.density).toInt(), (dm.widthPixels * 0.48f).toInt())
        val height = (dm.heightPixels * 0.86f).toInt()
        window.setLayout(width, height)
    }

    private fun initViews() {
        et3DSearch = findViewById(R.id.et3DSearch)
        btnClearSearch = findViewById(R.id.btnClearSearch)
        btnClose3D = findViewById(R.id.btnClose3D)
        llEmptyState = findViewById(R.id.llEmptyState)
        pbSearchLoading = findViewById(R.id.pbSearchLoading)
        rv3DResults = findViewById(R.id.rv3DResults)

        chipMotherboard = findViewById(R.id.chipMotherboard)
        chipHeart = findViewById(R.id.chipHeart)
        chipSolar = findViewById(R.id.chipSolar)
        chipEngine = findViewById(R.id.chipEngine)
        chipSkeleton = findViewById(R.id.chipSkeleton)
        chipDNA = findViewById(R.id.chipDNA)
        chipLocal = findViewById(R.id.chipLocal)

        rv3DResults.layoutManager = GridLayoutManager(context, 2)
        adapter = SketchfabAdapter(resultsList) { item ->
            onModelSelected(item)
        }
        rv3DResults.adapter = adapter
    }

    private fun setupListeners() {
        btnClose3D.setOnClickListener { dismiss() }

        btnClearSearch.setOnClickListener {
            et3DSearch.setText("")
            resultsList.clear()
            adapter.notifyDataSetChanged()
            llEmptyState.visibility = View.VISIBLE
            rv3DResults.visibility = View.GONE
            btnClearSearch.visibility = View.GONE
        }

        et3DSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                btnClearSearch.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        })

        et3DSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                val q = et3DSearch.text.toString().trim()
                if (q.isNotEmpty()) performSearch(q)
                true
            } else false
        }

        chipMotherboard.setOnClickListener { et3DSearch.setText("Motherboard"); performSearch("Motherboard") }
        chipHeart.setOnClickListener { et3DSearch.setText("Human Heart"); performSearch("Human Heart") }
        chipSolar.setOnClickListener { et3DSearch.setText("Solar System"); performSearch("Solar System") }
        chipEngine.setOnClickListener { et3DSearch.setText("Car Engine"); performSearch("Car Engine") }
        chipSkeleton.setOnClickListener { et3DSearch.setText("Skeleton"); performSearch("Skeleton") }
        chipDNA.setOnClickListener { et3DSearch.setText("DNA"); performSearch("DNA") }
        chipLocal.setOnClickListener {
            resultsList.clear()
            resultsList.addAll(SketchfabSearchService.getBuiltIn3DModels())
            adapter.notifyDataSetChanged()
            llEmptyState.visibility = View.GONE
            rv3DResults.visibility = View.VISIBLE
        }
    }

    fun performSearch(query: String) {
        pbSearchLoading.visibility = View.VISIBLE
        llEmptyState.visibility = View.GONE
        rv3DResults.visibility = View.GONE

        scope.launch {
            val list = SketchfabSearchService.searchModels(query)
            pbSearchLoading.visibility = View.GONE
            resultsList.clear()
            resultsList.addAll(list)
            adapter.notifyDataSetChanged()

            if (resultsList.isEmpty()) {
                llEmptyState.visibility = View.VISIBLE
                rv3DResults.visibility = View.GONE
            } else {
                llEmptyState.visibility = View.GONE
                rv3DResults.visibility = View.VISIBLE
            }
        }
    }

    inner class SketchfabAdapter(
        private val list: List<SketchfabModelItem>,
        private val onItemClick: (SketchfabModelItem) -> Unit
    ) : RecyclerView.Adapter<SketchfabAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val card: CardView = view.findViewById(R.id.cardModelItem)
            val ivThumb: ImageView = view.findViewById(R.id.ivModelThumb)
            val pbThumb: ProgressBar = view.findViewById(R.id.pbThumbLoading)
            val tvTitle: TextView = view.findViewById(R.id.tvModelTitle)
            val tvAuthor: TextView = view.findViewById(R.id.tvModelAuthor)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_sketchfab_model, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = list[position]
            holder.tvTitle.text = item.name
            holder.tvAuthor.text = item.author
            holder.ivThumb.setImageBitmap(null)

            if (item.isLocal) {
                holder.ivThumb.setImageResource(R.drawable.ic_3d_cube_header)
                holder.ivThumb.scaleType = ImageView.ScaleType.FIT_CENTER
                holder.pbThumb.visibility = View.GONE
            } else if (item.thumbUrl.isNotEmpty()) {
                holder.pbThumb.visibility = View.VISIBLE
                scope.launch {
                    val bmp = SketchfabSearchService.downloadThumbnail(item.thumbUrl)
                    holder.pbThumb.visibility = View.GONE
                    if (bmp != null) {
                        holder.ivThumb.setImageBitmap(bmp)
                        holder.ivThumb.scaleType = ImageView.ScaleType.CENTER_CROP
                    }
                }
            } else {
                holder.pbThumb.visibility = View.GONE
            }

            holder.card.setOnClickListener {
                onItemClick(item)
            }
        }

        override fun getItemCount(): Int = list.size
    }
}
