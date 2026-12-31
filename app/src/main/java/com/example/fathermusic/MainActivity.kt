package com.example.fathermusic

import android.media.MediaScannerConnection
import android.os.Bundle
import android.os.Environment
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val etUrl = findViewById<EditText>(R.id.etUrl)
        val btnDownload = findViewById<Button>(R.id.btnDownload)
        val tvStatus = findViewById<TextView>(R.id.tvStatus)

        try {
            YoutubeDL.getInstance().init(this)
            FFmpeg.getInstance().init(this)
        } catch (e: Exception) {
            tvStatus.text = "Помилка запуску: ${e.message}"
            btnDownload.isEnabled = false
        }

        btnDownload.setOnClickListener {
            val url = etUrl.text.toString().trim()
            if (url.isEmpty()) {
                tvStatus.text = "Спочатку встав посилання"
                return@setOnClickListener
            }

            btnDownload.isEnabled = false
            tvStatus.text = "Завантаження та конвертація в MP3..."

            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    try {
        YoutubeDL.getInstance().updateYoutubeDL(this@MainActivity, YoutubeDL.UpdateChannel.NIGHTLY)
    } catch (_: Exception) { }
    val outDir = resolveOutputDir()

                    val request = YoutubeDLRequest(url).apply {
                        addOption("-f", "bestaudio/best")
                        addOption("-x")
                        addOption("--audio-format", "mp3")
                        addOption("--audio-quality", "0")
                        addOption("-o", "${outDir.absolutePath}/%(title)s.%(ext)s")
                        addOption("--no-mtime")
                    }

                    YoutubeDL.getInstance().execute(request) { progress, _, _ ->
                        runOnUiThread {
                            if (progress >= 0) {
                                tvStatus.text = "Обробка: ${progress.toInt()}%"
                            }
                        }
                    }

                    MediaScannerConnection.scanFile(
                        this@MainActivity,
                        arrayOf(outDir.absolutePath),
                        null,
                        null
                    )

                    withContext(Dispatchers.Main) {
                        tvStatus.text = "Готово! Збережено в: ${outDir.absolutePath}"
                        etUrl.text.clear()
                        btnDownload.isEnabled = true
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        tvStatus.text = "Помилка: ${e.message}"
                        btnDownload.isEnabled = true
                    }
                }
            }
        }
    }

    private fun resolveOutputDir(): File {
        val publicMusic = Environment.getExternalStoragePublicDirectory(
            Environment.DIRECTORY_MUSIC
        )
        if (canWriteDir(publicMusic)) return publicMusic

        val appMusic = getExternalFilesDir(Environment.DIRECTORY_MUSIC)
        if (appMusic != null && canWriteDir(appMusic)) return appMusic

        return File(cacheDir, "downloads").apply { mkdirs() }
    }

    private fun canWriteDir(dir: File): Boolean {
        return try {
            if (!dir.exists() && !dir.mkdirs()) return false
            val probe = File(dir, ".write_test_${System.nanoTime()}")
            probe.createNewFile().also { created -> if (created) probe.delete() }
        } catch (_: Exception) {
            false
        }
    }
}