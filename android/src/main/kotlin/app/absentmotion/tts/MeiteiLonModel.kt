package app.absentmotion.tts

import android.content.Context
import app.absentmotion.R
import app.absentmotion.ai.CaptionModel
import app.absentmotion.ai.ModelFile
import app.absentmotion.ai.fetch
import app.absentmotion.i18n.AppText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

internal object MeiteiLonModel {
    private const val REPO = "https://huggingface.co/Chingkheinganba/meiteilon-tts-web/resolve/5258d7bb5372d8c6f7f12a0bc315a468d1f486c5/"

    val files: List<ModelFile> = listOf(
        ModelFile("text.onnx", REPO + "text.onnx", 27_778_613L, "f66d81bac1c6476d60409748fc6ce902380c271cae3f2b27b5898fe03d975d17", R.string.ai_download_not_model),
        ModelFile("prosody.onnx", REPO + "prosody.onnx", 14_658_473L, "cf62072fe4da5cdbe537d28404f70b7fe786c1df261301af3667a8f203b3be36", R.string.ai_download_not_model),
        ModelFile("flow.onnx", REPO + "flow.onnx", 51_805_554L, "7a75a4bbb0dd67986024fa85ca6b01ba72fa02f3fe51fb303aa412ff2799ac8d", R.string.ai_download_not_model),
        ModelFile("vocoder.onnx", REPO + "vocoder.onnx", 228_191_718L, "cf2bf228a452e02c8a83d754af5f223f2388cec7607eab7023bfcce3e11c8da8", R.string.ai_download_not_model),
    )

    val totalBytes: Long = files.sumOf { it.bytes }

    fun dir(context: Context) = File(context.filesDir, "models/ai/meiteilon-tts")

    fun file(context: Context, name: String) = File(dir(context), name)

    fun installed(context: Context): Boolean =
        files.all { f -> file(context, f.name).let { it.isFile && it.length() == f.bytes } }

    suspend fun download(context: Context, progress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val dir = dir(context)
        check(dir.isDirectory || dir.mkdirs()) { AppText.get(R.string.ai_cannot_create_model_storage) }
        val total = totalBytes.toFloat()
        var before = 0L
        for (f in files) {
            val target = file(context, f.name)
            val intact = target.isFile && target.length() == f.bytes && runCatching { target.inputStream().use(CaptionModel::sha256) }.getOrNull() == f.sha256
            if (!intact) {
                target.delete()
                try {
                    fetch(f, target, { ensureActive() }, { progress((before + it * f.bytes) / total) })
                } catch (_: IOException) {
                    error(AppText.get(R.string.ai_model_download_failed))
                }
            }
            before += f.bytes
            progress(before / total)
        }
    }
}
