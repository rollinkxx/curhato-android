package dev.rollink.curhato.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rollink.curhato.data.DiffKind
import dev.rollink.curhato.data.adaptAnsiColor
import dev.rollink.curhato.data.ansiSpans
import dev.rollink.curhato.data.diffLines
import dev.rollink.curhato.data.diffPatch

sealed interface MarkdownBlock {
    data class TextBlock(val text: String) : MarkdownBlock
    data class CodeBlock(val lang: String?, val code: String) : MarkdownBlock
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Bullet(val text: String, val marker: String) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data object Divider : MarkdownBlock
}

fun parseMarkdown(text: String): List<MarkdownBlock> {
    val blocks = mutableListOf<MarkdownBlock>()
    val buffer = StringBuilder()
    var inCode = false
    var lang: String? = null
    val code = StringBuilder()

    fun flushText() {
        val value = buffer.toString().trim()
        if (value.isNotEmpty()) blocks += MarkdownBlock.TextBlock(value)
        buffer.clear()
    }

    val ordered = Regex("^\\d{1,3}[.)]\\s+")

    for (line in text.lines()) {
        val trimmed = line.trim()
        when {
            trimmed.startsWith("```") -> {
                if (inCode) {
                    blocks += MarkdownBlock.CodeBlock(lang, code.toString().trimEnd())
                    code.clear()
                    lang = null
                    inCode = false
                } else {
                    flushText()
                    lang = trimmed.removePrefix("```").trim().ifBlank { null }
                    inCode = true
                }
            }
            inCode -> code.appendLine(line)
            trimmed.isEmpty() -> flushText()
            trimmed.length > 1 && trimmed.all { it == '#' } -> flushText()
            trimmed.startsWith("#") && trimmed.getOrNull(trimmed.takeWhile { it == '#' }.length) == ' ' -> {
                val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 6)
                flushText()
                blocks += MarkdownBlock.Heading(level, trimmed.substring(level).trim())
            }
            trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                flushText()
                blocks += MarkdownBlock.Divider
            }
            trimmed.startsWith(">") -> {
                flushText()
                blocks += MarkdownBlock.Quote(trimmed.removePrefix(">").trim())
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("+ ") -> {
                flushText()
                blocks += MarkdownBlock.Bullet(trimmed.drop(2).trim(), "•")
            }
            ordered.containsMatchIn(trimmed) -> {
                val marker = trimmed.takeWhile { it.isDigit() || it == '.' || it == ')' }
                flushText()
                blocks += MarkdownBlock.Bullet(trimmed.removePrefix(marker).trim(), marker)
            }
            else -> buffer.appendLine(line)
        }
    }
    if (inCode) {
        blocks += MarkdownBlock.CodeBlock(lang, code.toString().trimEnd())
    } else {
        flushText()
    }
    return blocks
}

@Composable
private fun inlineMarkdown(text: String, baseColor: Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Mist)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append(text[i]); i++
                }
            }
            text[i] == '[' -> {
                val close = text.indexOf(']', i + 1)
                val open = if (close > 0 && text.getOrNull(close + 1) == '(') text.indexOf(')', close) else -1
                if (close > i && open > close) {
                    val label = text.substring(i + 1, close)
                    val url = text.substring(close + 2, open)
                    withLink(
                        LinkAnnotation.Url(
                            url,
                            TextLinkStyles(
                                style = SpanStyle(
                                    color = AuroraTeal,
                                    textDecoration = TextDecoration.Underline,
                                ),
                            ),
                        ),
                    ) { append(label) }
                    i = open + 1
                } else {
                    append(text[i]); i++
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i) {
                    withStyle(
                        SpanStyle(
                            fontFamily = MonoFamily,
                            color = AuroraTeal,
                            background = GlassStrong,
                        ),
                    ) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(text[i]); i++
                }
            }
            else -> {
                append(text[i]); i++
            }
        }
    }
}

@Composable
fun MarkdownText(text: String, color: Color = MistDim, modifier: Modifier = Modifier) {
    val blocks = remember(text) { parseMarkdown(text) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (block in blocks) {
            when (block) {
                is MarkdownBlock.TextBlock -> Text(
                    inlineMarkdown(block.text, color),
                    color = color,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                is MarkdownBlock.Heading -> Text(
                    inlineMarkdown(block.text, Mist),
                    color = Mist,
                    fontSize = when (block.level) {
                        1 -> 20.sp
                        2 -> 17.sp
                        else -> 15.sp
                    },
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 24.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                is MarkdownBlock.Bullet -> Row(Modifier.fillMaxWidth()) {
                    Text(
                        block.marker,
                        color = AuroraTeal,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.width(20.dp),
                    )
                    Text(
                        inlineMarkdown(block.text, color),
                        color = color,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
                is MarkdownBlock.Quote -> Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                ) {
                    Box(
                        Modifier
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(AuroraTeal.copy(alpha = 0.45f)),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        inlineMarkdown(block.text, color),
                        color = color,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
                MarkdownBlock.Divider -> Box(
                    Modifier.fillMaxWidth().height(1.dp).background(Hairline),
                )
                is MarkdownBlock.CodeBlock -> CodeSurface(block.code, block.lang)
            }
        }
    }
}

@Composable
@Suppress("ModifierParameter")
fun CodeSurface(code: String, lang: String? = null, modifier: Modifier = Modifier) {
    val clipboard = LocalClipboardManager.current
    val syntax = if (LocalCurhatoPalette.current.isDark) DarkSyntax else LightSyntax
    val highlighted = remember(code, lang, syntax) { highlightCode(code, lang, syntax) }
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Obsidian2)
            .border(1.dp, Hairline, RoundedCornerShape(10.dp)),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                (lang ?: "text").uppercase(),
                color = MistFaint,
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                modifier = Modifier.weight(1f),
            )
            AuroraIconButton(
                icon = Icons.Outlined.ContentCopy,
                label = "Salin kode",
                onClick = { clipboard.setText(AnnotatedString(code)) },
            )
        }
        HorizontalDivider(color = Hairline)
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 300.dp)
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
        ) {
            Text(
                highlighted,
                fontFamily = MonoFamily,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                color = MistDim,
                softWrap = true,
            )
        }
    }
}

