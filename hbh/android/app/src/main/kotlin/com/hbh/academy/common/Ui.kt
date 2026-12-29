package com.hbh.academy.common

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.hbh.academy.R
import com.hbh.data.Outcome
import com.hbh.data.Reason
import com.hbh.design.HbhScreen
import com.hbh.design.Notice
import com.hbh.design.Tone
import com.hbh.domain.Cefr
import com.hbh.domain.Skill

@Composable fun t(@StringRes id: Int, vararg a: Any): String = if (a.isEmpty()) stringResource(id) else stringResource(id, *a)

@Composable
fun Screen(
    title: String, onBack: (() -> Unit)?, scroll: Boolean = true, actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    bottom: @Composable () -> Unit = {}, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) = HbhScreen(title, onBack, t(R.string.back), scroll, actions, bottom, content)

@Composable
fun Field(value: String, onChange: (String) -> Unit, label: String, lines: Int = 1, email: Boolean = false, password: Boolean = false, english: Boolean = false, enabled: Boolean = true) =
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = lines == 1, minLines = lines, enabled = enabled, shape = MaterialTheme.shapes.small,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            capitalization = if (email || password) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
            // La correction automatique masquerait les fautes que l'exercice cherche à travailler.
            autoCorrectEnabled = !(email || password || english),
            keyboardType = when { email -> KeyboardType.Email; password -> KeyboardType.Password; else -> KeyboardType.Text },
        ),
    )

@Composable
fun SpeakButton(text: String, onSpeak: (String) -> Unit) = IconButton({ onSpeak(text) }) { Icon(painterResource(com.hbh.design.R.drawable.ic_listen), t(R.string.listen_to, text), tint = MaterialTheme.colorScheme.primary) }

@Composable
fun Bilingual(en: String, fr: String, onSpeak: (String) -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
    androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
        Text(en, style = MaterialTheme.typography.bodyLarge)
        if (fr.isNotBlank()) com.hbh.design.Muted(fr)
    }
    SpeakButton(en, onSpeak)
}

@Composable
fun FailureNotice(f: Outcome.Failed) {
    val (a, b) = when (f.reason) {
        Reason.NOT_CONFIGURED -> R.string.fail_config to R.string.fail_config_body
        Reason.OFFLINE -> R.string.fail_offline to R.string.fail_offline_body
        Reason.SIGNED_OUT -> R.string.fail_signed_out to R.string.fail_signed_out_body
        Reason.LIMIT -> R.string.fail_limit to R.string.fail_limit_body
        Reason.UNAVAILABLE -> R.string.fail_unavailable to R.string.fail_unavailable_body
        Reason.INVALID -> R.string.fail_invalid to R.string.fail_invalid_body
        Reason.SERVER -> R.string.fail_server to R.string.fail_server_body
    }
    Notice(t(a), f.detail ?: t(b), Tone.WARNING)
}

@Composable
fun skillName(s: Skill) = t(
    when (s) {
        Skill.GRAMMAR -> R.string.sk_grammar; Skill.VOCABULARY -> R.string.sk_vocabulary; Skill.READING -> R.string.sk_reading; Skill.LISTENING -> R.string.sk_listening
        Skill.CONSTRUCTION -> R.string.sk_construction; Skill.WRITING -> R.string.sk_writing; Skill.SPEAKING -> R.string.sk_speaking
    },
)

@Composable
fun levelName(l: Cefr) = "${l.name}, " + t(
    when (l) { Cefr.A1 -> R.string.lv_a1; Cefr.A2 -> R.string.lv_a2; Cefr.B1 -> R.string.lv_b1; Cefr.B2 -> R.string.lv_b2; Cefr.C1 -> R.string.lv_c1; Cefr.C2 -> R.string.lv_c2 },
)

@Composable fun percent(v: Double?) = if (v == null) t(R.string.not_measured) else "${(v * 100).toInt()} %"
