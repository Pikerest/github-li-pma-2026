package com.example.myapp012arandomapp

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.example.myapp012arandomapp.databinding.ActivityChoiceBinding

class ChoiceActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChoiceBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityChoiceBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applyScreenInsets()

        binding.btnDraw.setOnClickListener { drawChoice() }
        binding.btnBack.setOnClickListener { finish() }
    }

    private fun drawChoice() {
        val options = binding.etOptions.text?.toString().orEmpty().lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()

        if (options.size < 2) {
            binding.inputOptions.error = getString(R.string.options_required)
            return
        }

        binding.inputOptions.error = null
        binding.textResult.text = getString(R.string.draw_result, options.random())
    }
}
