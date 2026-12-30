package com.touchbridge.app.ui.screens

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.touchbridge.app.engine.ControllerEngine
import com.touchbridge.app.model.ActionType
import com.touchbridge.app.model.ButtonMapping
import com.touchbridge.app.model.NormalizedPoint
import com.touchbridge.app.model.PlayMode
import com.touchbridge.app.ui.theme.TbAccent
import com.touchbridge.app.ui.theme.TbSecondary
import com.touchbridge.app.ui.theme.TbSurface
import com.touchbridge.app.ui.theme.TbTextSecondary
import com.touchbridge.app.ui.viewmodel.MainViewModel
import kotlin.math.roundToInt

private val PRESET_KEY_CODES = listOf(
    KeyEvent.KEYCODE_BUTTON_A,
    KeyEvent.KEYCODE_BUTTON_B,
    KeyEvent.KEYCODE_BUTTON_X,
    KeyEvent.KEYCODE_BUTTON_Y,
    KeyEvent.KEYCODE_BUTTON_L1,
    KeyEvent.KEYCODE_BUTTON_R1,
    KeyEvent.KEYCODE_BUTTON_L2,
    KeyEvent.KEYCODE_BUTTON_R2,
    KeyEvent.KEYCODE_BUTTON_START,
    KeyEvent.KEYCODE_BUTTON_SELECT,
    KeyEvent.KEYCODE_DPAD_UP,
    KeyEvent.KEYCODE_DPAD_DOWN,
    KeyEvent.KEYCODE_DPAD_LEFT,
    KeyEvent.KEYCODE_DPAD_RIGHT
)

