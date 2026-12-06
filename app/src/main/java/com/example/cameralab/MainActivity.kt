package com.example.cameralab

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private lateinit var previewView: PreviewView
    private lateinit var captureButton: Button
    private lateinit var uploadButton: Button
    private lateinit var statusText: TextView
    private lateinit var serverUrl: EditText
    private lateinit var tokenInput: EditText

    private var imageCapture: ImageCapture? = null
    private var latestPhoto: File? = null
    private lateinit var cameraExecutor: ExecutorService

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera()
            else statusText.text = "Permiso de cámara denegado. Actívalo en Ajustes para usar el laboratorio."
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        previewView = findViewById(R.id.viewFinder)
        captureButton = findViewById(R.id.captureButton)
        uploadButton = findViewById(R.id.uploadButton)
        statusText = findViewById(R.id.statusText)
        serverUrl = findViewById(R.id.serverUrl)
        tokenInput = findViewById(R.id.tokenInput)
        cameraExecutor = Executors.newSingleThreadExecutor()

        captureButton.setOnClickListener { takePhoto() }
        uploadButton.setOnClickListener { uploadPhoto() }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()

                provider.unbindAll()
                provider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
                statusText.text = "Cámara lista. Pulsa «Tomar fotografía» cuando quieras."
            } catch (e: Exception) {
                statusText.text = "No se pudo iniciar la cámara: ${e.localizedMessage}"
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        val capture = imageCapture ?: run {
            statusText.text = "La cámara todavía no está lista."
            return
        }
        val photo = File(cacheDir, "camera_lab_${System.currentTimeMillis()}.jpg")
        val options = ImageCapture.OutputFileOptions.Builder(photo).build()
        captureButton.isEnabled = false
        statusText.text = "Capturando fotografía…"

        capture.takePicture(options, ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onError(exception: ImageCaptureException) {
                    captureButton.isEnabled = true
                    statusText.text = "Error al capturar: ${exception.localizedMessage}"
                }

                override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                    latestPhoto = photo
                    uploadButton.isEnabled = true
                    captureButton.isEnabled = true
                    statusText.text = "Foto capturada localmente. Envíala manualmente cuando estés listo."
                }
            })
    }

    private fun uploadPhoto() {
        val photo = latestPhoto
        if (photo == null || !photo.exists()) {
            statusText.text = "Primero toma una fotografía."
            return
        }

        val endpoint = serverUrl.text.toString().trim()
        val token = tokenInput.text.toString()
        if (!endpoint.startsWith("http://") || token.isBlank()) {
            statusText.text = "Introduce la URL HTTP local y el token del servidor."
            return
        }

        uploadButton.isEnabled = false
        statusText.text = "Enviando fotografía al servidor…"

        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 10000
                    readTimeout = 15000
                    setRequestProperty("Content-Type", "image/jpeg")
                    setRequestProperty("X-Lab-Token", token)
                    setRequestProperty("Content-Length", photo.length().toString())
                }
                connection.outputStream.use { output ->
                    photo.inputStream().use { input -> input.copyTo(output) }
                }
                val code = connection.responseCode
                val message = if (code in 200..299) {
                    "Fotografía recibida por tu PC (HTTP $code)."
                } else {
                    "El servidor respondió HTTP $code. Comprueba token y dirección."
                }
                runOnUiThread {
                    statusText.text = message
                    uploadButton.isEnabled = true
                }
            } catch (e: Exception) {
                runOnUiThread {
                    statusText.text = "No se pudo enviar: ${e.localizedMessage}"
                    uploadButton.isEnabled = true
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
    }
}
