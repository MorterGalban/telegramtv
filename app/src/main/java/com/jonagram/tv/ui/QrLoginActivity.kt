package com.jonagram.tv.ui

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.jonagram.tv.JonaGramApp
import com.jonagram.tv.data.tdlib.TdlibAuthState
import com.jonagram.tv.databinding.ActivityQrLoginBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class QrLoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityQrLoginBinding
    private var startedAlreadyReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityQrLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val tdlibRepo = (application as JonaGramApp).tdlibRepository
        tdlibRepo.startClient()
        startedAlreadyReady = tdlibRepo.isReady()

        binding.btnSubmitPassword.setOnClickListener {
            val pass = binding.etPassword2Fa.text?.toString().orEmpty()
            tdlibRepo.submitTwoFactorPassword(pass)
        }

        binding.btnBackAccount.setOnClickListener {
            finish()
        }

        binding.btnLogout.setOnClickListener {
            startedAlreadyReady = false
            (application as JonaGramApp).clearAllCaches()
            tdlibRepo.logout()
            Toast.makeText(this, "Cerrando sesión...", Toast.LENGTH_SHORT).show()
        }

        lifecycleScope.launch {
            tdlibRepo.authState.collectLatest { state ->
                when (state) {
                    is TdlibAuthState.Connecting -> {
                        binding.panelQrScan.visibility = View.VISIBLE
                        binding.panelPassword2Fa.visibility = View.GONE
                        binding.panelAccountConnected.visibility = View.GONE
                        binding.tvQrStatus.text = "Conectando con Telegram..."
                    }
                    is TdlibAuthState.WaitQrScan -> {
                        startedAlreadyReady = false
                        binding.panelQrScan.visibility = View.VISIBLE
                        binding.panelPassword2Fa.visibility = View.GONE
                        binding.panelAccountConnected.visibility = View.GONE
                        binding.tvQrStatus.text = "Escanea este código con Telegram"
                        binding.ivQrCode.setImageBitmap(generateQrBitmap(state.qrLink, 320))
                    }
                    is TdlibAuthState.WaitPassword -> {
                        startedAlreadyReady = false
                        binding.panelQrScan.visibility = View.GONE
                        binding.panelPassword2Fa.visibility = View.VISIBLE
                        binding.panelAccountConnected.visibility = View.GONE
                        binding.tvPasswordHint.text = if (state.hint.isNotBlank()) {
                            "Contraseña 2FA (Pista: ${state.hint})"
                        } else {
                            "Ingresa tu contraseña de verificación en 2 pasos"
                        }
                        binding.etPassword2Fa.requestFocus()
                    }
                    is TdlibAuthState.Ready -> {
                        if (startedAlreadyReady) {
                            binding.panelQrScan.visibility = View.GONE
                            binding.panelPassword2Fa.visibility = View.GONE
                            binding.panelAccountConnected.visibility = View.VISIBLE
                            binding.btnLogout.requestFocus()
                        } else {
                            Toast.makeText(
                                this@QrLoginActivity,
                                "Telegram conectado",
                                Toast.LENGTH_SHORT
                            ).show()
                            finish()
                        }
                    }
                    is TdlibAuthState.Error -> {
                        binding.tvQrStatus.text = "Error: ${state.message}"
                    }
                }
            }
        }
    }

    private fun generateQrBitmap(content: String, sizePx: Int): Bitmap {
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
            }
        }
        return bmp
    }
}
