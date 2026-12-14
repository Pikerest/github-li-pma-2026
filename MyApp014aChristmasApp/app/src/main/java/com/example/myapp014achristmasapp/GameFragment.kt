package com.example.myapp014achristmasapp

import android.app.Application
import android.os.Bundle
import android.view.Choreographer
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.fragment.findNavController
import com.example.myapp014achristmasapp.databinding.FragmentGameBinding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class GameFragment : Fragment(R.layout.fragment_game) {

    private val model: GameViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentGameBinding.bind(view)
        val game = model.game
        var drawnTime = -1L
        var drawnStatus = 0

        fun render() {
            binding.gameBoard.render(game.frame)
            binding.chasePressure.progress = ((1f - game.gap) * 100).toInt()

            val displayedTime = game.elapsedMillis / 100
            if (displayedTime != drawnTime) {
                binding.textTime.text = getString(R.string.game_time, formatRunTime(game.elapsedMillis))
                drawnTime = displayedTime
            }

            val status = when {
                game.caught -> R.string.result_saving
                !game.started -> R.string.game_ready
                game.hitFlash && game.lastHit == ObstacleKind.PINE -> R.string.game_hit_tree
                game.hitFlash && game.lastHit == ObstacleKind.STUMP -> R.string.game_hit_stump
                game.hitFlash -> R.string.game_hit_snow
                else -> R.string.game_running
            }
            if (status != drawnStatus) {
                binding.textStatus.setText(status)
                drawnStatus = status
            }

            if (game.caught) {
                model.record(game.elapsedMillis)
                val saved = model.saved ?: return
                val navigation = findNavController()
                if (navigation.currentDestination?.id == R.id.gameFragment) {
                    navigation.navigate(
                        R.id.action_game_to_result,
                        Bundle().apply {
                            putLong("durationMillis", game.elapsedMillis)
                            putBoolean("saved", saved)
                        }
                    )
                }
            }
        }

        binding.gameBoard.onSteer = game::steer
        binding.btnMenu.setOnClickListener {
            findNavController().popBackStack(R.id.startFragment, false)
        }

        render()
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                try {
                    while (isActive) {
                        game.tick(nextFrame())
                        render()
                    }
                } finally {
                    game.pause()
                }
            }
        }
    }

    private suspend fun nextFrame(): Long = suspendCancellableCoroutine { continuation ->
        val choreographer = Choreographer.getInstance()
        val callback = Choreographer.FrameCallback { continuation.resume(it) }
        continuation.invokeOnCancellation { choreographer.removeFrameCallback(callback) }
        choreographer.postFrameCallback(callback)
    }
}

class GameViewModel(application: Application) : AndroidViewModel(application) {

    val game = ForestRunner()
    var saved: Boolean? = null
        private set
    private var recording = false

    fun record(durationMillis: Long) {
        if (recording) return
        recording = true

        viewModelScope.launch {
            saved = try {
                ScoreDb.get(getApplication()).dao().saveTime(durationMillis)
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
        }
    }
}
