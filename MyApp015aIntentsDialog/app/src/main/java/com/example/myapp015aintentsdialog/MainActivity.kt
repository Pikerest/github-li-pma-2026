package com.example.myapp015aintentsdialog

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.myapp015aintentsdialog.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnOpenWeb.setOnClickListener { confirmOpenWeb() }
        binding.btnDial.setOnClickListener { chooseContact() }
        binding.btnShare.setOnClickListener { shareMessage() }
    }

    private fun confirmOpenWeb() {
        AlertDialog.Builder(this)
            .setTitle(R.string.confirm_web_title)
            .setMessage(R.string.confirm_web_message)
            .setPositiveButton(R.string.yes) { _, _ ->
                startExternalActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://developer.android.com")))
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun chooseContact() {
        val contacts = resources.getStringArray(R.array.contact_names)
        val numbers = arrayOf("112", "1188", "+420123456789")
        AlertDialog.Builder(this)
            .setTitle(R.string.choose_contact)
            .setItems(contacts) { _, which ->
                val phone = Uri.fromParts("tel", numbers[which], null)
                startExternalActivity(Intent(Intent.ACTION_DIAL, phone))
            }
            .show()
    }

    private fun shareMessage() {
        val message = binding.etMessage.text?.toString()?.trim().orEmpty()
        if (message.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle(R.string.empty_message_title)
                .setMessage(R.string.empty_message)
                .setPositiveButton(android.R.string.ok, null)
                .show()
            return
        }

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        startExternalActivity(Intent.createChooser(sendIntent, getString(R.string.share_message)))
    }

    private fun startExternalActivity(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show()
        }
    }
}
