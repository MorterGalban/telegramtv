package com.jonagram.tv.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.jonagram.tv.databinding.ActivitySettingsMenuBinding

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsMenuBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsMenuBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.tvSettingsTitle.text = "Ajustes"
        binding.btnBackSettings.setOnClickListener { finish() }
        binding.btnPrimaryOption.text = "Modificar apariencia"
        binding.btnPrimaryOption.setOnClickListener {
            startActivity(Intent(this, AppearanceActivity::class.java))
        }
        binding.btnPrimaryOption.requestFocus()
    }
}
