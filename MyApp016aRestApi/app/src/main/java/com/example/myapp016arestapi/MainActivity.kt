package com.example.myapp016arestapi

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.myapp016arestapi.databinding.ActivityMainBinding
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val apiUrl = "https://v2.jokeapi.dev/joke/Programming?safe-mode&type=twopart"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnLoadJoke.setOnClickListener { loadJoke() }
        loadJoke()
    }

    private fun loadJoke() {
        lifecycleScope.launch {
            binding.progressBar.isVisible = true
            binding.btnLoadJoke.isEnabled = false
            try {
                val responseText = withContext(Dispatchers.IO) { downloadJoke() }
                val json = JSONObject(responseText)
                if (json.getBoolean("error")) {
                    showError(R.string.invalid_response)
                } else {
                    val setup = json.getString("setup")
                    val delivery = json.getString("delivery")
                    binding.tvSetup.text = setup
                    binding.tvDelivery.text = delivery
                    binding.tvDelivery.isVisible = true
                }
            } catch (_: JSONException) {
                showError(R.string.invalid_response)
            } catch (_: IOException) {
                showError(R.string.load_failed)
            } finally {
                binding.progressBar.isVisible = false
                binding.btnLoadJoke.isEnabled = true
            }
        }
    }

    private fun downloadJoke(): String {
        val connection = URL(apiUrl).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun showError(message: Int) {
        binding.tvSetup.setText(message)
        binding.tvDelivery.text = ""
        binding.tvDelivery.isVisible = false
    }
}
