package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed interface MdBlock {
    data class Paragraph(val text: String) : MdBlock
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Code(val language: String, val code: String) : MdBlock
    data class Bullet(val text: String) : MdBlock
}

@Composable
fun MarkdownMessageView(
    text: String,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    val blocks = remember(text) { parseMarkdownBlocks(text) }
    SelectionContainer(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            blocks.forEach { block ->
                when (block) {
                    is MdBlock.Heading -> Text(
                        text = formatInlineMarkdown(block.text, MaterialTheme.colorScheme.primary),
                        style = when (block.level) {
                            1 -> MaterialTheme.typography.titleLarge
                            2 -> MaterialTheme.typography.titleMedium
                            else -> MaterialTheme.typography.titleSmall
                        },
                        color = textColor,
                        fontWeight = FontWeight.SemiBold
                    )
                    is MdBlock.Bullet -> Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("•", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = formatInlineMarkdown(block.text, MaterialTheme.colorScheme.primary),
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    is MdBlock.Paragraph -> Text(
                        text = formatInlineMarkdown(block.text, MaterialTheme.colorScheme.primary),
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor
                    )
                    is MdBlock.Code -> CodeBlockCard(language = block.language, code = block.code)
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(language: String, code: String) {
    val studioColors = LocalStudioColors.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    val highlighted = remember(code, language) { SyntaxHighlighter.highlight(code, language) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = studioColors.codeBackground,
        border = BorderStroke(1.dp, studioColors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF131A29))
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = language.ifBlank { "code" }.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(code))
                        copied = true
                        scope.launch {
                            delay(1600)
                            copied = false
                        }
                    },
                    modifier = Modifier.testTag("copy_code_button")
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_code),
                        tint = if (copied) studioColors.success else Color(0xFF94A3B8),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = highlighted,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = Color(0xFFE2E8F0),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp)
            )
        }
    }
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val lines = raw.lines()
    val result = mutableListOf<MdBlock>()
    var inCode = false
    var codeLang = ""
    val codeBuf = StringBuilder()
    val paraBuf = StringBuilder()

    fun flushPara() {
        val text = paraBuf.toString().trim()
        if (text.isNotEmpty()) result.add(MdBlock.Paragraph(text))
        paraBuf.clear()
    }

    for (line in lines) {
        if (line.trimStart().startsWith("```")) {
            if (!inCode) {
                flushPara()
                inCode = true
                codeLang = line.trimStart().removePrefix("```").trim()
                codeBuf.clear()
            } else {
                result.add(MdBlock.Code(codeLang, codeBuf.toString().trimEnd()))
                inCode = false
                codeLang = ""
                codeBuf.clear()
            }
            continue
        }
        if (inCode) {
            codeBuf.appendLine(line)
            continue
        }
        val trimmed = line.trim()
        when {
            trimmed.isEmpty() -> flushPara()
            trimmed.startsWith("### ") -> { flushPara(); result.add(MdBlock.Heading(3, trimmed.removePrefix("### "))) }
            trimmed.startsWith("## ") -> { flushPara(); result.add(MdBlock.Heading(2, trimmed.removePrefix("## "))) }
            trimmed.startsWith("# ") -> { flushPara(); result.add(MdBlock.Heading(1, trimmed.removePrefix("# "))) }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                flushPara()
                result.add(MdBlock.Bullet(trimmed.drop(2)))
            }
            else -> {
                if (paraBuf.isNotEmpty()) paraBuf.append('\n')
                paraBuf.append(line)
            }
        }
    }
    if (inCode && codeBuf.isNotEmpty()) {
        result.add(MdBlock.Code(codeLang, codeBuf.toString().trimEnd()))
    } else {
        flushPara()
    }
    return result
}

private fun formatInlineMarkdown(text: String, accentColor: Color): AnnotatedString {
    val inlineRegex = Regex("""(\*\*[^*]+\*\*|`[^`]+`|\*[^*]+\*)""")
    return buildAnnotatedString {
        var cursor = 0
        inlineRegex.findAll(text).forEach { match ->
            if (match.range.first > cursor) {
                append(text.substring(cursor, match.range.first))
            }
            val token = match.value
            when {
                token.startsWith("**") && token.endsWith("**") -> {
                    val start = length
                    append(token.removeSurrounding("**"))
                    addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, length)
                }
                token.startsWith("`") && token.endsWith("`") -> {
                    val start = length
                    append(token.removeSurrounding("`"))
                    addStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            color = accentColor,
                            background = accentColor.copy(alpha = 0.14f)
                        ),
                        start,
                        length
                    )
                }
                token.startsWith("*") && token.endsWith("*") -> {
                    val start = length
                    append(token.removeSurrounding("*"))
                    addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, length)
                }
                else -> append(token)
            }
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            append(text.substring(cursor))
        }
    }
}
