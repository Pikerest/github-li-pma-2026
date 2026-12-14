package com.example.myapp011aimagetoapp

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.example.myapp011aimagetoapp.databinding.ActivityMainBinding
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var selectedUri: Uri? = null
    private var rotation = 0
    private var loadJob: Job? = null
    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            rotation = 0
            loadImage(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        binding.ivImage.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            updateImageMatrix()
        }
        binding.btnTakeImage.setOnClickListener { pickImage.launch("image/*") }
        binding.btnRotate.setOnClickListener {
            rotation = (rotation + 90) % 360
            updateImageMatrix()
        }

        rotation = savedInstanceState?.getInt("rotation") ?: 0
        savedInstanceState?.getString("imageUri")?.let { loadImage(Uri.parse(it)) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("imageUri", selectedUri?.toString())
        outState.putInt("rotation", rotation)
        super.onSaveInstanceState(outState)
    }

    private fun loadImage(uri: Uri) {
        loadJob?.cancel()
        selectedUri = uri
        binding.ivImage.setImageDrawable(null)
        binding.btnRotate.isEnabled = false
        binding.textPreviewStatus.setText(R.string.loading_image)
        binding.textPreviewStatus.isVisible = true

        loadJob = lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                try {
                    decodePreview(uri)
                } catch (_: IOException) {
                    null
                } catch (_: SecurityException) {
                    null
                }
            }

            if (bitmap == null) {
                selectedUri = null
                binding.textPreviewStatus.setText(R.string.image_failed)
                return@launch
            }

            binding.ivImage.setImageBitmap(bitmap)
            binding.textPreviewStatus.isVisible = false
            binding.btnRotate.isEnabled = true
            updateImageMatrix()
        }
    }

    private fun decodePreview(uri: Uri): Bitmap? {
        val maxSize = 1600
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) {
                    decoder, info, _ ->
                val largestSide = maxOf(info.size.width, info.size.height)
                if (largestSide > maxSize) {
                    val scale = maxSize.toDouble() / largestSide
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
        }

        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        if (options.outWidth <= 0 || options.outHeight <= 0) return null

        options.inJustDecodeBounds = false
        options.inSampleSize = 1
        val largestSide = maxOf(options.outWidth, options.outHeight)
        while (largestSide / options.inSampleSize > maxSize) {
            options.inSampleSize *= 2
        }
        return contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }
    }

    private fun updateImageMatrix() {
        val image = binding.ivImage
        val drawable = image.drawable ?: return
        if (image.width == 0 || image.height == 0) return

        val source = RectF(0f, 0f, drawable.intrinsicWidth.toFloat(), drawable.intrinsicHeight.toFloat())
        val matrix = Matrix().apply { setRotate(rotation.toFloat(), source.centerX(), source.centerY()) }
        val rotated = RectF(source)
        matrix.mapRect(rotated)

        val preview = RectF(0f, 0f, image.width.toFloat(), image.height.toFloat())
        val fit = Matrix().apply { setRectToRect(rotated, preview, Matrix.ScaleToFit.CENTER) }
        matrix.postConcat(fit)
        image.imageMatrix = matrix
    }
}