@Composable
fun MappingStudioScreen(viewModel: MainViewModel) {
    val profiles by viewModel.profiles.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val mode by viewModel.activePlayMode.collectAsState()
    val controllerState by viewModel.controllerState.collectAsState()
    val profile = profiles.firstOrNull { it.id == prefs.selectedProfileId } ?: profiles.firstOrNull()

    var showAddDialog by remember { mutableStateOf(false) }
    var editingMapping by remember { mutableStateOf<ButtonMapping?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Mapping Studio", style = MaterialTheme.typography.headlineSmall)
                Text("Drag on canvas or tap Edit to calibrate manually", style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { viewModel.resetActiveProfileToDefaults() }) {
                Icon(Icons.Default.RestartAlt, contentDescription = "Reset to Defaults", tint = TbSecondary)
            }
            IconButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add Mapping", tint = TbAccent)
            }
        }

        // Mode selector
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { viewModel.setPlayMode(PlayMode.ATTACK) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (mode == PlayMode.ATTACK) TbAccent else Color(0xFF233042)
                )
            ) {
                Text("ATTACK", color = if (mode == PlayMode.ATTACK) Color(0xFF062318) else Color.White, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { viewModel.setPlayMode(PlayMode.DEFENCE) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (mode == PlayMode.DEFENCE) TbSecondary else Color(0xFF233042)
                )
            ) {
                Text("DEFENCE", color = if (mode == PlayMode.DEFENCE) Color(0xFF061E2C) else Color.White, fontWeight = FontWeight.Bold)
            }
        }

        if (profile == null) {
            Text("No profile loaded yet.", style = MaterialTheme.typography.bodySmall)
            return@Column
        }

        val activeMappings = profile.mappings.filter { it.mode == mode }

        // Interactive Landscape Viewport
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(20f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF101B28))
                .border(1.dp, TbSecondary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
        ) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }

            // Left Stick marker
            val stickRadiusPx = with(density) { 28.dp.toPx() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (profile.leftStick.center.x * widthPx - stickRadiusPx).roundToInt(),
                            (profile.leftStick.center.y * heightPx - stickRadiusPx).roundToInt()
                        )
                    }
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(TbSecondary.copy(alpha = 0.25f))
                    .border(2.dp, TbSecondary, CircleShape)
                    .pointerInput(profile.id, profile.leftStick.center) {
                        var cx = profile.leftStick.center.x * widthPx
                        var cy = profile.leftStick.center.y * heightPx
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            cx = (cx + dragAmount.x).coerceIn(0f, widthPx)
                            cy = (cy + dragAmount.y).coerceIn(0f, heightPx)
                            viewModel.updateLeftStickCenter(
                                NormalizedPoint(cx / widthPx, cy / heightPx)
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("LS", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }

            // Button markers
            activeMappings.forEach { mapping ->
                val markerRadiusPx = with(density) { 20.dp.toPx() }
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (mapping.position.x * widthPx - markerRadiusPx).roundToInt(),
                                (mapping.position.y * heightPx - markerRadiusPx).roundToInt()
                            )
                        }
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(TbAccent.copy(alpha = 0.28f))
                        .border(1.5.dp, TbAccent, CircleShape)
                        .pointerInput(mapping.id, mapping.position) {
                            var cx = mapping.position.x * widthPx
                            var cy = mapping.position.y * heightPx
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                cx = (cx + dragAmount.x).coerceIn(0f, widthPx)
                                cy = (cy + dragAmount.y).coerceIn(0f, heightPx)
                                viewModel.updateProfileMappingPosition(
                                    mapping.id,
                                    NormalizedPoint(cx / widthPx, cy / heightPx)
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        ControllerEngine.keyCodeLabel(mapping.keyCode).take(3),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }
        }

        Text(
            "Mappings (${activeMappings.size}) — ${mode.name}",
            style = MaterialTheme.typography.labelMedium,
            color = TbTextSecondary
        )

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(activeMappings, key = { it.id }) { m ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = TbSurface)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.label, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${ControllerEngine.keyCodeLabel(m.keyCode)} • ${m.actionType.name} • (${"%.3f".format(m.position.x)}, ${"%.3f".format(m.position.y)})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        IconButton(onClick = { editingMapping = m }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp), tint = TbAccent)
                        }
                        IconButton(onClick = { viewModel.duplicateMapping(m) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { viewModel.deleteMapping(m.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var label by remember { mutableStateOf("Custom Action") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Mapping Point") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Action Label") },
                        singleLine = true
                    )
                    Text(
                        "Adds a new tap point on ${mode.name} mode. Tap Edit afterward to assign any gamepad button or exact X/Y coordinates.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addMapping(label, KeyEvent.KEYCODE_BUTTON_A, mode, ActionType.TAP)
                    showAddDialog = false
                }) {
                    Text("Add")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }

    editingMapping?.let { original ->
        EditMappingDialog(
            mapping = original,
            lastPressedKeyCode = controllerState.lastKeyCode,
            onDismiss = { editingMapping = null },
            onSave = { updated ->
                viewModel.updateMapping(updated)
                editingMapping = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditMappingDialog(
    mapping: ButtonMapping,
    lastPressedKeyCode: Int?,
    onDismiss: () -> Unit,
    onSave: (ButtonMapping) -> Unit
) {
    var label by remember(mapping.id) { mutableStateOf(mapping.label) }
    var selectedKeyCode by remember(mapping.id) { mutableIntStateOf(mapping.keyCode) }
    var selectedAction by remember(mapping.id) { mutableStateOf(mapping.actionType) }
    var selectedMode by remember(mapping.id) { mutableStateOf(mapping.mode) }
    var posX by remember(mapping.id) { mutableFloatStateOf(mapping.position.x) }
    var posY by remember(mapping.id) { mutableFloatStateOf(mapping.position.y) }
    var durationMs by remember(mapping.id) { mutableFloatStateOf(mapping.durationMs.toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manual Button Calibration") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Assigned Button: ${ControllerEngine.keyCodeLabel(selectedKeyCode)} (code $selectedKeyCode)", style = MaterialTheme.typography.bodySmall)
                if (lastPressedKeyCode != null && lastPressedKeyCode != selectedKeyCode) {
                    OutlinedButton(onClick = { selectedKeyCode = lastPressedKeyCode }, modifier = Modifier.fillMaxWidth()) {
                        Text("Use Last Pressed: ${ControllerEngine.keyCodeLabel(lastPressedKeyCode)} ($lastPressedKeyCode)")
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PRESET_KEY_CODES.forEach { code ->
                        FilterChip(
                            selected = selectedKeyCode == code,
                            onClick = { selectedKeyCode = code },
                            label = { Text(ControllerEngine.keyCodeLabel(code), fontSize = 11.sp) }
                        )
                    }
                }

                Text("Action Type", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ActionType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedAction == type,
                            onClick = { selectedAction = type },
                            label = { Text(type.name, fontSize = 11.sp) }
                        )
                    }
                }

                Text("Mode", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayMode.entries.forEach { pm ->
                        FilterChip(
                            selected = selectedMode == pm,
                            onClick = { selectedMode = pm },
                            label = { Text(pm.name) }
                        )
                    }
                }

                Text("Position X: ${"%.3f".format(posX)}", style = MaterialTheme.typography.bodySmall)
                Slider(value = posX, onValueChange = { posX = it }, valueRange = 0f..1f)

                Text("Position Y: ${"%.3f".format(posY)}", style = MaterialTheme.typography.bodySmall)
                Slider(value = posY, onValueChange = { posY = it }, valueRange = 0f..1f)

                Text("Duration: ${durationMs.toInt()} ms", style = MaterialTheme.typography.bodySmall)
                Slider(value = durationMs, onValueChange = { durationMs = it }, valueRange = 40f..600f)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        mapping.copy(
                            label = label.ifBlank { mapping.label },
                            keyCode = selectedKeyCode,
                            actionType = selectedAction,
                            mode = selectedMode,
                            position = NormalizedPoint(posX, posY).clamped(),
                            durationMs = durationMs.toLong()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = TbAccent)
            ) {
                Text("Save", color = Color(0xFF062318), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
