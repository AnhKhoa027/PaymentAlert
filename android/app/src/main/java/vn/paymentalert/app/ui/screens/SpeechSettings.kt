package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.engine.speech.AnnouncementFormatter
import vn.paymentalert.engine.speech.SpeechVoiceSettings
import vn.paymentalert.engine.speech.SpeechTemplateValidator as Templates
import kotlin.math.roundToInt

private const val BANK_LABEL = "‹Ngân hàng›"

@Composable
internal fun SpeechSettings(state: MainUiState, viewModel: MainViewModel) {
    val saved = state.prefs.announcementTemplate
    var rate by rememberSaveable(state.prefs.speechRate) { mutableFloatStateOf(state.prefs.speechRate) }
    var pitch by rememberSaveable(state.prefs.speechPitch) { mutableFloatStateOf(state.prefs.speechPitch) }
    var selected by rememberSaveable(saved) { mutableStateOf(saved) }
    var custom by rememberSaveable(saved) { mutableStateOf(saved !in Templates.presets && saved != AnnouncementFormatter.DEFAULT_TEMPLATE) }
    var before by rememberSaveable(saved) { mutableStateOf(saved.substringBefore(Templates.AMOUNT).replace(Templates.LEGACY_BANK, BANK_LABEL)) }
    var after by rememberSaveable(saved) { mutableStateOf(saved.substringAfter(Templates.AMOUNT, "").replace(Templates.LEGACY_BANK, BANK_LABEL)) }
    var amount by rememberSaveable(saved) { mutableStateOf(true) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val template = if (custom) (before + (if (amount) Templates.AMOUNT else "") + after)
        .replace(BANK_LABEL, Templates.LEGACY_BANK) else selected
    val preview = Templates.preview(template)

    SettingsItem(Icons.AutoMirrored.Outlined.VolumeUp, "Chọn giọng đọc", state.ttsStatus.readiness.messageVi, viewModel::openTtsSettings)
    SettingsItem(Icons.Outlined.Bluetooth, "Loa Bluetooth", onClick = viewModel::openBluetoothSettings)
    VoiceSlider("Tốc độ đọc", rate, 0.6f..1.8f) { rate = it }
    VoiceSlider("Cao độ", pitch, 0.7f..1.5f) { pitch = it }
    Text("Mẫu câu", style = MaterialTheme.typography.titleMedium)
    OutlinedButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(if (custom) "Tự tạo mẫu câu" else preview.orEmpty())
    }
    if (custom) {
        OutlinedTextField(
            before, { before = it.take(Templates.MAX_LENGTH) },
            label = { Text("Trước số tiền") }, modifier = Modifier.fillMaxWidth(), maxLines = 2,
        )
        if (amount) {
            InputChip(selected = true, onClick = { amount = false }, label = { Text("Số tiền") },
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Số tiền, chạm để bỏ" })
        } else TextButton(onClick = { amount = true }) { Text("Chèn số tiền") }
        OutlinedTextField(
            after, { after = it.take(Templates.MAX_LENGTH) },
            label = { Text("Sau số tiền") }, modifier = Modifier.fillMaxWidth(), maxLines = 2,
        )
        Text(
            text = when {
                !amount -> "Hãy chèn số tiền vào mẫu câu."
                template.length > Templates.MAX_LENGTH -> "Mẫu câu tối đa ${Templates.MAX_LENGTH} ký tự."
                preview == null -> Templates.INVALID_MESSAGE
                else -> "Đọc thử · $preview"
            },
            color = if (preview == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
    }
    OutlinedButton(
        onClick = { viewModel.triggerSafeTestAnnouncement(template = template, voice = SpeechVoiceSettings(rate, pitch)) },
        enabled = preview != null && state.ttsStatus.vietnameseAvailable,
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Nghe thử") }
    PrimaryButton("Lưu cài đặt", { viewModel.updateSpeechSettings(rate, pitch, template) }, preview != null)
    TextButton(onClick = {
        rate = 1f
        pitch = 1f
        selected = AnnouncementFormatter.DEFAULT_TEMPLATE
        custom = false
    }) { Text("Khôi phục mặc định") }

    if (choosing) AlertDialog(
        onDismissRequest = { choosing = false },
        title = { Text("Chọn mẫu câu") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Templates.presets.forEach { preset ->
                    TextButton(
                        onClick = { selected = preset; custom = false; choosing = false },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(Templates.preview(preset).orEmpty()) }
                }
                TextButton(onClick = {
                    if (!custom) {
                        before = selected.substringBefore(Templates.AMOUNT).replace(Templates.LEGACY_BANK, BANK_LABEL)
                        after = selected.substringAfter(Templates.AMOUNT, "").replace(Templates.LEGACY_BANK, BANK_LABEL)
                        amount = true
                    }
                    custom = true
                    choosing = false
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Tự tạo mẫu câu") }
            }
        },
        confirmButton = { TextButton(onClick = { choosing = false }) { Text("Đóng") } },
    )
}

@Composable
private fun VoiceSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Text("$label · ${(value * 100).roundToInt()}%", style = MaterialTheme.typography.titleMedium)
    Slider(value = value.coerceIn(range), onValueChange = onChange, valueRange = range,
        modifier = Modifier.semantics { contentDescription = label })
}
