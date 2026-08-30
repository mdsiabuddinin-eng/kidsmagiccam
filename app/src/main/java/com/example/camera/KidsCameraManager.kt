package com.example.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.PointF
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.drawing.FilterRenderer
import com.example.model.FilterType
import com.example.view.CameraOverlayView
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class KidsCameraManager(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val previewView: PreviewView,
    private val overlayView: CameraOverlayView,
    private val onFaceDetectedState: (Boolean, Int) -> Unit
) {
    private val TAG = "KidsCameraManager"

    private var cameraProvider: ProcessCameraProvider? = null
    private var imageCapture: ImageCapture? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var camera: Camera? = null

    // Dedicated single-thread executors for zero-lag pipeline
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val captureExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val isAnalyzing = AtomicBoolean(false)
    private val faceDetector: FaceDetector

    // Cache latest detected faces and source dimensions for instantaneous photo capture
    @Volatile
    private var cachedFaces: List<Face> = emptyList()
    @Volatile
    private var cachedSourceWidth: Int = 0
    @Volatile
    private var cachedSourceHeight: Int = 0

    var isFrontCamera: Boolean = true
        private set

    var currentFilter: FilterType = FilterType.ASTRONAUT
        private set

    init {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .enableTracking()
            .build()
        faceDetector = FaceDetection.getClient(options)
    }

    fun setFilter(filter: FilterType) {
        currentFilter = filter
        overlayView.setFilter(filter)
    }

    fun startCamera(onReady: () -> Unit = {}) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            cameraProvider = cameraProviderFuture.get()
            bindCameraUseCases()
            onReady()
        }, ContextCompat.getMainExecutor(context))
    }

    fun switchCamera() {
        isFrontCamera = !isFrontCamera
        overlayView.clear()
        cachedFaces = emptyList()
        bindCameraUseCases()
    }

    private fun bindCameraUseCases() {
        val provider = cameraProvider ?: return

        val cameraSelector = if (isFrontCamera) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }

        val preview = Preview.Builder()
            .build()
            .also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

        imageCapture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()

        // Ultra-low latency image analysis pipeline
        imageAnalysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
            .setTargetResolution(Size(480, 640))
            .build()
            .also { analysis ->
                analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    processImageProxy(imageProxy)
                }
            }

        try {
            provider.unbindAll()
            camera = provider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                imageCapture,
                imageAnalysis
            )
        } catch (exc: Exception) {
            Log.e(TAG, "Use case binding failed", exc)
        }
    }

    @androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
    private fun processImageProxy(imageProxy: ImageProxy) {
        if (!isAnalyzing.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage != null) {
            val rotationDegrees = imageProxy.imageInfo.rotationDegrees
            val inputImage = InputImage.fromMediaImage(mediaImage, rotationDegrees)

            val sourceWidth = if (rotationDegrees == 90 || rotationDegrees == 270) {
                imageProxy.height
            } else {
                imageProxy.width
            }

            val sourceHeight = if (rotationDegrees == 90 || rotationDegrees == 270) {
                imageProxy.width
            } else {
                imageProxy.height
            }

            faceDetector.process(inputImage)
                .addOnSuccessListener { faces ->
                    cachedFaces = faces
                    cachedSourceWidth = sourceWidth
                    cachedSourceHeight = sourceHeight
                    val hasFaces = faces.isNotEmpty()
                    onFaceDetectedState(hasFaces, faces.size)
                    overlayView.updateFaces(faces, sourceWidth, sourceHeight, isFrontCamera)
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "Face detection error: ${e.message}")
                }
                .addOnCompleteListener {
                    isAnalyzing.set(false)
                    imageProxy.close()
                }
        } else {
            isAnalyzing.set(false)
            imageProxy.close()
        }
    }

    suspend fun captureMagicPhoto(): Result<CapturedPhotoResult> = withContext(Dispatchers.IO) {
        val capture = imageCapture ?: return@withContext Result.failure(IllegalStateException("Camera not ready"))

        return@withContext suspendCancellableCoroutine { continuation ->
            capture.takePicture(
                captureExecutor,
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(imageProxy: ImageProxy) {
                        try {
                            val bitmap = imageProxyToBitmap(imageProxy)
                            val rotation = imageProxy.imageInfo.rotationDegrees
                            imageProxy.close()

                            // Transform bitmap for correct orientation and front mirroring
                            val orientedBitmap = fixOrientationAndMirror(bitmap, rotation, isFrontCamera)

                            // Render filter onto photo using fast face detection on oriented photo
                            val photoInputImage = InputImage.fromBitmap(orientedBitmap, 0)
                            faceDetector.process(photoInputImage)
                                .addOnSuccessListener { faces ->
                                    val finalFaces = if (faces.isNotEmpty()) faces else cachedFaces
                                    val finalBitmap = if (currentFilter != FilterType.NONE && (finalFaces.isNotEmpty() || currentFilter.isFullScreenEffect)) {
                                        drawFilterOnBitmap(orientedBitmap, finalFaces, currentFilter)
                                    } else {
                                        orientedBitmap
                                    }

                                    val savedUri = saveBitmapToGallery(context, finalBitmap)
                                    if (savedUri != null) {
                                        continuation.resumeWith(
                                            Result.success(
                                                Result.success(
                                                    CapturedPhotoResult(
                                                        uri = savedUri,
                                                        thumbnail = finalBitmap,
                                                        facesCount = finalFaces.size
                                                    )
                                                )
                                            )
                                        )
                                    } else {
                                        continuation.resumeWith(
                                            Result.success(Result.failure(Exception("Failed to save image to gallery")))
                                        )
                                    }
                                }
                                .addOnFailureListener {
                                    // Fallback to cached faces
                                    val finalBitmap = if (currentFilter != FilterType.NONE && (cachedFaces.isNotEmpty() || currentFilter.isFullScreenEffect)) {
                                        drawFilterOnBitmap(orientedBitmap, cachedFaces, currentFilter)
                                    } else {
                                        orientedBitmap
                                    }
                                    val savedUri = saveBitmapToGallery(context, finalBitmap)
                                    if (savedUri != null) {
                                        continuation.resumeWith(
                                            Result.success(
                                                Result.success(
                                                    CapturedPhotoResult(
                                                        uri = savedUri,
                                                        thumbnail = finalBitmap,
                                                        facesCount = cachedFaces.size
                                                    )
                                                )
                                            )
                                        )
                                    } else {
                                        continuation.resumeWith(
                                            Result.success(Result.failure(Exception("Failed to save image")))
                                        )
                                    }
                                }
                        } catch (e: Exception) {
                            continuation.resumeWith(Result.success(Result.failure(e)))
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        continuation.resumeWith(Result.success(Result.failure(exception)))
                    }
                }
            )
        }
    }

    private fun imageProxyToBitmap(imageProxy: ImageProxy): Bitmap {
        val buffer: ByteBuffer = imageProxy.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    private fun fixOrientationAndMirror(source: Bitmap, rotationDegrees: Int, isFront: Boolean): Bitmap {
        val matrix = Matrix()
        if (rotationDegrees != 0) {
            matrix.postRotate(rotationDegrees.toFloat())
        }
        if (isFront) {
            // Mirror selfie horizontally
            matrix.postScale(-1f, 1f, source.width / 2f, source.height / 2f)
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun drawFilterOnBitmap(source: Bitmap, faces: List<Face>, filter: FilterType): Bitmap {
        val result = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)

        if (filter.isFullScreenEffect) {
            FilterRenderer.drawFullScreenBackgroundEffect(
                canvas = canvas,
                filter = filter,
                width = result.width.toFloat(),
                height = result.height.toFloat(),
                animProgress = 0.45f
            )
        }

        val directTransform: (Float, Float) -> PointF = { x, y ->
            PointF(x, y)
        }

        for (face in faces) {
            FilterRenderer.drawFaceFilter(
                canvas = canvas,
                face = face,
                filter = filter,
                transform = directTransform,
                scaleMultiplier = 1.0f,
                animProgress = 0.45f
            )
        }

        return result
    }

    private fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Uri? {
        val filename = "MagicFace_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.jpg"
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MagicFaceCam")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)

        uri?.let {
            var stream: OutputStream? = null
            try {
                stream = resolver.openOutputStream(it)
                if (stream != null) {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(it, contentValues, null, null)
                }
                return it
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save bitmap: ${e.message}")
                resolver.delete(it, null, null)
            } finally {
                stream?.close()
            }
        }
        return null
    }

    fun shutdown() {
        analysisExecutor.shutdown()
        captureExecutor.shutdown()
        faceDetector.close()
        cameraProvider?.unbindAll()
    }
}

data class CapturedPhotoResult(
    val uri: Uri,
    val thumbnail: Bitmap,
    val facesCount: Int
)
