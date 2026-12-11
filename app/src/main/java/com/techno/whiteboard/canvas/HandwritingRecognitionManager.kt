package com.techno.whiteboard.canvas

import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.Ink
import com.techno.whiteboard.model.DrawingStroke
import com.techno.whiteboard.model.ToolType
import kotlin.math.max
import kotlin.math.min

/**
 * Singleton manager for ML Kit Digital Ink handwriting recognition (`en-US`).
 * Handles offline model status, background download, Ink stroke packaging,
 * cluster heuristics, and optional deterministic test overrides.
 */
object HandwritingRecognitionManager {

    enum class ModelStatus {
        NOT_CHECKED,
        NEEDS_DOWNLOAD,
        DOWNLOADING,
        READY,
        ERROR
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val listeners = mutableSetOf<(ModelStatus, String) -> Unit>()

    @Volatile
    var currentStatus: ModelStatus = ModelStatus.NOT_CHECKED
        private set

    @Volatile
    var lastErrorMessage: String? = null
        private set

    private var model: DigitalInkRecognitionModel? = null
    private var recognizer: DigitalInkRecognizer? = null

    /**
     * Test-only hook allowing unit tests to supply deterministic recognition output
     * without downloading Play Services ML Kit weights over the network.
     */
    var testRecognizerOverride: ((List<DrawingStroke>, (String?) -> Unit) -> Unit)? = null

    fun addStatusListener(listener: (ModelStatus, String) -> Unit) {
        synchronized(listeners) {
            listeners.add(listener)
        }
        listener(currentStatus, getStatusDisplayText())
    }

    fun removeStatusListener(listener: (ModelStatus, String) -> Unit) {
        synchronized(listeners) {
            listeners.remove(listener)
        }
    }

    fun getStatusDisplayText(): String = when (currentStatus) {
        ModelStatus.NOT_CHECKED -> "Offline English Ink Model: Checking..."
        ModelStatus.NEEDS_DOWNLOAD -> "Offline English Ink Model: Tap to download (~20 MB)"
        ModelStatus.DOWNLOADING -> "Offline English Ink Model: Downloading..."
        ModelStatus.READY -> "Offline English Ink Model: Ready"
        ModelStatus.ERROR -> {
            val detail = lastErrorMessage?.take(48)
            if (detail.isNullOrBlank()) {
                "Offline English Ink Model: Download failed (Tap to retry)"
            } else {
                "Offline Ink Model Error: $detail"
            }
        }
    }

    private fun updateStatus(status: ModelStatus, error: String? = null) {
        currentStatus = status
        lastErrorMessage = error
        val text = getStatusDisplayText()
        mainHandler.post {
            val snapshot = synchronized(listeners) { listeners.toList() }
            snapshot.forEach { it(status, text) }
        }
    }

    private fun getOrCreateModel(): DigitalInkRecognitionModel? {
        model?.let { return it }
        return try {
            val id = DigitalInkRecognitionModelIdentifier.fromLanguageTag("en-US")
                ?: return null
            DigitalInkRecognitionModel.builder(id).build().also { model = it }
        } catch (t: Throwable) {
            updateStatus(ModelStatus.ERROR, t.message)
            null
        }
    }

    private fun getOrCreateRecognizer(targetModel: DigitalInkRecognitionModel): DigitalInkRecognizer {
        recognizer?.let { return it }
        val options = DigitalInkRecognizerOptions.builder(targetModel).build()
        return DigitalInkRecognition.getClient(options).also { recognizer = it }
    }

    /**
     * Checks whether the `en-US` Digital Ink model is already cached locally, and
     * downloads it asynchronously if [autoDownload] is true.
     */
    fun ensureModelDownloaded(autoDownload: Boolean = true) {
        val targetModel = getOrCreateModel() ?: return
        if (currentStatus == ModelStatus.DOWNLOADING) return

        val manager = try {
            RemoteModelManager.getInstance()
        } catch (t: Throwable) {
            updateStatus(ModelStatus.ERROR, t.message)
            return
        }

        manager.isModelDownloaded(targetModel)
            .addOnSuccessListener { isDownloaded ->
                if (isDownloaded) {
                    getOrCreateRecognizer(targetModel)
                    updateStatus(ModelStatus.READY)
                } else if (!autoDownload) {
                    updateStatus(ModelStatus.NEEDS_DOWNLOAD)
                } else {
                    startDownload(manager, targetModel)
                }
            }
            .addOnFailureListener { exc ->
                if (autoDownload) {
                    startDownload(manager, targetModel)
                } else {
                    updateStatus(ModelStatus.ERROR, exc.message)
                }
            }
    }

