package com.fjvc.productify

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fjvc.productify.databinding.FragmentTasksBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class TasksFragment : Fragment() {

    private var _binding: FragmentTasksBinding? = null
    private val binding get() = _binding!!

    private val taskViewModel: TaskViewModel by activityViewModels()
    private lateinit var taskAdapter: TaskAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTasksBinding.inflate(inflater, container, false)
        setupRecyclerView()
        setupFab()
        setupEmptyState()
        observeViewModels()
        return binding.root
    }

    private fun setupRecyclerView() {
        taskAdapter = TaskAdapter(
            onTaskClick = { task ->
                val intent = Intent(requireContext(), EditTaskActivity::class.java)
                intent.putExtra(EditTaskActivity.EXTRA_TASK_ID, task.id)
                startActivity(intent)
            },
            onCompleteClick = { task ->
                taskViewModel.completeTask(task)
            },
            onFocusClick = { task ->
                val intent = Intent(requireContext(), TimerActivity::class.java)
                intent.putExtra(TimerActivity.EXTRA_TASK_TITLE, task.title)
                startActivity(intent)
            }
        )
        binding.recyclerViewTasks.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerViewTasks.adapter = taskAdapter
        setupSwipeToComplete()
    }

    private fun setupSwipeToComplete() {
        val itemTouchHelperCallback = object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.RIGHT) {
            override fun onMove(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean = false
            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.adapterPosition
                taskViewModel.completeTask(taskAdapter.currentList[position].task)
            }
        }
        ItemTouchHelper(itemTouchHelperCallback).attachToRecyclerView(binding.recyclerViewTasks)
    }

    private fun setupFab() {
        binding.fabAddTask.setOnClickListener { openAddTask() }
    }

    private fun setupEmptyState() {
        binding.emptyStateLayout.bind(
            icon = R.drawable.ic_empty_state_tasks,
            title = R.string.tasks_empty_title,
            message = R.string.tasks_empty_message,
            actionText = R.string.empty_action_add_task,
            onAction = ::openAddTask
        )
    }

    private fun openAddTask() {
        startActivity(Intent(requireContext(), AddTaskActivity::class.java))
    }

    private fun observeViewModels() {
        taskViewModel.filteredTasksWithCategory.observe(viewLifecycleOwner) { tasksWithCategory ->
            val isEmpty = tasksWithCategory.isEmpty()
            binding.emptyStateLayout.root.setVisibleWithFade(isEmpty)
            binding.recyclerViewTasks.isVisible = !isEmpty
            taskAdapter.submitList(tasksWithCategory)
        }
    }

    private fun showFilterBottomSheet() {
        FilterTasksBottomSheet().show(childFragmentManager, "FilterTasksBottomSheet")
    }

    private fun showSortBottomSheet() {
        SortTasksBottomSheet().show(childFragmentManager, "SortTasksBottomSheet")
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.tasks_fragment_menu, menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_sort -> {
                showSortBottomSheet()
                true
            }
            R.id.action_filter -> {
                showFilterBottomSheet()
                true
            }
            R.id.action_history -> {
                startActivity(Intent(requireContext(), TaskHistoryActivity::class.java))
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}