package com.techno.whiteboard.search

import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.techno.whiteboard.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ImageSearchDialog(
    context: Context,
    private val onImageSelected: (Bitmap) -> Unit
) : Dialog(context) {

    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private val items = mutableListOf<SearchImageItem>()
    private lateinit var adapter: ImageSearchAdapter
    private lateinit var progressBar: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(R.layout.dialog_image_search)

        // Make dialog wide enough for landscape/digital board
        window?.setLayout(
            (context.resources.displayMetrics.widthPixels * 0.75).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val etQuery = findViewById<EditText>(R.id.etSearchQuery)
        val btnSearch = findViewById<Button>(R.id.btnDoSearch)
        val btnClose = findViewById<ImageButton>(R.id.btnCloseDialog)
        val rvResults = findViewById<RecyclerView>(R.id.rvImageResults)
        progressBar = findViewById(R.id.progressBar)

        adapter = ImageSearchAdapter(items) { item ->
            // Download full image and return
            progressBar.visibility = View.VISIBLE
            scope.launch {
                val bitmap = ImageSearchService.downloadBitmap(item.fullUrl)
                progressBar.visibility = View.GONE
                if (bitmap != null) {
                    onImageSelected(bitmap)
                    dismiss()
                } else {
                    Toast.makeText(context, "Failed to download image", Toast.LENGTH_SHORT).show()
                }
            }
        }

        rvResults.layoutManager = GridLayoutManager(context, 3)
        rvResults.adapter = adapter

        fun performSearch() {
            val q = etQuery.text.toString().trim()
            if (q.isEmpty()) return
            progressBar.visibility = View.VISIBLE
            scope.launch {
                val results = ImageSearchService.searchImages(q)
                progressBar.visibility = View.GONE
                items.clear()
                items.addAll(results)
                adapter.notifyDataSetChanged()
                if (results.isEmpty()) {
                    Toast.makeText(context, "No images found for: $q", Toast.LENGTH_SHORT).show()
                }
            }
        }

        btnSearch.setOnClickListener { performSearch() }
        etQuery.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                performSearch()
                true
            } else false
        }

        btnClose.setOnClickListener { dismiss() }
    }

    private class ImageSearchAdapter(
        private val list: List<SearchImageItem>,
        private val onItemClick: (SearchImageItem) -> Unit
    ) : RecyclerView.Adapter<ImageSearchAdapter.ViewHolder>() {

        private val scope = CoroutineScope(Dispatchers.Main + Job())

        class ViewHolder(v: View) : RecyclerView.ViewHolder(v) {
            val ivThumb: ImageView = v.findViewById(R.id.ivThumbnail)
            val tvTitle: TextView = v.findViewById(R.id.tvImageTitle)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_image_search, parent, false)
            return ViewHolder(v)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = list[position]
            holder.tvTitle.text = item.title
            holder.ivThumb.setImageBitmap(null)

            // Async load thumbnail
            scope.launch {
                val bmp = ImageSearchService.downloadBitmap(item.thumbUrl)
                if (bmp != null) {
                    holder.ivThumb.setImageBitmap(bmp)
                }
            }

            holder.itemView.setOnClickListener {
                onItemClick(item)
            }
        }

        override fun getItemCount() = list.size
    }
}
