package app.dastyar.agent.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.dastyar.agent.ui.BackNavigation
import app.dastyar.agent.ui.DastyarTopBar
import app.dastyar.agent.ui.t

@Composable
fun LicensesScreen(lang: String, onBack: () -> Unit) {
    val links = LocalUriHandler.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DastyarTopBar(stringResource(R.string.licenses_title), navigation = { BackNavigation(onBack) })
        Text(
            "Persian voice powered by tiny-ava (Mehdi Allahyari / OncillaAI)",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            t(
                lang,
                "صدای فارسی با tiny-ava (مهدی الله‌یاری / OncillaAI) ساخته شده است.",
                "Persian voice powered by tiny-ava (Mehdi Allahyari / OncillaAI)",
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            t(
                lang,
                "وزن‌های مدل بدون تغییر داخل برنامه است.",
                "The model weights are bundled unmodified.",
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        LinkButton("https://huggingface.co/mehdi-hf/tiny-ava") { links.openUri(it) }
        Text("CC BY 4.0", style = MaterialTheme.typography.titleSmall)
        LinkButton("https://creativecommons.org/licenses/by/4.0/") { links.openUri(it) }
        Notice(
            lang,
            "G2P: mehdi-hf/persian-g2p-tiny",
            "تبدیل نوشتار به واج با persian-g2p-tiny. مجوز MIT.",
            "Grapheme-to-phoneme uses persian-g2p-tiny. License: MIT.",
            "https://huggingface.co/mehdi-hf/persian-g2p-tiny",
            links::openUri,
        )
        Notice(
            lang,
            "Architecture: n4ze3m/tiny-voca",
            "معماری صدا از tiny-voca است. مجوز Apache-2.0.",
            "The speech architecture is tiny-voca. License: Apache-2.0.",
            "https://github.com/n4ze3m/tiny-voca",
            links::openUri,
        )
        Notice(
            lang,
            "Mana voice data: MahtaFetrat/Mana-TTS",
            "دادهٔ صدای مانا از Mana-TTS است. مجوز CC0-1.0.",
            "Mana’s voice data is Mana-TTS. License: CC0-1.0.",
            "https://github.com/MahtaFetrat/Mana-TTS",
            links::openUri,
        )
        Notice(
            lang,
            "English voice data: n4ze3m/tiny-voca",
            "واژه‌نامهٔ انگلیسی و صدای en_f2 از tiny-voca است. کارت مدل دادهٔ انگلیسی را CC BY 4.0 می‌داند و کد مرجع واژه‌نامه را Apache-2.0. هر دو نسبت داده شده‌اند.",
            "The English lexicon and en_f2 voice data come from tiny-voca. The model card marks the English voice data CC BY 4.0. The reference frontend marks the lexicon Apache-2.0. Both are attributed.",
            "https://github.com/n4ze3m/tiny-voca",
            links::openUri,
        )
        Notice(
            lang,
            "Kotlin frontend",
            "پیش‌پردازش متن از مخزن tiny-ava برداشته شده است. Apache-2.0. © مهدی الله‌یاری / OncillaAI.",
            "The text frontend is ported from the tiny-ava repository. Apache-2.0. © Mehdi Allahyari / OncillaAI.",
            "https://github.com/mallahyari/tiny-ava",
            links::openUri,
        )
        Notice(
            lang,
            "ONNX Runtime",
            "اجرای مدل با ONNX Runtime برای اندروید، نسخهٔ ۱.۲۰.۰. مجوز MIT.",
            "The model runs on ONNX Runtime for Android 1.20.0. License: MIT.",
            "https://github.com/microsoft/onnxruntime",
            links::openUri,
        )
    }
}

@Composable
private fun Notice(
    lang: String,
    title: String,
    fa: String,
    en: String,
    url: String,
    open: (String) -> Unit,
) {
    Text(title, style = MaterialTheme.typography.titleSmall)
    Text(t(lang, fa, en), style = MaterialTheme.typography.bodyMedium)
    LinkButton(url, open)
}

@Composable
private fun LinkButton(url: String, open: (String) -> Unit) {
    TextButton(onClick = { open(url) }, modifier = Modifier.fillMaxWidth()) {
        Text(url, style = MaterialTheme.typography.bodySmall)
    }
}
