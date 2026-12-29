package com.jonagram.tv.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.jonagram.tv.databinding.ActivitySettingsMenuBinding

class AppearanceActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsMenuBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsMenuBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.tvSettingsTitle.text = "Modificar apariencia"
        binding.btnBackSettings.setOnClickListener { finish() }
        binding.btnPrimaryOption.text = "Modificar pantalla de carga"
        binding.btnPrimaryOption.setOnClickListener {
            startActivity(Intent(this, SplashPickerActivity::class.java))
        }
        binding.btnPrimaryOption.requestFocus()
    }
}