    private fun startDownload(manager: RemoteModelManager, targetModel: DigitalInkRecognitionModel) {
        updateStatus(ModelStatus.DOWNLOADING)
        val conditions = DownloadConditions.Builder().build()
        manager.download(targetModel, conditions)
            .addOnSuccessListener {
                getOrCreateRecognizer(targetModel)
                updateStatus(ModelStatus.READY)
            }
            .addOnFailureListener { exc ->
                updateStatus(ModelStatus.ERROR, exc.message)
            }
    }

    /**
     * Converts whiteboard [DrawingStroke] objects into an ML Kit [Ink] object with
     * strictly non-decreasing timestamps so synthetic or rapid stylus points never violate
     * recognizer invariants.
     */
    fun buildInk(strokes: List<DrawingStroke>): Ink {
        val inkBuilder = Ink.builder()
        var lastTimestamp = 0L

        for (stroke in strokes) {
            if (stroke.points.isEmpty()) continue
            val strokeBuilder = Ink.Stroke.builder()
            for (pt in stroke.points) {
                val rawTs = pt.timestamp
                val ts = if (rawTs > lastTimestamp) rawTs else lastTimestamp + 1L
                lastTimestamp = ts
                strokeBuilder.addPoint(Ink.Point.create(pt.x, pt.y, ts))
            }
            inkBuilder.addStroke(strokeBuilder.build())
        }
        return inkBuilder.build()
    }

    /**
     * Recognizes handwritten [strokes] into plain text and delivers the result on the main thread
     * (or immediately via [testRecognizerOverride] during tests).
     */
    fun recognizeStrokes(
        strokes: List<DrawingStroke>,
        onResult: (String?) -> Unit
    ) {
        val penStrokes = strokes.filter { it.toolType == ToolType.PEN && it.points.isNotEmpty() }
        if (penStrokes.isEmpty()) {
            onResult(null)
            return
        }

        testRecognizerOverride?.let { override ->
            override(penStrokes, onResult)
            return
        }

        val targetModel = getOrCreateModel()
        if (targetModel == null) {
            onResult(null)
            return
        }

        if (currentStatus != ModelStatus.READY) {
            ensureModelDownloaded(autoDownload = true)
            if (recognizer == null) {
                onResult(null)
                return
            }
        }

        val client = getOrCreateRecognizer(targetModel)
        val ink = buildInk(penStrokes)
        client.recognize(ink)
            .addOnSuccessListener { result ->
                val best = result.candidates.firstOrNull()?.text?.trim()?.takeIf { it.isNotEmpty() }
                onResult(best)
            }
            .addOnFailureListener {
                onResult(null)
            }
    }

    /**
     * Computes union bounding box for a handwriting cluster.
     */
    fun computeClusterBounds(strokes: List<DrawingStroke>): RectF {
        if (strokes.isEmpty()) return RectF()
        val union = RectF(strokes[0].getBounds())
        for (i in 1 until strokes.size) {
            union.union(strokes[i].getBounds())
        }
        return union
    }

    /**
     * Determines whether a newly drawn stroke belongs to the same active handwriting line/phrase
     * cluster so multi-stroke letters ("t", "i", "E") and adjacent words stay grouped before the
     * 1.5s recognition pause fires.
     */
    fun shouldAppendToCluster(cluster: List<DrawingStroke>, candidate: DrawingStroke): Boolean {
        if (cluster.isEmpty()) return true
        val clusterBounds = computeClusterBounds(cluster)
        val strokeBounds = candidate.getBounds()
        val clusterHeight = max(48f, clusterBounds.height())
        // Generous horizontal / line-wrap margin scaled by current writing height
        val marginX = max(240f, clusterHeight * 2.8f)
        val marginY = max(120f, clusterHeight * 1.4f)
        val expanded = RectF(
            clusterBounds.left - marginX,
            clusterBounds.top - marginY,
            clusterBounds.right + marginX,
            clusterBounds.bottom + marginY
        )
        return RectF.intersects(expanded, strokeBounds)
    }

    /**
     * Estimates an appropriate canvas font size (in world units) from the cluster height so
     * typed text matches the visual size of the user's handwriting.
     */
    fun estimateFontSize(strokes: List<DrawingStroke>): Float {
        if (strokes.isEmpty()) return 44f
        val bounds = computeClusterBounds(strokes)
        val raw = if (strokes.size == 1) bounds.height() * 0.72f else min(bounds.height() * 0.65f, 88f)
        return raw.coerceIn(32f, 96f)
    }
}