@Composable
fun AnsiText(text: String, modifier: Modifier = Modifier) {
    val dim = MistDim
    val dark = LocalCurhatoPalette.current.isDark
    val annotated = remember(text, dim, dark) {
        buildAnnotatedString {
            for (span in ansiSpans(text)) {
                withStyle(
                    SpanStyle(
                        color = span.color?.let { Color(adaptAnsiColor(it, dark)) } ?: dim,
                        fontWeight = if (span.bold) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                ) {
                    append(span.text)
                }
            }
        }
    }
    SelectionContainer {
        Text(
            annotated,
            modifier = modifier,
            fontFamily = MonoFamily,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
        )
    }
}

@Composable
@Suppress("ModifierParameter")
fun DiffView(oldText: String, newText: String, path: String? = null, modifier: Modifier = Modifier) {
    val lines = remember(oldText, newText) { diffLines(oldText, newText) }
    val shown = lines.take(500)
    val language = remember(path) { languageFor(path) }
    val patch = remember(lines, path) { diffPatch(path, lines) }
    val clipboard = LocalClipboardManager.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, Hairline, RoundedCornerShape(10.dp))
            .background(Obsidian2)
            .heightIn(max = 360.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                path?.takeIf { it.isNotBlank() } ?: "DIFF",
                color = AuroraViolet,
                fontFamily = MonoFamily,
                fontSize = 11.5.sp,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            AuroraIconButton(
                Icons.Outlined.ContentCopy,
                "Salin patch",
                { clipboard.setText(AnnotatedString(patch)) },
            )
        }
        HorizontalDivider(color = Hairline)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 4.dp)) {
            var oldNo = 1
            var newNo = 1
            for (line in shown) {
                val color = when (line.kind) {
                    DiffKind.ADDED -> AuroraGreen
                    DiffKind.REMOVED -> AuroraRose
                    DiffKind.SAME -> MistDim
                }
                val bg = when (line.kind) {
                    DiffKind.ADDED -> AuroraGreen.copy(alpha = 0.07f)
                    DiffKind.REMOVED -> AuroraRose.copy(alpha = 0.07f)
                    DiffKind.SAME -> Color.Transparent
                }
                val oldLabel = if (line.kind == DiffKind.ADDED) "" else oldNo.toString()
                val newLabel = if (line.kind == DiffKind.REMOVED) "" else newNo.toString()
                Row(
                    Modifier.fillMaxWidth().background(bg).padding(horizontal = 8.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        oldLabel,
                        color = MistFaint,
                        fontFamily = MonoFamily,
                        fontSize = 11.5.sp,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(24.dp),
                    )
                    Text(
                        newLabel,
                        color = MistFaint,
                        fontFamily = MonoFamily,
                        fontSize = 11.5.sp,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(24.dp).padding(end = 4.dp),
                    )
                    Text(
                        when (line.kind) {
                            DiffKind.ADDED -> "+"
                            DiffKind.REMOVED -> "−"
                            DiffKind.SAME -> " "
                        },
                        color = color.copy(alpha = 0.8f),
                        fontFamily = MonoFamily,
                        fontSize = 12.sp,
                        modifier = Modifier.width(12.dp),
                    )
                    Text(
                        highlightLine(line.text.ifEmpty { " " }, language),
                        color = color,
                        fontFamily = MonoFamily,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
                when (line.kind) {
                    DiffKind.ADDED -> newNo++
                    DiffKind.REMOVED -> oldNo++
                    DiffKind.SAME -> {
                        oldNo++
                        newNo++
                    }
                }
            }
        }
        if (lines.size > shown.size) {
            Text(
                "… ${lines.size - shown.size} baris lagi",
                color = MistFaint,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
@Suppress("ModifierParameter")
fun FileCodeView(
    content: String,
    path: String? = null,
    query: String = "",
    wrap: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val indexed = remember(content) { content.lines().mapIndexed { index, line -> index + 1 to line } }
    val shown = remember(indexed, query) {
        if (query.isBlank()) indexed.take(5000)
        else indexed.filter { it.second.contains(query, ignoreCase = true) }.take(500)
    }
    val language = remember(path) { languageFor(path) }
    val syntax = if (LocalCurhatoPalette.current.isDark) DarkSyntax else LightSyntax
    val highlighted = remember(shown, language, syntax) {
        buildAnnotatedString {
            shown.forEachIndexed { position, (number, line) ->
                if (position > 0) append('\n')
                withStyle(SpanStyle(color = syntax.faint)) { append("%4d  ".format(number)) }
                append(highlightLine(line, language, syntax))
            }
        }
    }
    val scroll = if (wrap) Modifier else Modifier.horizontalScroll(rememberScrollState())
    SelectionContainer {
        Text(
            highlighted,
            modifier = modifier
                .fillMaxWidth()
                .then(scroll)
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
            fontFamily = MonoFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = MistDim,
            softWrap = wrap,
        )
    }
}
