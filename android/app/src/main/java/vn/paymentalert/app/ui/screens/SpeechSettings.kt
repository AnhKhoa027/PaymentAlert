package vn.paymentalert.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.app.ui.theme.LocalPaColors
import vn.paymentalert.app.ui.theme.PaHeroMuted
import vn.paymentalert.app.ui.theme.PaHeroText
import vn.paymentalert.engine.speech.AnnouncementFormatter
import vn.paymentalert.engine.speech.SpeechVoiceSettings
import vn.paymentalert.engine.speech.SpeechTemplateValidator as Templates
import kotlin.math.roundToInt

private const val BANK_LABEL = "‹Ngân hàng›"

private enum class SpeechPage { AUDIO, TEMPLATES, CUSTOM }

/**
 * P24 screens `audio`, `templates`, and `custom`.
 */
@Composable
internal fun SpeechSettings(state: MainUiState, viewModel: MainViewModel, onBack: () -> Unit) {
    val saved = state.prefs.announcementTemplate
    var rate by rememberSaveable(state.prefs.speechRate) { mutableFloatStateOf(state.prefs.speechRate) }
    var pitch by rememberSaveable(state.prefs.speechPitch) { mutableFloatStateOf(state.prefs.speechPitch) }
    var selected by rememberSaveable(saved) { mutableStateOf(saved) }
    var custom by rememberSaveable(saved) {
        mutableStateOf(saved !in Templates.presets && saved != AnnouncementFormatter.DEFAULT_TEMPLATE)
    }
    var before by rememberSaveable(saved) {
        mutableStateOf(saved.substringBefore(Templates.AMOUNT).replace(Templates.LEGACY_BANK, BANK_LABEL))
    }
    var after by rememberSaveable(saved) {
        mutableStateOf(saved.substringAfter(Templates.AMOUNT, "").replace(Templates.LEGACY_BANK, BANK_LABEL))
    }
    var amount by rememberSaveable(saved) { mutableStateOf(true) }
    var page by rememberSaveable { mutableStateOf(SpeechPage.AUDIO) }

    val template = if (custom) {
        (before + (if (amount) Templates.AMOUNT else "") + after).replace(BANK_LABEL, Templates.LEGACY_BANK)
    } else selected
    val preview = Templates.preview(template)
    val back: () -> Unit = {
        when (page) {
            SpeechPage.AUDIO -> onBack()
            SpeechPage.TEMPLATES -> page = SpeechPage.AUDIO
            SpeechPage.CUSTOM -> page = SpeechPage.TEMPLATES
        }
    }
    val speak: () -> Unit = {
        viewModel.triggerSafeTestAnnouncement(template = template, voice = SpeechVoiceSettings(rate, pitch))
    }
    val save: () -> Unit = {
        viewModel.updateSpeechSettings(rate, pitch, template)
        page = SpeechPage.AUDIO
    }

    val colors = MaterialTheme.colorScheme
    val paColors = LocalPaColors.current
    val hPad = screenHorizontalPadding()

    BackHandler(onBack = back)
    key(page) {
        Column(Modifier.fillMaxSize().background(colors.background)) {
            when (page) {
                SpeechPage.AUDIO -> {
                    PaymentAlertTopBar("Âm thanh", back)
                    Column(
                        Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = hPad, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PaCard {
                            PaListRow(
                                title = "Giọng tiếng Việt",
                                subtitle = state.ttsStatus.readiness.messageVi,
                                leading = { PaIconTile(Icons.AutoMirrored.Outlined.VolumeUp, size = 54.dp, cornerRadius = 13.dp) },
                                onClick = viewModel::openTtsSettings,
                            )
                            HorizontalDivider(color = colors.outlineVariant)
                            PaListRow(
                                title = "Loa Bluetooth",
                                subtitle = "Kiểm tra thiết bị đầu ra",
                                leading = { PaIconTile(Icons.Outlined.Bluetooth) },
                                onClick = viewModel::openBluetoothSettings,
                            )
                            HorizontalDivider(color = colors.outlineVariant)
                            VoiceSlider("Tốc độ đọc", rate, 0.6f..1.8f) { rate = it }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Chậm", fontSize = 12.sp, color = colors.onSurfaceVariant)
                                Text("Nhanh", fontSize = 12.sp, color = colors.onSurfaceVariant)
                            }
                            HorizontalDivider(color = colors.outlineVariant)
                            VoiceSlider("Cao độ", pitch, 0.7f..1.5f) { pitch = it }
                        }
                        PaSectionHeader("Mẫu câu đọc")
                        PaCard {
                            Text("Đang sử dụng", fontSize = 12.sp, color = colors.onSurfaceVariant)
                            Text(
                                preview ?: "Chọn mẫu câu",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                            )
                            Spacer(Modifier.height(2.dp))
                            PaSecondaryButton("Chọn mẫu câu", { page = SpeechPage.TEMPLATES })
                        }
                        PaSectionHeader("Nghe thử")
                        SpeechPreview(preview, state.ttsStatus.vietnameseAvailable, speak)
                        TextButton(
                            onClick = {
                                rate = 1f
                                pitch = 1f
                                selected = AnnouncementFormatter.DEFAULT_TEMPLATE
                                custom = false
                            },
                            modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp),
                        ) { Text("Khôi phục mặc định", color = paColors.accentGreen) }
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                    Box(Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 12.dp)) {
                        PrimaryButton("Lưu cài đặt", save, enabled = preview != null, icon = Icons.Outlined.Check)
                    }
                }
                SpeechPage.TEMPLATES -> {
                    PaymentAlertTopBar("Mẫu câu đọc", back)
                    Column(
                        Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = hPad, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            "Thông báo theo cách bạn thích",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.onBackground,
                        )
                        Text(
                            "Chọn một mẫu câu đơn giản, dễ nghe trong cửa hàng.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Templates.presets.forEach { preset ->
                                val checked = !custom && selected == preset
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (checked) paColors.infoBg else colors.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (checked) paColors.accentGreen else colors.outlineVariant,
                                    ),
                                ) {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 55.dp)
                                            .selectable(checked, role = Role.RadioButton) {
                                                selected = preset
                                                custom = false
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        RadioButton(checked, onClick = null)
                                        Text(
                                            Templates.preview(preset).orEmpty(),
                                            Modifier.weight(1f),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.onSurface,
                                        )
                                        Icon(
                                            Icons.AutoMirrored.Outlined.VolumeUp,
                                            null,
                                            Modifier.size(18.dp),
                                            tint = paColors.accentGreen,
                                        )
                                    }
                                }
                            }
                            Surface(
                                onClick = {
                                    if (!custom) {
                                        before = selected.substringBefore(Templates.AMOUNT).replace(Templates.LEGACY_BANK, BANK_LABEL)
                                        after = selected.substringAfter(Templates.AMOUNT, "").replace(Templates.LEGACY_BANK, BANK_LABEL)
                                        amount = true
                                    }
                                    custom = true
                                    page = SpeechPage.CUSTOM
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (custom) paColors.infoBg else colors.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (custom) paColors.accentGreen else colors.outlineVariant,
                                ),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 55.dp).padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(custom, onClick = null)
                                    Text("Tự tạo mẫu câu", Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(18.dp))
                                }
                            }
                        }
                        PaCard {
                            Text("Xem trước", fontSize = 12.sp, color = colors.onSurfaceVariant)
                            Text(
                                preview ?: "Chọn mẫu câu",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                            )
                            PaSoftButton("Nghe thử", speak, enabled = preview != null && state.ttsStatus.vietnameseAvailable, icon = Icons.Outlined.PlayArrow)
                        }
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                    Box(Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 12.dp)) {
                        PrimaryButton("Lưu mẫu câu", save, enabled = preview != null, icon = Icons.Outlined.Check)
                    }
                }
                SpeechPage.CUSTOM -> {
                    PaymentAlertTopBar("Tự tạo mẫu câu", back)
                    Column(
                        Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = hPad, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            "Viết lời thông báo ngắn gọn. Thẻ Số tiền sẽ được thay bằng số tiền nhận được.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                        PaSectionHeader("Mẫu câu")
                        PaCard {
                            OutlinedTextField(
                                value = before,
                                onValueChange = { before = it.take(Templates.MAX_LENGTH) },
                                label = { Text("Trước số tiền") },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 2,
                            )
                            if (amount) {
                                InputChip(
                                    selected = true,
                                    onClick = { amount = false },
                                    label = { Text("Số tiền") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                        .semantics { contentDescription = "Số tiền, chạm để bỏ" },
                                )
                            } else {
                                PaSecondaryButton("Chèn số tiền", { amount = true }, icon = Icons.Outlined.Add)
                            }
                            OutlinedTextField(
                                value = after,
                                onValueChange = { after = it.take(Templates.MAX_LENGTH) },
                                label = { Text("Sau số tiền") },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 2,
                            )
                            Text("Không cần nhập ký hiệu kỹ thuật.", fontSize = 12.sp, color = colors.onSurfaceVariant)
                        }
                        PaSectionHeader("Bản xem trước")
                        SpeechPreview(preview, state.ttsStatus.vietnameseAvailable, speak)
                        if (preview == null) {
                            PaNotice(
                                when {
                                    !amount -> "Hãy chèn số tiền vào mẫu câu."
                                    template.length > Templates.MAX_LENGTH -> "Mẫu câu tối đa ${Templates.MAX_LENGTH} ký tự."
                                    else -> Templates.INVALID_MESSAGE
                                },
                                warning = true,
                            )
                        } else {
                            PaNotice("Chỉ một thẻ Số tiền. Sử dụng ngôn từ lịch sự, phù hợp.")
                        }
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PrimaryButton("Lưu mẫu câu", save, enabled = preview != null, icon = Icons.Outlined.Check)
                        TextButton(
                            onClick = {
                                before = AnnouncementFormatter.DEFAULT_TEMPLATE.substringBefore(Templates.AMOUNT)
                                after = AnnouncementFormatter.DEFAULT_TEMPLATE.substringAfter(Templates.AMOUNT, "")
                                amount = true
                            },
                            modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 44.dp),
                        ) { Text("Khôi phục mặc định", color = paColors.accentGreen) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeechPreview(preview: String?, voiceAvailable: Boolean, speak: () -> Unit) {
    PaHero {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Thông báo minh họa", fontSize = 12.sp, color = PaHeroMuted)
            PaBadge("Đọc thử", tone = PaBadgeTone.HERO)
        }
        if (preview != null) {
            Text(preview, fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, color = PaHeroText)
        }
        PaHeroButton(
            label = "Nghe thử",
            icon = Icons.Outlined.PlayArrow,
            onClick = speak,
            enabled = preview != null && voiceAvailable,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun VoiceSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    val paColors = LocalPaColors.current
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 12.sp, color = colors.onSurfaceVariant)
            Text(
                "${(value * 100).roundToInt()}%",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
            )
        }
        Slider(
            value = value.coerceIn(range),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = paColors.accentGreen,
                activeTrackColor = paColors.accentGreen,
            ),
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}
