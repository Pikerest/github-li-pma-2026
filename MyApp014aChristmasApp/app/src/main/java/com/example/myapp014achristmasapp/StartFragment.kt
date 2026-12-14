package com.example.myapp014achristmasapp

import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.myapp014achristmasapp.databinding.FragmentStartBinding
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class StartFragment : Fragment(R.layout.fragment_start) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentStartBinding.bind(view)
        binding.titleTree.setImageDrawable(BitmapDrawable(resources, ForestSprites.festivePine).apply {
            isFilterBitmap = false
        })
        val scores = ScoreDb.get(requireContext()).dao()
        binding.btnStart.setOnClickListener {
            binding.btnStart.isEnabled = false
            findNavController().navigate(R.id.action_start_to_game)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                scores.topRuns()
                    .catch { binding.textBest.setText(R.string.leaderboard_load_error) }
                    .collect { runs ->
                        val best = runs.firstOrNull()
                        binding.textBest.text = if (best == null) {
                            getString(R.string.start_no_record)
                        } else {
                            getString(R.string.start_best, formatRunTime(best.durationMillis))
                        }
                    }
            }
        }
    }
}
