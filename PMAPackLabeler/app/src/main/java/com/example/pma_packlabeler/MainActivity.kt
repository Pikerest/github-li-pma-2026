package com.example.pma_packlabeler

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.example.pma_packlabeler.databinding.ActivityMainBinding
import com.google.android.material.tabs.TabLayout

// Hlavní aktivita jen přepíná záložky. Obsah záložek jsou fragmenty Tisk, Historie a Šablony.
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Odsazení lišt od klávesnice
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, keyboard.bottom))
            insets
        }

        // Otočením displeje obnoví systém fragment my jen vybereme odpovídající záložku
        if (savedInstanceState == null) show(PrintFragment())
        val current = when (supportFragmentManager.findFragmentById(R.id.fragmentContainer)) {
            is HistoryFragment -> 1
            is TemplatesFragment -> 2
            else -> 0
        }
        binding.tabs.getTabAt(current)?.select()

        binding.tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                show(
                    when (tab.position) {
                        1 -> HistoryFragment()
                        2 -> TemplatesFragment()
                        else -> PrintFragment()
                    }
                )
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
    }

    private fun show(fragment: Fragment) {
        supportFragmentManager.beginTransaction().replace(R.id.fragmentContainer, fragment).commitNow()
    }
}
