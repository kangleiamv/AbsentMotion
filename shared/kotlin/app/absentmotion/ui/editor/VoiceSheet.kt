package app.absentmotion.ui.editor

import app.absentmotion.ui.editor.panels.textScale
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import app.absentmotion.ui.theme.scrimClose
import app.absentmotion.ui.theme.windowFade
import app.absentmotion.ui.adaptive.deskLayout
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.absentmotion.platform.sheetDialogProperties
import app.absentmotion.audio.audioDeclaration
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.addAudio
import app.absentmotion.export.formatBytes
import app.absentmotion.model.MediaDeclaration
import app.absentmotion.platform.LocalContext
import app.absentmotion.platform.Speech
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.Presence
import app.absentmotion.ui.theme.withUiFont
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale
import androidx.compose.ui.res.stringResource
import app.absentmotion.R
import kotlin.math.roundToInt

data class SpeechVoice(val id: String, val name: String, val language: String)

private var lastText = ""
private var lastVoice: String? = null
private var lastSpeed = 100
private var lastPitch = 100
private var lastManipuri = false
private var lastSpeaker = "F"
private var lastVoiceStyle = "NEWS"
private const val ManipuriMaxChars = 500

@Composable
internal fun VoiceSheet(state: EditorState, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val speech = remember { Speech(context) }
    DisposableEffect(Unit) { onDispose { speech.close() } }
    val voices by produceState<List<SpeechVoice>?>(null) { value = runCatching { speech.voices() }.getOrDefault(emptyList()) }
    var text by remember { mutableStateOf(lastText) }
    var voiceId by remember { mutableStateOf(lastVoice) }
    var speed by remember { mutableStateOf(lastSpeed) }
    var pitch by remember { mutableStateOf(lastPitch) }
    var manipuri by remember { mutableStateOf(speech.manipuriAvailable && lastManipuri) }
    var speaker by remember { mutableStateOf(if (lastSpeaker in speech.manipuriSpeakers) lastSpeaker else speech.manipuriSpeakers.firstOrNull() ?: "F") }
    var style by remember { mutableStateOf(if (lastVoiceStyle in speech.manipuriStyles) lastVoiceStyle else speech.manipuriStyles.firstOrNull() ?: "NEWS") }
    var installed by remember { mutableStateOf(speech.manipuriInstalled()) }
    var progress by remember { mutableStateOf(0f) }
    var downloading by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    var previewJob by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(Unit) { onDispose { lastText = text; lastManipuri = manipuri; lastSpeaker = speaker; lastVoiceStyle = style } }

    val styles = speech.manipuriStyles
    val speakers = speech.manipuriSpeakers.ifEmpty { listOf("F", "M") }
    val all = voices.orEmpty()
    val languages = all.map { it.language }.distinct().sortedBy { if (it == Locale.getDefault().displayName) "" else it }
    val voice = all.firstOrNull { it.id == voiceId }
        ?: all.firstOrNull { it.language == Locale.getDefault().displayName } ?: all.firstOrNull()
    val inLanguage = all.filter { it.language == voice?.language }
    val maxChars = if (manipuri) ManipuriMaxChars else Speech.MAX_CHARS

    fun rememberChoice() {
        lastText = text
        lastManipuri = manipuri
        lastSpeaker = speaker
        lastVoiceStyle = style
        lastSpeed = speed
        lastPitch = pitch
        if (!manipuri) voice?.let { lastVoice = it.id }
    }

    fun preview() {
        if (text.isBlank()) return
        previewJob?.cancel()
        message = ""
        val spoken = text.trim()
        val started = scope.launch {
            try { speech.previewManipuri(spoken, speaker, style, 100f / speed) }
            catch (_: CancellationException) {}
            catch (e: Exception) { message = app.absentmotion.i18n.failureText(context.getString(R.string.voice_unable), e) }
            finally { if (previewJob === coroutineContext[Job]) previewJob = null }
        }
        previewJob = started
    }

    fun pickSpeaker(value: String) {
        val previewing = previewJob != null
        previewJob?.cancel()
        speaker = value
        rememberChoice()
        if (previewing) preview()
    }

    fun pickStyle(value: String) {
        val previewing = previewJob != null
        previewJob?.cancel()
        style = value
        rememberChoice()
        if (previewing) preview()
    }

    fun download() {
        if (job != null) return
        message = ""
        progress = 0f
        downloading = true
        val started = scope.launch(start = CoroutineStart.LAZY) {
            val self = coroutineContext[Job]
            try {
                speech.downloadManipuri { fraction -> scope.launch { if (job === self) progress = fraction.coerceIn(0f, 1f) } }
                installed = true
            } catch (_: CancellationException) {
                message = context.getString(R.string.voice_cancelled)
            } catch (e: Exception) {
                message = e.message?.trim()?.takeIf { it.isNotEmpty() } ?: context.getString(R.string.ai_model_download_failed)
            } finally {
                downloading = false
                if (job === self) job = null
            }
        }
        job = started
        started.start()
    }

    fun add() {
        if (manipuri && !installed) { download(); return }
        if (text.isBlank()) { message = context.getString(R.string.voice_type_something); return }
        if (!manipuri && voice == null) return
        message = ""
        rememberChoice()
        previewJob?.cancel()
        val spoken = text.trim()
        job = scope.launch {
            try {
                val uri = if (manipuri) speech.toFileManipuri(spoken, speaker, style, 100f / speed)
                    else speech.toFile(spoken, voice!!, speed / 100f, pitch / 100f)
                val media = checkNotNull(audioDeclaration(context, uri)) { context.getString(R.string.voice_unreadable) }
                state.addAudio(MediaDeclaration(media.node.with("title", spoken.take(40).trim())))
                onClose()
            }
            catch (_: CancellationException) { message = context.getString(R.string.voice_cancelled) }
            catch (e: Exception) { message = app.absentmotion.i18n.failureText(context.getString(R.string.voice_unable), e) }
            finally { job = null }
        }
    }
    fun dismiss() { job?.cancel(); previewJob?.cancel(); onClose() }

    val fade = app.absentmotion.ui.theme.rememberWindowFade(::dismiss)
    Dialog(fade::close, sheetDialogProperties()) {
        PhoneScreen(onDismiss = fade::close, sheet = true) {
            Box(Modifier.fillMaxSize().windowFade(fade).scrimClose(fade::close).systemBarsPadding().imePadding(), if (deskLayout) Alignment.Center else Alignment.BottomCenter) {
                Column(Modifier.fillMaxWidth().clip(SheetShape).background(Am.Panel).clickable(interactionSource = null, indication = null) {}.padding(horizontal = 16.dp)) {
                    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.text_to_speech), Modifier.weight(1f), color = Am.OnDark, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        BarButton(ChromeIcons.Close, stringResource(R.string.action_close), Modifier.size(40.dp), onClick = ::dismiss)
                    }
                    val wide = app.absentmotion.ui.adaptive.LocalAdaptiveSpace.current?.wide == true
                    val input: @Composable () -> Unit = {
                    Box(Modifier.fillMaxWidth().height(112.dp).clip(RoundedCorner).background(Am.Field).padding(10.dp)) {
                        BasicTextField(
                            text, { text = it.take(maxChars) }, Modifier.fillMaxSize(),
                            textStyle = TextStyle(color = Am.OnDark, fontSize = 15.sp, textDirection = androidx.compose.ui.text.style.TextDirection.Content).withUiFont(), cursorBrush = SolidColor(Am.Accent),
                        )
                        if (text.isEmpty()) Text(stringResource(R.string.type_what_the_voice_says), color = Am.OnDarkDim, fontSize = 15.sp)
                    }
                    }
                    val controls: @Composable () -> Unit = {
                    if (speech.manipuriAvailable) {
                        val deviceLabel = stringResource(R.string.voice_device)
                        val manipuriLabel = stringResource(R.string.voice_manipuri)
                        Box {
                            Line(stringResource(R.string.voice_engine), Modifier.clickable(enabled = job == null) { menu = "engine" }) { Picked(if (manipuri) manipuriLabel else deviceLabel) }
                            Presence(menu == "engine") {
                                ChoiceList(listOf(deviceLabel, manipuriLabel), { menu = null }) { i ->
                                    manipuri = i == 1
                                    previewJob?.cancel()
                                    message = ""
                                    if (manipuri) text = text.take(ManipuriMaxChars)
                                }
                            }
                        }
                    }
                    if (manipuri && speech.manipuriAvailable) {
                        Line(stringResource(R.string.voice_voice)) {
                            Choices(listOf(stringResource(R.string.voice_female), stringResource(R.string.voice_male)), speakers.indexOf(speaker).coerceAtLeast(0)) { pickSpeaker(speakers.getOrElse(it) { "F" }) }
                        }
                        Box {
                            Line(stringResource(R.string.voice_style), Modifier.clickable(enabled = styles.isNotEmpty()) { menu = "style" }) { Picked(style) }
                            Presence(menu == "style") { ChoiceList(styles, { menu = null }) { pickStyle(styles[it]) } }
                        }
                        Line(stringResource(R.string.voice_speed)) { Steps(speed, 50..200, 10, "$speed%", "%") { speed = it } }
                    } else {
                        Box {
                            Line(stringResource(R.string.voice_language), Modifier.clickable(enabled = languages.isNotEmpty()) { menu = "language" }) { Picked(voice?.language) }
                            Presence(menu == "language") {
                                ChoiceList(languages, { menu = null }) { i -> voiceId = all.first { it.language == languages[i] }.id }
                            }
                        }
                        Box {
                            Line(stringResource(R.string.voice_voice), Modifier.clickable(enabled = inLanguage.isNotEmpty()) { menu = "voice" }) { Picked(voice?.name) }
                            Presence(menu == "voice") { ChoiceList(inLanguage.map { it.name }, { menu = null }) { voiceId = inLanguage[it].id } }
                        }
                        Line(stringResource(R.string.voice_speed)) { Steps(speed, 50..200, 10, "$speed%", "%") { speed = it } }
                        Line(stringResource(R.string.voice_pitch)) { Steps(pitch, 50..200, 10, "$pitch%", "%") { pitch = it } }
                    }
                    }
                    if (wide) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Column(Modifier.weight(1f)) { input() }
                        Column(Modifier.weight(1f)) { controls() }
                    } else {
                        input()
                        controls()
                    }
                    Column(Modifier.fillMaxWidth().heightIn(min = 100.dp * textScale).padding(vertical = 12.dp)) {
                        val pct = (progress.coerceIn(0f, 1f) * 100f).roundToInt()
                        val note = when {
                            message.isNotEmpty() -> message
                            manipuri && speech.manipuriAvailable && downloading -> stringResource(R.string.caption_downloading_model) + " " + stringResource(R.string.caption_progress, pct.toString())
                            manipuri && speech.manipuriAvailable && !installed -> stringResource(R.string.ai_download_once, formatBytes(speech.manipuriBytes))
                            manipuri && speech.manipuriAvailable -> if (job != null || previewJob != null) stringResource(R.string.voice_making) else ""
                            voices == null -> stringResource(R.string.voice_loading)
                            all.isEmpty() -> stringResource(speech.noVoices)
                            job != null -> stringResource(R.string.voice_making)
                            else -> ""
                        }
                        Text(note, Modifier.fillMaxWidth().heightIn(min = 36.dp * textScale), color = if (message.isNotEmpty()) Warning else Am.OnDarkDim, fontSize = 13.sp, lineHeight = 17.sp)
                        if (manipuri && speech.manipuriAvailable && downloading) {
                            LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), color = Am.Accent)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            val previewing = previewJob != null
                            Action(
                                stringResource(if (previewing) R.string.cancel else R.string.voice_preview), Modifier.weight(1f),
                                enabled = if (manipuri && speech.manipuriAvailable) previewing || (installed && text.isNotBlank() && job == null) else true,
                            ) {
                                when {
                                    previewing -> previewJob?.cancel()
                                    manipuri && speech.manipuriAvailable -> preview()
                                    else -> voice?.let { if (text.isNotBlank()) speech.preview(text.trim(), it, speed / 100f, pitch / 100f) }
                                }
                            }
                            val addLabel = when {
                                job != null -> R.string.cancel
                                manipuri && speech.manipuriAvailable && !installed -> R.string.caption_download
                                else -> R.string.voice_add
                            }
                            Action(
                                stringResource(addLabel), Modifier.weight(1f), primary = true,
                                enabled = job != null || !(manipuri && speech.manipuriAvailable) || installed || !downloading,
                            ) {
                                if (job != null) job?.cancel() else add()
                            }
                        }
                    }
                }
            }
        }
    }
}

private val RoundedCorner = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)

@Composable
private fun Picked(label: String?) {
    Text(label ?: "—", Modifier.widthIn(max = 220.dp), color = Am.OnDark, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Icon(ChromeIcons.ChevronDown, null, Modifier.size(24.dp), tint = Am.OnDark)
}
