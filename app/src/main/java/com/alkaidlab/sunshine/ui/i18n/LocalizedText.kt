package com.alkaidlab.sunshine.ui.i18n

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern

private data class TemplateTranslation(
    val expression: Pattern,
    val translation: String,
)

private data class TranslationBundle(
    val exact: Map<String, String>,
    val templates: List<TemplateTranslation>,
)

object AppLocalizer {
    private val bundles = ConcurrentHashMap<String, TranslationBundle>()
    private val placeholder = Regex("__PH(\\d+)__")

    fun translate(context: android.content.Context, text: String): String {
        val language = AppLanguage.activeLanguageTag(context).let { tag ->
            when (tag.substringBefore('-').lowercase()) {
                "zh" -> "zh-CN"
                "pt" -> "pt-BR"
                else -> tag.substringBefore('-').lowercase()
            }
        }
        if (language == "en" || language == "und" || language.isBlank()) return text
        val bundle = bundles.getOrPut(language) { loadBundle(context, language) }
        bundle.exact[text]?.let { return it }
        for (entry in bundle.templates) {
            val match = entry.expression.matcher(text)
            if (!match.matches()) continue
            val values = (1 until match.groupCount() + 1).map { match.group(it) }
            return placeholder.replace(entry.translation) { token ->
                values.getOrNull(token.groupValues[1].toIntOrNull() ?: -1) ?: token.value
            }
        }
        return text
    }

    private fun loadBundle(context: android.content.Context, language: String): TranslationBundle {
        val json = runCatching {
            context.assets.open("i18n/$language.json").bufferedReader().use { JSONObject(it.readText()) }
        }.getOrNull() ?: return TranslationBundle(emptyMap(), emptyList())
        val exact = linkedMapOf<String, String>()
        val templates = mutableListOf<TemplateTranslation>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = json.optString(key, key)
            val markers = placeholder.findAll(key).toList()
            if (markers.isEmpty()) exact[key] = value
            else {
                val expression = StringBuilder("^")
                var cursor = 0
                markers.forEach { marker ->
                    expression.append(Pattern.quote(key.substring(cursor, marker.range.first)))
                    expression.append("([\\s\\S]*?)")
                    cursor = marker.range.last + 1
                }
                expression.append(Pattern.quote(key.substring(cursor))).append('$')
                templates += TemplateTranslation(Pattern.compile(expression.toString()), value)
            }
        }
        return TranslationBundle(exact, templates.sortedByDescending { it.expression.pattern().length })
    }
}

@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) {
    val context = LocalContext.current
    androidx.compose.material3.Text(
        text = AppLocalizer.translate(context, text), modifier = modifier, color = color,
        fontSize = fontSize, fontStyle = fontStyle, fontWeight = fontWeight,
        fontFamily = fontFamily, letterSpacing = letterSpacing, textDecoration = textDecoration,
        textAlign = textAlign, lineHeight = lineHeight, overflow = overflow, softWrap = softWrap,
        maxLines = maxLines, minLines = minLines, onTextLayout = onTextLayout, style = style,
    )
}

@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) {
    androidx.compose.material3.Text(
        text = text, modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle,
        fontWeight = fontWeight, fontFamily = fontFamily, letterSpacing = letterSpacing,
        textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight,
        overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines,
        onTextLayout = onTextLayout, style = style,
    )
}
