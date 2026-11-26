package com.android_ca3.lostandfoundv2.ui.screens.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.android_ca3.lostandfoundv2.data.model.TimetableItem
import com.android_ca3.lostandfoundv2.data.model.dayOfWeekShortName
import com.android_ca3.lostandfoundv2.data.model.formatClassTime
import com.android_ca3.lostandfoundv2.ui.components.BrandPinkDeep
import com.android_ca3.lostandfoundv2.ui.components.GradientButton

private val DEFAULT_BELONGINGS_PRESETS = listOf(
    "🎒 Bag",
    "💧 Water Bottle",
    "📚 Books / Notes",
    "🔑 Keys",
    "💻 Laptop",
    "🪪 ID Card",
    "👓 Glasses",
    "📱 Phone",
    "✏️ Pen / Box",
    "🧮 Calculator",
    "🧥 Lab Coat / Jacket",
    "🔌 Charger"
)

// Days ordered starting from Monday (2) to Sunday (1)
private val ORDERED_DAYS = listOf(2, 3, 4, 5, 6, 7, 1)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddClassDialog(
    initialDay: Int = 2,
    existingItem: TimetableItem? = null,
    onDismiss: () -> Unit,
    onSave: (
        subject: String,
        classroom: String,
        dayOfWeek: Int,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        belongings: List<String>,
        notifyOnEnd: Boolean,
        notifyOnStart: Boolean,
        existingId: String
    ) -> Unit
) {
    var subject by remember { mutableStateOf(existingItem?.subject ?: "") }
    var classroom by remember { mutableStateOf(existingItem?.classroom ?: "") }
    var selectedDay by remember { mutableStateOf(existingItem?.dayOfWeek ?: initialDay) }

    // Start time
    var startHour by remember { mutableIntStateOf(existingItem?.startHour ?: 9) }
    var startMinute by remember { mutableIntStateOf(existingItem?.startMinute ?: 0) }

    // End time
    var endHour by remember { mutableIntStateOf(existingItem?.endHour ?: 10) }
    var endMinute by remember { mutableIntStateOf(existingItem?.endMinute ?: 0) }

    // Belongings
    val selectedBelongings = remember {
        mutableStateListOf<String>().apply {
            if (existingItem != null && existingItem.belongings.isNotEmpty()) {
                addAll(existingItem.belongings)
            } else {
                addAll(listOf("🎒 Bag", "💧 Water Bottle", "📚 Books / Notes", "🔑 Keys"))
            }
        }
    }
    var customItemInput by remember { mutableStateOf("") }

    var notifyOnEnd by remember { mutableStateOf(existingItem?.notifyOnEnd ?: true) }
    var notifyOnStart by remember { mutableStateOf(existingItem?.notifyOnStart ?: true) }

    var showError by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.90f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = if (existingItem != null) "Edit Class Reminder" else "Add Class & Belongings",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Get notified to collect your belongings",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Scrollable content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Subject Field
                    OutlinedTextField(
                        value = subject,
                        onValueChange = {
                            subject = it
                            if (showError) showError = false
                        },
                        label = { Text("Subject / Class Name *") },
                        placeholder = { Text("e.g. Data Structures, Physics") },
                        leadingIcon = { Icon(Icons.Default.School, contentDescription = null, tint = BrandPinkDeep) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        isError = showError && subject.isBlank(),
                        singleLine = true
                    )

                    // Classroom / Lab Field
                    OutlinedTextField(
                        value = classroom,
                        onValueChange = { classroom = it },
                        label = { Text("Classroom / Lab Location") },
                        placeholder = { Text("e.g. Room 304, Computer Lab 2") },
                        leadingIcon = { Icon(Icons.Default.Place, contentDescription = null, tint = BrandPinkDeep) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true
                    )

                    // Day of Week Picker
                    Column {
                        Text(
                            text = "Day of the Week",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ORDERED_DAYS.forEach { day ->
                                val isSelected = day == selectedDay
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isSelected) BrandPinkDeep
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                        )
                                        .clickable { selectedDay = day }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = dayOfWeekShortName(day),
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }

                    // Class Times
                    Text(
                        text = "Class Schedule",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Start Time Selector
                        TimeSelectChip(
                            label = "Starts At",
                            hour = startHour,
                            minute = startMinute,
                            modifier = Modifier.weight(1f),
                            onTimeChange = { h, m ->
                                startHour = h
                                startMinute = m
                            }
                        )

                        // End Time Selector
                        TimeSelectChip(
                            label = "Ends At (Alarm)",
                            hour = endHour,
                            minute = endMinute,
                            modifier = Modifier.weight(1f),
                            onTimeChange = { h, m ->
                                endHour = h
                                endMinute = m
                            }
                        )
                    }

                    // Belongings to Collect Section
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.05f))
                            .padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Backpack, contentDescription = null, tint = BrandPinkDeep, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Belongings to Collect & Remember",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Tap to toggle what you carry for this class:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                        )

                        // Preset chips flow
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DEFAULT_BELONGINGS_PRESETS.forEach { preset ->
                                val isChecked = selectedBelongings.contains(preset)
                                FilterChip(
                                    selected = isChecked,
                                    onClick = {
                                        if (isChecked) selectedBelongings.remove(preset)
                                        else selectedBelongings.add(preset)
                                    },
                                    label = { Text(preset, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BrandPinkDeep.copy(alpha = 0.18f),
                                        selectedLabelColor = BrandPinkDeep
                                    )
                                )
                            }
                        }

                        // Add Custom Item Field
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customItemInput,
                                onValueChange = { customItemInput = it },
                                placeholder = { Text("Add custom item (e.g. Lab Coat)", style = MaterialTheme.typography.bodySmall) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val trimmed = customItemInput.trim()
                                    if (trimmed.isNotBlank() && !selectedBelongings.contains(trimmed)) {
                                        selectedBelongings.add(trimmed)
                                        customItemInput = ""
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandPinkDeep),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Text("+ Add")
                            }
                        }
                    }

                    // Notification Options
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Notification Preferences",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("🔔 Alert when class ends", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("Remind to pack up & collect items before leaving", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = notifyOnEnd,
                                onCheckedChange = { notifyOnEnd = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = BrandPinkDeep)
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("📚 Alert when class starts", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("Remind to bring belongings to classroom", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = notifyOnStart,
                                onCheckedChange = { notifyOnStart = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = BrandPinkDeep)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Cancel")
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        GradientButton(
                            text = if (existingItem != null) "Update" else "Save",
                            onClick = {
                                if (subject.isBlank()) {
                                    showError = true
                                } else {
                                    onSave(
                                        subject.trim(),
                                        classroom.trim(),
                                        selectedDay,
                                        startHour,
                                        startMinute,
                                        endHour,
                                        endMinute,
                                        selectedBelongings.toList(),
                                        notifyOnEnd,
                                        notifyOnStart,
                                        existingItem?.id ?: ""
                                    )
                                    onDismiss()
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeSelectChip(
    label: String,
    hour: Int,
    minute: Int,
    modifier: Modifier = Modifier,
    onTimeChange: (hour: Int, minute: Int) -> Unit
) {
    var showTimeDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                .clickable { showTimeDialog = true }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatClassTime(hour, minute),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            Icon(
                Icons.Default.Schedule,
                contentDescription = null,
                tint = BrandPinkDeep,
                modifier = Modifier.size(18.dp)
            )
        }
    }

    if (showTimeDialog) {
        SimpleTimePickerDialog(
            initialHour = hour,
            initialMinute = minute,
            onDismiss = { showTimeDialog = false },
            onConfirm = { h, m ->
                onTimeChange(h, m)
                showTimeDialog = false
            }
        )
    }
}

@Composable
private fun SimpleTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    var selectedHour by remember { mutableIntStateOf(initialHour) }
    var selectedMinute by remember { mutableIntStateOf(initialMinute) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Time", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = formatClassTime(selectedHour, selectedMinute),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = BrandPinkDeep
                )

                // Quick Hour Buttons (8 AM to 6 PM)
                Text("Select Hour:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (8..18).forEach { h ->
                        val isSelected = selectedHour == h
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isSelected) BrandPinkDeep else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { selectedHour = h }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (h > 12) "${h - 12} PM" else if (h == 12) "12 PM" else "$h AM",
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                // Quick Minute Buttons
                Text("Select Minute:", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 15, 30, 45, 50, 55).forEach { m ->
                        val isSelected = selectedMinute == m
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) BrandPinkDeep else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { selectedMinute = m }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = ":${m.toString().padStart(2, '0')}",
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedHour, selectedMinute) },
                colors = ButtonDefaults.buttonColors(containerColor = BrandPinkDeep)
            ) {
                Text("Set Time")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
