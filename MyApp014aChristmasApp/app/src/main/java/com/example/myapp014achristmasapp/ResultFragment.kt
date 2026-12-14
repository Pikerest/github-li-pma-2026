package com.example.myapp014achristmasapp

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.myapp014achristmasapp.databinding.FragmentResultBinding
import java.util.Locale
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class ResultFragment : Fragment(R.layout.fragment_result) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentResultBinding.bind(view)
        val args = requireArguments()
        val time = formatRunTime(args.getLong("durationMillis"))
        val saved = args.getBoolean("saved")

        binding.textResultTitle.setText(R.string.result_caught)
        binding.textResultTime.text = getString(R.string.result_time, time)
        binding.textResultDetail.text = listOf(
            getString(R.string.result_caught_detail),
            if (!saved) getString(R.string.result_save_error) else null
        ).filterNotNull().joinToString("\n")
        binding.btnRetry.setOnClickListener {
            binding.btnRetry.isEnabled = false
            findNavController().navigate(R.id.action_result_to_game)
        }
        binding.btnHome.setOnClickListener {
            findNavController().popBackStack(R.id.startFragment, false)
        }

        val scores = ScoreDb.get(requireContext()).dao()
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                scores.topRuns()
                    .catch { binding.textLeaderboard.setText(R.string.leaderboard_load_error) }
                    .collect { runs ->
                        binding.textLeaderboard.text = if (runs.isEmpty()) {
                            getString(R.string.leaderboard_empty)
                        } else {
                            runs.mapIndexed { index, score ->
                                getString(R.string.score_entry, index + 1, formatRunTime(score.durationMillis))
                            }.joinToString("\n")
                        }
                    }
            }
        }
    }
}

internal fun formatRunTime(durationMillis: Long): String =
    String.format(Locale.getDefault(), "%.2f s", durationMillis / 1000.0)
