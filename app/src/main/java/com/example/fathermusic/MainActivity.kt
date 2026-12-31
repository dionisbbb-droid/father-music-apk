package com.example.fathermusic

import android.content.ContentValues
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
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
                    val tempDir = File(cacheDir, "downloads").apply {
                        mkdirs()
                        listFiles()?.forEach { it.delete() }
                    }

                    val request = YoutubeDLRequest(url).apply {
                        addOption("-f", "bestaudio/best")
                        addOption("-x")
                        addOption("--audio-format", "mp3")
                        addOption("--audio-quality", "0")
                        addOption("-o", "${tempDir.absolutePath}/%(title)s.%(ext)s")
                        addOption("--no-mtime")
                    }

                    YoutubeDL.getInstance().execute(request) { progress, _, _ ->
                        runOnUiThread {
                            if (progress >= 0) {
                                tvStatus.text = "Обробка: ${progress.toInt()}%"
                            }
                        }
                    }

                    val mp3File = tempDir.listFiles()
                        ?.firstOrNull { it.extension.equals("mp3", ignoreCase = true) }
                        ?: throw Exception("MP3-файл не знайдено після конвертації")

                    val savedInfo = saveToPublicMusic(mp3File)
                    mp3File.delete()

                    withContext(Dispatchers.Main) {
                        tvStatus.text = "Готово! $savedInfo"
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

    private fun saveToPublicMusic(sourceFile: File): String {
        val fileName = sourceFile.name

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
                put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }

            val resolver = contentResolver
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw Exception("Не вдалося створити запис у Music")

            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } ?: throw Exception("Не вдалося записати файл у Music")

            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)

            return "Збережено в Music/$fileName"
        } else {
            val musicDir = Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_MUSIC
            )
            if (!musicDir.exists()) musicDir.mkdirs()

            val target = File(musicDir, fileName)
            sourceFile.copyTo(target, overwrite = true)

            MediaScannerConnection.scanFile(
                this,
                arrayOf(target.absolutePath),
                arrayOf("audio/mpeg"),
                null
            )
            return "Збережено в ${target.absolutePath}"
        }
    }
}