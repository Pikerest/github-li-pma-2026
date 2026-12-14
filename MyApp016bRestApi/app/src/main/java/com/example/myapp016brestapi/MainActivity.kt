package com.example.myapp016brestapi

import android.os.Bundle
import android.widget.ArrayAdapter
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.google.gson.JsonParseException
import com.example.myapp016brestapi.databinding.ActivityMainBinding
import java.io.IOException
import kotlinx.coroutines.launch
import retrofit2.HttpException

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.spinnerCategory.adapter = ArrayAdapter.createFromResource(
            this, R.array.joke_categories, android.R.layout.simple_spinner_item
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }

        binding.btnLoadJoke.setOnClickListener { loadJoke() }
        loadJoke()
    }

    private fun loadJoke() {
        val category = binding.spinnerCategory.selectedItem.toString()
        lifecycleScope.launch {
            binding.progressBar.isVisible = true
            binding.btnLoadJoke.isEnabled = false
            try {
                val joke = RetrofitInstance.api.getJokeByCategory(category)
                if (joke.error || joke.setup.isNullOrBlank() || joke.delivery.isNullOrBlank()) {
                    showError(R.string.invalid_response)
                } else {
                    binding.tvSetup.text = joke.setup
                    binding.tvDelivery.text = joke.delivery
                    binding.tvDelivery.isVisible = true
                }
            } catch (_: HttpException) {
                showError(R.string.load_failed)
            } catch (_: JsonParseException) {
                showError(R.string.invalid_response)
            } catch (_: IOException) {
                showError(R.string.load_failed)
            } finally {
                binding.progressBar.isVisible = false
                binding.btnLoadJoke.isEnabled = true
            }
        }
    }

    private fun showError(message: Int) {
        binding.tvSetup.setText(message)
        binding.tvDelivery.text = ""
        binding.tvDelivery.isVisible = false
    }
}
