package br.com.aurora.obd2freemont

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Minimal offline PDF viewer for user-selected workshop manuals. */
class ManualPdfActivity : Activity() {
    private var descriptor: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null
    private var pageIndex = 0
    private lateinit var image: ImageView
    private lateinit var pageLabel: TextView
    private lateinit var previous: Button
    private lateinit var next: Button
    private lateinit var pageInput: android.widget.EditText
    private var renderScale = 1.5f
    private var bitmap: Bitmap? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(7, 11, 24)
        window.navigationBarColor = Color.rgb(7, 11, 24)
        val uri = intent.data ?: run { finish(); return }
        pageIndex = (intent.getIntExtra("page", 1) - 1).coerceAtLeast(0)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(7, 11, 24))
            setPadding(12, 8, 12, 8)
        }
        val title = TextView(this).apply {
            text = intent.getStringExtra("title") ?: "Manual técnico"
            textSize = 15f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(4, 8, 4, 8)
        }
        pageLabel = TextView(this).apply {
            textSize = 12f; setTextColor(Color.rgb(72, 220, 255)); gravity = Gravity.CENTER
        }
        image = ImageView(this).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Página do manual técnico"
        }
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        previous = Button(this).apply { text = "‹"; isAllCaps = false; setOnClickListener { showPage(pageIndex - 1) } }
        next = Button(this).apply { text = "›"; isAllCaps = false; setOnClickListener { showPage(pageIndex + 1) } }
        pageInput = android.widget.EditText(this).apply {
            hint = "Página"; inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); setSingleLine(true)
            setTextSize(13f); gravity = Gravity.CENTER
        }
        val go = Button(this).apply {
            text = "Ir"; isAllCaps = false
            setOnClickListener { showPage((pageInput.text.toString().toIntOrNull() ?: 1) - 1) }
        }
        controls.addView(previous, LinearLayout.LayoutParams(0, -2, 0.6f))
        controls.addView(pageInput, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(go, LinearLayout.LayoutParams(0, -2, 0.6f))
        controls.addView(next, LinearLayout.LayoutParams(0, -2, 0.6f))
        val zoomControls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        zoomControls.addView(Button(this).apply {
            text = "−"; isAllCaps = false
            setOnClickListener { renderScale = (renderScale - 0.25f).coerceAtLeast(0.75f); showPage(pageIndex) }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        zoomControls.addView(Button(this).apply {
            text = "＋"; isAllCaps = false
            setOnClickListener { renderScale = (renderScale + 0.25f).coerceAtMost(3f); showPage(pageIndex) }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(title)
        root.addView(pageLabel)
        root.addView(image, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(controls)
        root.addView(zoomControls)
        setContentView(root)
        try {
            descriptor = if (uri.scheme == "file") {
                ParcelFileDescriptor.open(java.io.File(uri.path ?: throw IllegalStateException("Caminho PDF inválido.")),
                    ParcelFileDescriptor.MODE_READ_ONLY)
            } else {
                contentResolver.openFileDescriptor(uri, "r")
            } ?: throw IllegalStateException("Não foi possível abrir o PDF.")
            renderer = PdfRenderer(descriptor!!)
            if (renderer!!.pageCount <= 0) throw IllegalStateException("PDF sem páginas.")
            showPage(pageIndex.coerceAtMost(renderer!!.pageCount - 1))
        } catch (e: Exception) {
            Toast.makeText(this, "Falha ao abrir manual: ${e.message}", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun showPage(index: Int) {
        val pdf = renderer ?: return
        if (index !in 0 until pdf.pageCount) return
        try {
            val page = pdf.openPage(index)
            val width = (resources.displayMetrics.widthPixels * renderScale).toInt().coerceAtLeast(page.width)
            val height = (width.toFloat() * page.height / page.width).toInt()
            val rendered = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            rendered.eraseColor(Color.WHITE)
            page.render(rendered, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            page.close()
            bitmap?.recycle()
            bitmap = rendered
            image.setImageBitmap(rendered)
            pageIndex = index
            pageLabel.text = "Página PDF ${index + 1} de ${pdf.pageCount}"
            pageInput.setText((index + 1).toString())
            previous.isEnabled = index > 0
            next.isEnabled = index < pdf.pageCount - 1
        } catch (e: Exception) {
            Toast.makeText(this, "Não foi possível renderizar a página: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroy() {
        if (::image.isInitialized) image.setImageDrawable(null)
        bitmap?.recycle()
        bitmap = null
        renderer?.close()
        renderer = null
        descriptor?.close()
        descriptor = null
        super.onDestroy()
    }
}
