package vn.paymentalert.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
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

private enum class SpeechPage { AUDIO, TEMPLATES, CUSTOM }

@Composable
internal fun SpeechSettings(state: MainUiState, viewModel: MainViewModel, onBack: () -> Unit) {
    val saved = state.prefs.announcementTemplate
    var rate by rememberSaveable(state.prefs.speechRate) { mutableFloatStateOf(state.prefs.speechRate) }
    var pitch by rememberSaveable(state.prefs.speechPitch) { mutableFloatStateOf(state.prefs.speechPitch) }
    var selected by rememberSaveable(saved) { mutableStateOf(saved) }
    var custom by rememberSaveable(saved) { mutableStateOf(saved !in Templates.presets && saved != AnnouncementFormatter.DEFAULT_TEMPLATE) }
    var before by rememberSaveable(saved) { mutableStateOf(saved.substringBefore(Templates.AMOUNT).replace(Templates.LEGACY_BANK, BANK_LABEL)) }
    var after by rememberSaveable(saved) { mutableStateOf(saved.substringAfter(Templates.AMOUNT, "").replace(Templates.LEGACY_BANK, BANK_LABEL)) }
    var amount by rememberSaveable(saved) { mutableStateOf(true) }
    var page by rememberSaveable { mutableStateOf(SpeechPage.AUDIO) }
    val template = if (custom) (before + (if (amount) Templates.AMOUNT else "") + after)
        .replace(BANK_LABEL, Templates.LEGACY_BANK) else selected
    val preview = Templates.preview(template)
    val back: () -> Unit = {
        when (page) {
            SpeechPage.AUDIO -> onBack()
            SpeechPage.TEMPLATES -> page = SpeechPage.AUDIO
            SpeechPage.CUSTOM -> page = SpeechPage.TEMPLATES
        }
    }
    val speak: () -> Unit = { viewModel.triggerSafeTestAnnouncement(template = template, voice = SpeechVoiceSettings(rate, pitch)) }
    val save: () -> Unit = {
        viewModel.updateSpeechSettings(rate, pitch, template)
        page = SpeechPage.AUDIO
    }
    BackHandler(onBack = back)
    key(page) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (page) {
                SpeechPage.AUDIO -> {
                    PaymentAlertTopBar("Âm thanh", back)
                    PaCard {
                        SettingsItem(Icons.AutoMirrored.Outlined.VolumeUp, "Giọng tiếng Việt", state.ttsStatus.readiness.messageVi,
                            viewModel::openTtsSettings)
                        SettingsItem(Icons.Outlined.Bluetooth, "Loa Bluetooth", onClick = viewModel::openBluetoothSettings)
                        VoiceSlider("Tốc độ đọc", rate, 0.6f..1.8f) { rate = it }
                        VoiceSlider("Cao độ", pitch, 0.7f..1.5f) { pitch = it }
                    }
                    SettingsSection("Mẫu câu đọc") {
                        PaCard {
                            Text(preview ?: "Chọn mẫu câu", style = MaterialTheme.typography.titleSmall)
                            OutlinedButton(onClick = { page = SpeechPage.TEMPLATES }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Text("Chọn mẫu câu")
                            }
                        }
                    }
                    SpeechPreview(preview, state.ttsStatus.vietnameseAvailable, speak)
                    PrimaryButton("Lưu cài đặt", save, preview != null)
                    TextButton(onClick = {
                        rate = 1f
                        pitch = 1f
                        selected = AnnouncementFormatter.DEFAULT_TEMPLATE
                        custom = false
                    }) { Text("Khôi phục mặc định") }
                }
                SpeechPage.TEMPLATES -> {
                    PaymentAlertTopBar("Mẫu câu đọc", back)
                    Text("Thông báo theo cách bạn thích", style = MaterialTheme.typography.headlineSmall)
                    Text("Chọn câu thông báo dễ nghe trong cửa hàng.")
                    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Templates.presets.forEach { preset ->
                            val checked = !custom && selected == preset
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (checked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 55.dp).selectable(checked, role = Role.RadioButton) {
                                        selected = preset
                                        custom = false
                                    }.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(checked, onClick = null)
                                    Text(Templates.preview(preset).orEmpty(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    Icon(Icons.AutoMirrored.Outlined.VolumeUp, null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                    PaCard(padding = 0.dp) {
                        SettingsItem(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Tự tạo mẫu câu") {
                            if (!custom) {
                                before = selected.substringBefore(Templates.AMOUNT).replace(Templates.LEGACY_BANK, BANK_LABEL)
                                after = selected.substringAfter(Templates.AMOUNT, "").replace(Templates.LEGACY_BANK, BANK_LABEL)
                                amount = true
                            }
                            custom = true
                            page = SpeechPage.CUSTOM
                        }
                    }
                    SpeechPreview(preview, state.ttsStatus.vietnameseAvailable, speak)
                    PrimaryButton("Lưu mẫu câu", save, preview != null)
                }
                SpeechPage.CUSTOM -> {
                    PaymentAlertTopBar("Tự tạo mẫu câu", back)
                    Text("Thẻ Số tiền sẽ được thay bằng số tiền nhận được.")
                    PaCard {
                        OutlinedTextField(
                            before, { before = it.take(Templates.MAX_LENGTH) },
                            label = { Text("Trước số tiền") }, modifier = Modifier.fillMaxWidth(), maxLines = 2,
                        )
                        if (amount) {
                            InputChip(selected = true, onClick = { amount = false }, label = { Text("Số tiền") },
                                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Số tiền, chạm để bỏ" })
                        } else OutlinedButton(onClick = { amount = true }) { Text("Chèn số tiền") }
                        OutlinedTextField(
                            after, { after = it.take(Templates.MAX_LENGTH) },
                            label = { Text("Sau số tiền") }, modifier = Modifier.fillMaxWidth(), maxLines = 2,
                        )
                    }
                    SpeechPreview(preview, state.ttsStatus.vietnameseAvailable, speak)
                    if (preview == null) PaNotice(
                        when {
                            !amount -> "Hãy chèn số tiền vào mẫu câu."
                            template.length > Templates.MAX_LENGTH -> "Mẫu câu tối đa ${Templates.MAX_LENGTH} ký tự."
                            else -> Templates.INVALID_MESSAGE
                        }, warning = true,
                    )
                    PrimaryButton("Lưu mẫu câu", save, preview != null)
                    TextButton(onClick = {
                        before = AnnouncementFormatter.DEFAULT_TEMPLATE.substringBefore(Templates.AMOUNT)
                        after = AnnouncementFormatter.DEFAULT_TEMPLATE.substringAfter(Templates.AMOUNT, "")
                        amount = true
                    }) { Text("Khôi phục mặc định") }
                }
            }
        }
    }
}

@Composable
private fun SpeechPreview(preview: String?, voiceAvailable: Boolean, speak: () -> Unit) {
    PaHero {
        Text("Bản xem trước · Minh họa", style = MaterialTheme.typography.bodySmall)
        if (preview != null) Text(preview, style = MaterialTheme.typography.titleLarge)
        PrimaryButton("Nghe thử", speak, preview != null && voiceAvailable)
    }
}

@Composable
internal fun VoiceSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Text("$label · ${(value * 100).roundToInt()}%", style = MaterialTheme.typography.titleMedium)
    Slider(value = value.coerceIn(range), onValueChange = onChange, valueRange = range,
        modifier = Modifier.semantics { contentDescription = label })
}
