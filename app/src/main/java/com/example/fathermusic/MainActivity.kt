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
                    val musicDir = Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_MUSIC
                    )
                    if (!musicDir.exists()) musicDir.mkdirs()

                    val request = YoutubeDLRequest(url).apply {
                        addOption("-f", "bestaudio/best")
                        addOption("-x")
                        addOption("--audio-format", "mp3")
                        addOption("--audio-quality", "0")
                        addOption("-o", "${musicDir.absolutePath}/%(title)s.%(ext)s")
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
                        arrayOf(musicDir.absolutePath),
                        null,
                        null
                    )

                    withContext(Dispatchers.Main) {
                        tvStatus.text = "Готово! MP3 збережено в папку Music"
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
}