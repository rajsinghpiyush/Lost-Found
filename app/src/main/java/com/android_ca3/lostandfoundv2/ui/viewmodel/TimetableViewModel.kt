package com.android_ca3.lostandfoundv2.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android_ca3.lostandfoundv2.data.model.TimetableItem
import com.android_ca3.lostandfoundv2.data.repository.TimetableRepository
import com.android_ca3.lostandfoundv2.reminder.ReminderScheduler
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

class TimetableViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TimetableRepository(application.applicationContext)
    private var currentUserId: String = ""
    private var syncJob: Job? = null

    private val _timetable = MutableStateFlow<List<TimetableItem>>(emptyList())
    val timetable: StateFlow<List<TimetableItem>> = _timetable.asStateFlow()

    private val initialDay = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
    private val _selectedDay = MutableStateFlow(if (initialDay in 1..7) initialDay else 2)
    val selectedDay: StateFlow<Int> = _selectedDay.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage: StateFlow<String?> = _userMessage.asStateFlow()

    init {
        ReminderScheduler.createNotificationChannel(application.applicationContext)
    }

    fun initForUser(userId: String) {
        if (currentUserId == userId && syncJob?.isActive == true) return
        currentUserId = userId
        syncJob?.cancel()

        if (userId.isBlank()) {
            _timetable.value = emptyList()
            return
        }

        syncJob = viewModelScope.launch {
            _isLoading.value = true
            repository.getTimetableFlow(userId).collect { items ->
                _timetable.value = items
                _isLoading.value = false
            }
        }
    }

    fun selectDay(dayOfWeek: Int) {
        _selectedDay.value = dayOfWeek
    }

    fun clearMessage() {
        _userMessage.value = null
    }

    fun addOrUpdateClass(
        subject: String,
        classroom: String,
        dayOfWeek: Int,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        belongings: List<String>,
        notifyOnEnd: Boolean = true,
        notifyOnStart: Boolean = true,
        existingId: String = ""
    ) {
        if (currentUserId.isBlank()) return
        if (subject.isBlank()) {
            _userMessage.value = "Subject name cannot be empty"
            return
        }

        viewModelScope.launch {
            val item = TimetableItem(
                id = existingId,
                userId = currentUserId,
                subject = subject.trim(),
                classroom = classroom.trim(),
                dayOfWeek = dayOfWeek,
                startHour = startHour,
                startMinute = startMinute,
                endHour = endHour,
                endMinute = endMinute,
                belongings = belongings.ifEmpty { listOf("Bag", "Bottle", "Books", "Keys") },
                notifyOnEnd = notifyOnEnd,
                notifyOnStart = notifyOnStart,
                isActive = true
            )

            repository.addOrUpdateClass(currentUserId, item)
                .onSuccess {
                    _userMessage.value = "Class reminder saved successfully!"
                }
                .onFailure {
                    _userMessage.value = "Could not save: ${it.localizedMessage}"
                }
        }
    }

    fun importBatchClasses(items: List<TimetableItem>) {
        if (currentUserId.isBlank() || items.isEmpty()) return
        viewModelScope.launch {
            _isLoading.value = true
            var count = 0
            for (item in items) {
                repository.addOrUpdateClass(currentUserId, item.copy(userId = currentUserId))
                    .onSuccess { count++ }
            }
            _isLoading.value = false
            _userMessage.value = "Imported $count classes into timetable!"
        }
    }

    fun deleteClass(item: TimetableItem) {
        if (currentUserId.isBlank()) return
        viewModelScope.launch {
            repository.deleteClass(currentUserId, item)
                .onSuccess {
                    _userMessage.value = "Class removed"
                }
                .onFailure {
                    _userMessage.value = "Failed to delete: ${it.localizedMessage}"
                }
        }
    }

    fun toggleClassActive(item: TimetableItem, isActive: Boolean) {
        if (currentUserId.isBlank()) return
        viewModelScope.launch {
            repository.toggleClassActive(currentUserId, item, isActive)
        }
    }

    fun testImmediateNotification() {
        ReminderScheduler.triggerTestNotification(getApplication<Application>().applicationContext)
        _userMessage.value = "Notification sent! Check your notification shade."
    }

    fun testDelayedAlert(delaySeconds: Int = 5) {
        ReminderScheduler.scheduleDelayedDemoAlert(getApplication<Application>().applicationContext, delaySeconds)
        _userMessage.value = "Alert scheduled for $delaySeconds seconds from now! Lock or exit app to test."
    }
}
