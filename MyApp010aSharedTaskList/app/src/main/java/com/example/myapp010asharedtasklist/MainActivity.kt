package com.example.myapp010asharedtasklist

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.myapp010asharedtasklist.databinding.ActivityMainBinding
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val tasks by lazy { FirebaseFirestore.getInstance().collection("tasks_2026") }
    private val adapter = TaskAdapter(::markCompleted, ::deleteTask)
    private var listener: ListenerRegistration? = null
    private var previousTasks: Map<String, Task> = emptyMap()
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val padding = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            view.updatePadding(padding.left, padding.top, padding.right, padding.bottom)
            insets
        }

        binding.recyclerViewTasks.layoutManager = LinearLayoutManager(this)
        binding.recyclerViewTasks.adapter = adapter
        binding.spinnerPriority.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            TaskPriority.entries.map { getString(it.label) }
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        if (savedInstanceState == null) {
            binding.spinnerPriority.setSelection(TaskPriority.NORMAL.ordinal)
        }
        binding.btnAddTask.setOnClickListener { addTask() }

        createNotificationChannel()
        if (savedInstanceState == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        listenForTasks()
    }

    override fun onDestroy() {
        listener?.remove()
        super.onDestroy()
    }

    private fun listenForTasks() {
        listener = tasks.addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null) {
                binding.textStatus.setText(R.string.load_failed)
                binding.textStatus.isVisible = true
                return@addSnapshotListener
            }

            val currentTasks = snapshot.documents.mapNotNull { document ->
                val data = document.data ?: return@mapNotNull null
                val title = data["title"] as? String ?: return@mapNotNull null
                Task(
                    id = document.id,
                    title = title,
                    completed = data["completed"] as? Boolean ?: false,
                    priority = TaskPriority.fromFirestore(data["priority"] as? String)
                )
            }
            currentTasks.filter { it.completed && previousTasks[it.id]?.completed == false }
                .forEach(::showCompletedNotification)
            previousTasks = currentTasks.associateBy { it.id }

            adapter.submitList(currentTasks)
            binding.textStatus.setText(R.string.empty_tasks)
            binding.textStatus.isVisible = currentTasks.isEmpty()
        }
    }

    private fun addTask() {
        val title = binding.editTitle.text?.toString()?.trim().orEmpty()
        if (title.isEmpty()) {
            binding.inputTitle.error = getString(R.string.title_required)
            return
        }

        val priority = TaskPriority.entries[binding.spinnerPriority.selectedItemPosition]
        binding.inputTitle.error = null
        binding.editTitle.text?.clear()
        tasks.add(
            mapOf("title" to title, "completed" to false, "priority" to priority.firestoreValue)
        ).addOnFailureListener {
            if (binding.editTitle.text.isNullOrBlank()) {
                binding.editTitle.setText(title)
            }
            showWriteError()
        }
    }

    private fun markCompleted(task: Task, completed: Boolean) {
        tasks.document(task.id).update("completed", completed)
            .addOnFailureListener { showWriteError() }
    }

    private fun deleteTask(task: Task) {
        tasks.document(task.id).delete()
            .addOnFailureListener { showWriteError() }
    }

    private fun showWriteError() {
        Toast.makeText(this, R.string.write_failed, Toast.LENGTH_SHORT).show()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                TASKS_CHANNEL,
                getString(R.string.task_notifications),
                NotificationManager.IMPORTANCE_DEFAULT
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun showCompletedNotification(task: Task) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, TASKS_CHANNEL)
            .setSmallIcon(R.drawable.ic_task_done)
            .setContentTitle(getString(R.string.task_completed))
            .setContentText(getString(R.string.task_completed_message, task.title))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(this).notify(task.id, 0, notification)
    }

    companion object {
        private const val TASKS_CHANNEL = "tasks_channel"
    }
}
