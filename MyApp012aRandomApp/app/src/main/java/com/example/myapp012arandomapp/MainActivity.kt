package com.example.myapp012arandomapp

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.myapp012arandomapp.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var secretNumber = 0
    private var attempts = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applyScreenInsets()

        secretNumber = savedInstanceState?.getInt("secretNumber") ?: (1..10).random()
        attempts = savedInstanceState?.getInt("attempts") ?: 0
        showAttempts()

        binding.btnCheck.setOnClickListener { checkGuess() }
        binding.etGuess.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) {
                checkGuess()
                true
            } else {
                false
            }
        }
        binding.btnChoices.setOnClickListener {
            startActivity(Intent(this, ChoiceActivity::class.java))
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("secretNumber", secretNumber)
        outState.putInt("attempts", attempts)
        super.onSaveInstanceState(outState)
    }

    private fun checkGuess() {
        val guess = binding.etGuess.text?.toString()?.trim()?.toIntOrNull()
        if (guess == null || guess !in 1..10) {
            Toast.makeText(this, R.string.invalid_guess, Toast.LENGTH_SHORT).show()
            return
        }

        attempts++
        val result = when {
            guess < secretNumber -> getString(R.string.guess_higher)
            guess > secretNumber -> getString(R.string.guess_lower)
            else -> {
                val message = getString(R.string.guess_correct, attempts)
                val previousNumber = secretNumber
                secretNumber = (1..10).filter { it != previousNumber }.random()
                attempts = 0
                message
            }
        }
        Toast.makeText(this, result, Toast.LENGTH_SHORT).show()
        binding.etGuess.text?.clear()
        showAttempts()
    }

    private fun showAttempts() {
        binding.textAttempts.text = getString(R.string.attempts, attempts)
    }
}

internal fun View.applyScreenInsets() {
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val padding = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
        )
        view.updatePadding(padding.left, padding.top, padding.right, padding.bottom)
        insets
    }
}
