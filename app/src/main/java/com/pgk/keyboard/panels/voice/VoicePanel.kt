package com.pgk.keyboard.panels.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.widget.LinearLayout
import com.pgk.keyboard.design.theme.Palette
import com.pgk.keyboard.design.tokens.chip
import com.pgk.keyboard.design.tokens.dp
import com.pgk.keyboard.design.tokens.label
import com.pgk.keyboard.panels.tools.PanelFrame
import com.pgk.keyboard.platform.locale.L

/** Uses the device's speech service. Listening starts only when the user taps Start. */
class VoicePanel(
    context: Context,
    palette: Palette,
    private val languageTag: String,
    private val onText: (String) -> Unit,
    onBack: () -> Unit,
) {
    val view = PanelFrame(context, L.t("Voice input", "تایپ صوتی"), palette, onBack)
    private var recognizer: SpeechRecognizer? = null
    private val appContext = context
    private val status = context.label(L.t("Tap Start and speak", "«شروع» را بزنید و صحبت کنید"), 15f, palette.textSecondary)

    init {
        val column = LinearLayout(context)
        column.orientation = LinearLayout.VERTICAL
        column.gravity = Gravity.CENTER
        status.gravity = Gravity.CENTER
        status.setPadding(context.dp(16), context.dp(12), context.dp(16), context.dp(12))
        column.addView(status)
        column.addView(context.chip(L.t("Start", "شروع"), palette, true) { start() })
        column.addView(context.chip(L.t("Stop", "توقف"), palette) { recognizer?.stopListening() })
        view.body.addView(column)
    }

    private fun start() {
        stop()
        val speech = SpeechRecognizer.createSpeechRecognizer(appContext)
        recognizer = speech
        speech.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { status.text = L.t("Listening…", "در حال گوش دادن…") }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() { status.text = L.t("Processing…", "در حال پردازش…") }
            override fun onError(error: Int) {
                status.text = L.t("Speech was not recognised (code $error)", "گفتار تشخیص داده نشد (کد $error)")
            }
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!text.isNullOrBlank()) onText("$text ")
                status.text = L.t("Tap Start to continue", "برای ادامه «شروع» را بزنید")
            }
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        speech.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        )
    }

    fun stop() {
        recognizer?.destroy()
        recognizer = null
    }
}
