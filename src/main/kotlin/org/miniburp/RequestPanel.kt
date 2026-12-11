package org.miniburp

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.fileChooser.FileChooserFactory
import com.intellij.openapi.fileChooser.FileSaverDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.JBColor
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.components.JBTextField
import com.intellij.ui.table.JBTable
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.Font
import java.awt.GridLayout
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import javax.swing.*
import javax.swing.table.DefaultTableModel

class RequestPanel(private val project: Project) : JPanel(BorderLayout(0, 6)) {

    companion object {
        /** Largest body actually placed into a JTextArea. */
        private const val MAX_BODY_DISPLAY = 1_000_000   // ~1 MB
        /** Largest body passed to the pretty-printer. */
        private const val MAX_PRETTY_JSON  = 500_000     // ~500 KB
    }

    // ── top strip ─────────────────────────────────────────────────
    private val methodCombo = JComboBox(RequestPresets.METHODS.toTypedArray())
    private val urlField    = JBTextField()
    private val sendButton  = JButton("Send ▶")
    private val clearButton = JButton("Clear")
    private val statusLabel = JLabel(" ")

    // ── request tabs ──────────────────────────────────────────────
    private val tabs        = JTabbedPane()
    private val headerModel = DefaultTableModel(arrayOf("Header", "Value"), 0)
    private val headerTable = JBTable(headerModel)
    private val bodyArea    = JBTextArea()
    private val rawArea     = JBTextArea()

    // ── response ──────────────────────────────────────────────────
    private val respStatusLabel = JLabel(" ")
    private val respHeaderModel = object : DefaultTableModel(arrayOf("Header", "Value"), 0) {
        override fun isCellEditable(row: Int, column: Int) = false
    }
    private val respHeaderTable = JBTable(respHeaderModel)
    private val respBodyArea    = JBTextArea()
    private val respRawArea     = JBTextArea()
    private val respTabs        = JTabbedPane()
    private val prettyJsonCheck = JCheckBox("Pretty JSON", true)
    private val copyBodyButton  = JButton("Copy body")
    private val saveBodyButton  = JButton("Save body…")

    private var lastResponse: HttpSender.Response? = null

    init {
        border = BorderFactory.createEmptyBorder(6, 6, 6, 6)
        add(buildTopStrip(), BorderLayout.NORTH)
        add(buildTabs(), BorderLayout.CENTER)
        wireActions()
    }

    // ═════════════════════════════════════════════════════════════
    // Top strip
    // ═════════════════════════════════════════════════════════════
    private fun buildTopStrip(): JPanel {
        val strip = JPanel(GridLayout(2, 1, 0, 4))
        strip.add(buildUrlRow())
        strip.add(buildActionRow())
        return strip
    }

    private fun buildUrlRow(): JPanel {
        val row = JPanel(BorderLayout(4, 0))
        methodCombo.preferredSize = Dimension(90, methodCombo.preferredSize.height)
        row.add(methodCombo, BorderLayout.WEST)
        row.add(
            JPanel(BorderLayout(4, 0)).apply {
                add(JBLabel("URL:"), BorderLayout.WEST)
                add(urlField, BorderLayout.CENTER)
            },
            BorderLayout.CENTER
        )
        return row
    }

    private fun buildActionRow(): JPanel {
        val row = JPanel(BorderLayout(4, 0))
        sendButton.font = sendButton.font.deriveFont(Font.BOLD)

        val buttons = JPanel(FlowLayout(FlowLayout.LEFT, 4, 0)).apply {
            add(sendButton)
            add(clearButton)
        }
        row.add(buttons, BorderLayout.WEST)

        statusLabel.horizontalAlignment = SwingConstants.RIGHT
        statusLabel.foreground = JBColor.GRAY
        row.add(statusLabel, BorderLayout.CENTER)
        return row
    }

    // ═════════════════════════════════════════════════════════════
    // Main tabs
    // ═════════════════════════════════════════════════════════════
    private fun buildTabs(): JTabbedPane {
        tabs.tabLayoutPolicy = JTabbedPane.SCROLL_TAB_LAYOUT
        tabs.addTab("Headers",  buildRequestHeadersTab())
        tabs.addTab("Body",     buildRequestBodyTab())
        tabs.addTab("Raw",      buildRequestRawTab())
        tabs.addTab("Response", buildResponseTab())
        return tabs
    }

    // ── request headers tab ──────────────────────────────────────
    private fun buildRequestHeadersTab(): JPanel {
        val panel = JPanel(BorderLayout(0, 4))

        val toolbar = JPanel(FlowLayout(FlowLayout.LEFT, 4, 0)).apply {
            add(buildPresetButton())
            add(JButton("+ Add").apply {
                toolTipText = "Add an empty header row"
                addActionListener { headerModel.addRow(arrayOf("", "")) }
            })
            add(JButton("− Remove").apply {
                toolTipText = "Remove selected header row"
                addActionListener {
                    val row = headerTable.selectedRow
                    if (row >= 0) headerModel.removeRow(row)
                }
            })
        }

        headerTable.fillsViewportHeight = true
        panel.add(toolbar, BorderLayout.NORTH)
        panel.add(JBScrollPane(headerTable), BorderLayout.CENTER)
        return panel
    }

    private fun buildPresetButton(): JButton {
        val button = JButton("Add preset ▾").apply {
            toolTipText = "Quick-add User-Agent, security, or common headers"
        }
        val popup = JPopupMenu()

        val uaMenu = JMenu("User-Agent")
        RequestPresets.USER_AGENTS.forEach { (label, value) ->
            uaMenu.add(JMenuItem(label).apply {
                addActionListener { setOrAddHeader("User-Agent", value) }
            })
        }
        popup.add(uaMenu)

        val secMenu = JMenu("Security / bypass")
        RequestPresets.SECURITY_HEADERS.forEach { (name, value) ->
            secMenu.add(JMenuItem(name).apply {
                addActionListener { setOrAddHeader(name, value) }
            })
        }
        popup.add(secMenu)

        val commonMenu = JMenu("Common")
        RequestPresets.COMMON_HEADERS.forEach { (name, value) ->
            commonMenu.add(JMenuItem(name).apply {
                addActionListener { setOrAddHeader(name, value) }
            })
        }
        popup.add(commonMenu)

        button.addActionListener { popup.show(button, 0, button.height) }
        return button
    }

    // ── request body tab ─────────────────────────────────────────
    private fun buildRequestBodyTab(): JPanel {
        bodyArea.lineWrap = true
        bodyArea.wrapStyleWord = true
        bodyArea.font = Font(Font.MONOSPACED, Font.PLAIN, 12)
        return JPanel(BorderLayout()).apply {
            add(JBScrollPane(bodyArea), BorderLayout.CENTER)
        }
    }

    // ── request raw tab ──────────────────────────────────────────
    private fun buildRequestRawTab(): JPanel {
        rawArea.lineWrap = false
        rawArea.font = Font(Font.MONOSPACED, Font.PLAIN, 12)

        val footer = JPanel(FlowLayout(FlowLayout.LEFT, 4, 0)).apply {
            add(JButton("Form→Raw").apply {
                toolTipText = "Regenerate the raw text from the form"
                addActionListener { rawArea.text = serializeRaw() }
            })
            add(JButton("Raw→Form").apply {
                toolTipText = "Apply the raw text to the form"
                addActionListener { parseRawIntoForm() }
            })
            add(JButton("Copy cURL").apply {
                toolTipText = "Copy this request as a cURL command"
                addActionListener { copyAsCurl() }
            })
        }

        return JPanel(BorderLayout(0, 4)).apply {
            add(JBScrollPane(rawArea), BorderLayout.CENTER)
            add(footer, BorderLayout.SOUTH)
        }
    }

    // ═════════════════════════════════════════════════════════════
    // Response tab (status line + sub-tabs)
    // ═════════════════════════════════════════════════════════════
    private fun buildResponseTab(): JPanel {
        val panel = JPanel(BorderLayout(0, 4))

        respStatusLabel.horizontalAlignment = SwingConstants.LEFT
        respStatusLabel.font = respStatusLabel.font.deriveFont(Font.BOLD)
        respStatusLabel.border = BorderFactory.createEmptyBorder(4, 4, 4, 4)
        respStatusLabel.text = "(no response yet)"

        respTabs.tabLayoutPolicy = JTabbedPane.SCROLL_TAB_LAYOUT
        respTabs.addTab("Headers", buildResponseHeadersTab())
        respTabs.addTab("Body",    buildResponseBodyTab())
        respTabs.addTab("Raw",     buildResponseRawTab())

        panel.add(respStatusLabel, BorderLayout.NORTH)
        panel.add(respTabs, BorderLayout.CENTER)
        return panel
    }

    private fun buildResponseHeadersTab(): JPanel {
        val panel = JPanel(BorderLayout(0, 4))

        val toolbar = JPanel(FlowLayout(FlowLayout.LEFT, 4, 0)).apply {
            add(JButton("Copy headers").apply {
                toolTipText = "Copy all response headers to the clipboard"
                addActionListener {
                    val resp = lastResponse ?: return@addActionListener
                    val sb = StringBuilder()
                    resp.headers.forEach { (name, values) ->
                        values.forEach { v -> sb.append(name).append(": ").append(v).append('\n') }
                    }
                    copyToClipboard(sb.toString(), "response headers")
                }
            })
        }

        respHeaderTable.fillsViewportHeight = true
        respHeaderTable.autoCreateRowSorter = true

        panel.add(toolbar, BorderLayout.NORTH)
        panel.add(JBScrollPane(respHeaderTable), BorderLayout.CENTER)
        return panel
    }

    private fun buildResponseBodyTab(): JPanel {
        respBodyArea.isEditable = false
        respBodyArea.lineWrap = true
        respBodyArea.wrapStyleWord = true
        respBodyArea.font = Font(Font.MONOSPACED, Font.PLAIN, 12)
        respBodyArea.text = "(no response yet)"

        prettyJsonCheck.toolTipText = "Pretty-print JSON bodies (≤ 500 KB)"

        val toolbar = JPanel(FlowLayout(FlowLayout.LEFT, 4, 0)).apply {
            add(prettyJsonCheck)
            add(copyBodyButton)
            add(saveBodyButton)
        }

        prettyJsonCheck.addActionListener { renderBody() }
        copyBodyButton.addActionListener {
            val body = lastResponse?.body ?: return@addActionListener
            if (body.isEmpty()) {
                setStatus("Response body is empty", JBColor.GRAY)
                return@addActionListener
            }
            copyToClipboard(body, "response body (${formatBytes(body.length.toLong())})")
        }
        saveBodyButton.addActionListener { saveResponseBody() }

        return JPanel(BorderLayout(0, 4)).apply {
            add(toolbar, BorderLayout.NORTH)
            add(JBScrollPane(respBodyArea), BorderLayout.CENTER)
        }
    }

    private fun buildResponseRawTab(): JPanel {
        respRawArea.isEditable = false
        respRawArea.lineWrap = false
        respRawArea.font = Font(Font.MONOSPACED, Font.PLAIN, 12)

        val toolbar = JPanel(FlowLayout(FlowLayout.LEFT, 4, 0)).apply {
            add(JButton("Copy raw").apply {
                addActionListener {
                    if (respRawArea.text.isEmpty()) return@addActionListener
                    copyToClipboard(respRawArea.text, "raw response")
                }
            })
        }

        return JPanel(BorderLayout(0, 4)).apply {
            add(toolbar, BorderLayout.NORTH)
            add(JBScrollPane(respRawArea), BorderLayout.CENTER)
        }
    }

    // ═════════════════════════════════════════════════════════════
    // Wiring
    // ═════════════════════════════════════════════════════════════
    private fun wireActions() {
        sendButton.addActionListener { send() }
        urlField.addActionListener { send() }
        clearButton.addActionListener { clearAll() }

        tabs.addChangeListener {
            if (tabs.selectedIndex == 2 && rawArea.text.isBlank()) {
                rawArea.text = serializeRaw()
            }
        }
    }

    // ═════════════════════════════════════════════════════════════
    // Send
    // ═════════════════════════════════════════════════════════════
    private fun send() {
        val onRawTab = tabs.selectedIndex == 2

        val (method, rawUrl, headers, body) = if (onRawTab) {
            val raw = parseRaw(rawArea.text)
            RawRequest(raw.method, raw.url, raw.headers, raw.body)
        } else {
            RawRequest(
                methodCombo.selectedItem?.toString() ?: "GET",
                urlField.text.trim(),
                collectHeaders(),
                bodyArea.text
            )
        }

        if (rawUrl.isEmpty()) {
            setStatus("URL is empty", JBColor.RED)
            return
        }

        val finalUrl = resolveUrl(rawUrl, headers)
        setStatus("Sending…", JBColor.GRAY)
        sendButton.isEnabled = false

        ApplicationManager.getApplication().executeOnPooledThread {
            val start = System.currentTimeMillis()
            try {
                val resp = HttpSender.send(method, finalUrl, headers, body)
                val elapsed = System.currentTimeMillis() - start
                SwingUtilities.invokeLater {
                    showResponse(resp, elapsed)
                    sendButton.isEnabled = true
                }
            } catch (ex: Exception) {
                SwingUtilities.invokeLater {
                    lastResponse = null
                    respStatusLabel.text = "ERROR"
                    respStatusLabel.foreground = JBColor.RED
                    respHeaderModel.rowCount = 0
                    respBodyArea.text = "ERROR: ${ex.message}\n\n${ex.stackTraceToString()}"
                    respBodyArea.caretPosition = 0
                    respRawArea.text = respBodyArea.text
                    tabs.selectedIndex = 3
                    respTabs.selectedIndex = 0
                    setStatus("Error: ${ex.message ?: ex.javaClass.simpleName}", JBColor.RED)
                    sendButton.isEnabled = true
                }
            }
        }
    }

    private fun showResponse(resp: HttpSender.Response, elapsedMs: Long) {
        lastResponse = resp

        val color = when {
            resp.status in 200..299 -> JBColor(0x2E7D32, 0x81C784)
            resp.status in 300..399 -> JBColor(0xE65100, 0xFFB74D)
            else                    -> JBColor(0xC62828, 0xEF5350)
        }
        val bodyLen = (resp.body?.length ?: 0).toLong()
        respStatusLabel.text = buildString {
            append("HTTP/1.1 ").append(resp.status)
            append("  ·  ").append(formatBytes(bodyLen))
            append("  ·  ").append(elapsedMs).append(" ms")
            append("  ·  ").append(resp.headers.size).append(" headers")
        }
        respStatusLabel.foreground = color
        setStatus("${resp.status} · ${elapsedMs} ms", color)

        respHeaderModel.rowCount = 0
        resp.headers.forEach { (name, values) ->
            values.forEach { v -> respHeaderModel.addRow(arrayOf(name, v)) }
        }

        renderBody()

        val rawSb = StringBuilder()
        rawSb.append("HTTP/1.1 ").append(resp.status).append('\n')
        resp.headers.forEach { (name, values) ->
            values.forEach { v -> rawSb.append(name).append(": ").append(v).append('\n') }
        }
        rawSb.append('\n')
        val rawBody = resp.body ?: ""
        if (rawBody.length > MAX_BODY_DISPLAY) {
            rawSb.append(rawBody, 0, MAX_BODY_DISPLAY)
            rawSb.append("\n\n[... truncated: showing ")
                .append(formatBytes(MAX_BODY_DISPLAY.toLong()))
                .append(" of ")
                .append(formatBytes(rawBody.length.toLong()))
                .append(" — use Save body… for the full payload]")
        } else {
            rawSb.append(rawBody)
        }
        respRawArea.text = rawSb.toString()
        respRawArea.caretPosition = 0

        tabs.selectedIndex = 3
        respTabs.selectedIndex = 0
    }

    // ═════════════════════════════════════════════════════════════
    // Response body rendering (the crash-safe path)
    // ═════════════════════════════════════════════════════════════
    private fun renderBody() {
        val resp = lastResponse
        if (resp == null) {
            respBodyArea.text = "(no response yet)"
            return
        }

        val contentType = resp.headers.entries.firstOrNull {
            it.key.equals("Content-Type", ignoreCase = true)
        }?.value?.firstOrNull()

        val body = resp.body
        if (body.isNullOrEmpty()) {
            respBodyArea.text = "(empty body)"
            return
        }

        if (isBinaryContentType(contentType)) {
            respBodyArea.text =
                "(binary content · ${formatBytes(body.length.toLong())})\n\n" +
                        "Content-Type: ${contentType ?: "?"}\n\n" +
                        "Use Save body… to write it to disk."
            return
        }

        val truncated = body.length > MAX_BODY_DISPLAY
        val effective = if (truncated) body.substring(0, MAX_BODY_DISPLAY) else body

        val isJson = looksLikeJson(effective, contentType)
        val display = if (isJson
            && prettyJsonCheck.isSelected
            && effective.length <= MAX_PRETTY_JSON
        ) {
            runCatching { prettyJson(effective) }.getOrDefault(effective)
        } else {
            effective
        }

        respBodyArea.text = if (truncated) {
            display +
                    "\n\n═══════════════════════════════\n" +
                    "TRUNCATED: showing ${formatBytes(MAX_BODY_DISPLAY.toLong())} " +
                    "of ${formatBytes(body.length.toLong())} total.\n" +
                    "Use Save body… to write the full response to disk."
        } else {
            display
        }
        respBodyArea.caretPosition = 0
    }

    private fun looksLikeJson(body: String, contentType: String?): Boolean {
        if (contentType?.contains("json", ignoreCase = true) == true) return true
        val t = body.trimStart()
        return t.startsWith("{") || t.startsWith("[")
    }

    private fun isBinaryContentType(ct: String?): Boolean {
        if (ct == null) return false
        val lc = ct.lowercase()
        return lc.startsWith("image/") || lc.startsWith("audio/") || lc.startsWith("video/") ||
                lc.contains("octet-stream") || lc.contains("pdf") || lc.contains("zip") ||
                lc.contains("gzip") || lc.contains("font") || lc.contains("protobuf")
    }

    /** Minimal indenting JSON beautifier — no external dependency. */
    private fun prettyJson(json: String): String {
        val sb = StringBuilder(json.length + json.length / 3)
        var indent = 0
        var inString = false
        var escape = false

        for (c in json) {
            when {
                escape -> { sb.append(c); escape = false }
                inString -> {
                    sb.append(c)
                    if (c == '\\') escape = true
                    else if (c == '"') inString = false
                }
                c == '"' -> { sb.append(c); inString = true }
                c == '{' || c == '[' -> {
                    sb.append(c).append('\n')
                    indent++
                    appendIndent(sb, indent)
                }
                c == '}' || c == ']' -> {
                    sb.append('\n')
                    if (indent > 0) indent--
                    appendIndent(sb, indent)
                    sb.append(c)
                }
                c == ',' -> { sb.append(",\n"); appendIndent(sb, indent) }
                c == ':' -> sb.append(": ")
                c.isWhitespace() -> { /* skip */ }
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun appendIndent(sb: StringBuilder, n: Int) {
        repeat(n) { sb.append("  ") }
    }

    // ═════════════════════════════════════════════════════════════
    // Save body — fixed overload + bound file
    // ═════════════════════════════════════════════════════════════
    private fun saveResponseBody() {
        val body = lastResponse?.body ?: return
        if (body.isEmpty()) {
            setStatus("Nothing to save", JBColor.GRAY)
            return
        }

        val descriptor = FileSaverDescriptor(
            "Save Response Body",
            "Write the full response body to disk"
        )
        val dialog = FileChooserFactory.getInstance()
            .createSaveFileDialog(descriptor, this)

        // Disambiguate: pass a typed VirtualFile? so Kotlin picks
        // save(VirtualFile?, String?) instead of save(Path?, String?).
        val initial: VirtualFile? = null
        val wrapper = dialog.save(initial, "response.txt") ?: return

        val file: File = wrapper.file
        try {
            file.writeText(body)
            setStatus(
                "Saved ${formatBytes(body.length.toLong())} to ${file.name}",
                JBColor(0x2E7D32, 0x81C784)
            )
        } catch (ex: Exception) {
            setStatus("Save failed: ${ex.message}", JBColor.RED)
        }
    }

    // ═════════════════════════════════════════════════════════════
    // Misc helpers
    // ═════════════════════════════════════════════════════════════
    private fun copyToClipboard(text: String, label: String) {
        val sel = StringSelection(text)
        Toolkit.getDefaultToolkit().systemClipboard.setContents(sel, sel)
        setStatus("Copied $label", JBColor(0x2E7D32, 0x81C784))
    }

    private fun setStatus(text: String, color: Color) {
        statusLabel.text = text
        statusLabel.foreground = color
    }

    private fun clearAll() {
        headerModel.rowCount = 0
        bodyArea.text = ""
        rawArea.text = ""
        lastResponse = null
        respHeaderModel.rowCount = 0
        respBodyArea.text = "(no response yet)"
        respRawArea.text = ""
        respStatusLabel.text = "(no response yet)"
        respStatusLabel.foreground = JBColor.GRAY
        setStatus(" ", JBColor.GRAY)
    }

    private fun formatBytes(n: Long): String = when {
        n < 1024                -> "$n B"
        n < 1024L * 1024        -> String.format("%.1f KB", n / 1024.0)
        n < 1024L * 1024 * 1024 -> String.format("%.1f MB", n / (1024.0 * 1024.0))
        else                    -> String.format("%.2f GB", n / (1024.0 * 1024.0 * 1024.0))
    }

    // ═════════════════════════════════════════════════════════════
    // Copy as cURL
    // ═════════════════════════════════════════════════════════════
    private fun copyAsCurl() {
        val method  = methodCombo.selectedItem?.toString() ?: "GET"
        val url     = urlField.text.trim()
        val headers = collectHeaders()
        val body    = bodyArea.text

        val sb = StringBuilder("curl --http1.1 -X ").append(method)
        if (url.isNotEmpty()) sb.append(" \\\n  '").append(url).append('\'')
        headers.forEach { (name, values) ->
            values.forEach { v ->
                sb.append(" \\\n  -H '")
                    .append(escapeShell(name)).append(": ")
                    .append(escapeShell(v)).append('\'')
            }
        }
        if (body.isNotEmpty()) {
            sb.append(" \\\n  --data-raw '").append(escapeShell(body)).append('\'')
        }
        copyToClipboard(sb.toString(), "cURL command")
    }

    private fun escapeShell(s: String) = s.replace("'", "'\\''")

    // ═════════════════════════════════════════════════════════════
    // Header helpers
    // ═════════════════════════════════════════════════════════════
    private fun collectHeaders(): Map<String, List<String>> {
        val map = linkedMapOf<String, MutableList<String>>()
        for (i in 0 until headerModel.rowCount) {
            val name  = headerModel.getValueAt(i, 0)?.toString()?.trim() ?: ""
            val value = headerModel.getValueAt(i, 1)?.toString() ?: ""
            if (name.isNotEmpty()) map.getOrPut(name) { mutableListOf() }.add(value)
        }
        return map
    }

    private fun setOrAddHeader(name: String, value: String) {
        for (i in 0 until headerModel.rowCount) {
            val existing = headerModel.getValueAt(i, 0)?.toString() ?: ""
            if (existing.equals(name, ignoreCase = true)) {
                headerModel.setValueAt(value, i, 1)
                return
            }
        }
        headerModel.addRow(arrayOf(name, value))
    }

    private fun resolveUrl(url: String, headers: Map<String, List<String>>): String {
        if (url.startsWith("http://") || url.startsWith("https://")) return url
        val host = headers.entries.firstOrNull {
            it.key.equals("Host", ignoreCase = true)
        }?.value?.firstOrNull() ?: return url
        return if (url.startsWith("/")) "https://$host$url" else "https://$host/$url"
    }

    // ═════════════════════════════════════════════════════════════
    // Raw request serialisation / parsing
    // ═════════════════════════════════════════════════════════════
    private fun serializeRaw(): String {
        val method = methodCombo.selectedItem?.toString() ?: "GET"
        val url    = urlField.text.trim()
        val sb = StringBuilder()
        sb.append(method).append(' ').append(url).append(" HTTP/1.1\r\n")
        for (i in 0 until headerModel.rowCount) {
            val name  = headerModel.getValueAt(i, 0)?.toString()?.trim() ?: ""
            val value = headerModel.getValueAt(i, 1)?.toString() ?: ""
            if (name.isNotEmpty()) sb.append(name).append(": ").append(value).append("\r\n")
        }
        sb.append("\r\n")
        val body = bodyArea.text
        if (body.isNotEmpty()) sb.append(body)
        return sb.toString()
    }

    private fun parseRawIntoForm() {
        val raw = parseRaw(rawArea.text)
        methodCombo.selectedItem = raw.method
        urlField.text = raw.url
        headerModel.rowCount = 0
        raw.headers.forEach { (name, values) ->
            values.forEach { v -> headerModel.addRow(arrayOf(name, v)) }
        }
        bodyArea.text = raw.body
        setStatus("Applied raw → form", JBColor(0x2E7D32, 0x81C784))
    }

    private fun parseRaw(text: String): RawRequest {
        val lines = text.split(Regex("\\r?\\n"), limit = -1)
        if (lines.isEmpty() || lines[0].isBlank())
            return RawRequest("GET", "", emptyMap(), "")

        val first  = lines[0].trim().split(Regex("\\s+"), limit = 3)
        val method = first.getOrElse(0) { "GET" }.uppercase()
        val url    = first.getOrElse(1) { "" }

        val headers = linkedMapOf<String, MutableList<String>>()
        var i = 1
        while (i < lines.size) {
            val line = lines[i]
            if (line.isBlank()) { i++; break }
            val colon = line.indexOf(':')
            if (colon > 0) {
                val name  = line.substring(0, colon).trim()
                val value = line.substring(colon + 1).trim()
                headers.getOrPut(name) { mutableListOf() }.add(value)
            }
            i++
        }

        val body = buildString {
            while (i < lines.size) {
                append(lines[i])
                if (i < lines.size - 1) append('\n')
                i++
            }
        }
        return RawRequest(method, url, headers, body)
    }

    private data class RawRequest(
        val method: String,
        val url: String,
        val headers: Map<String, List<String>>,
        val body: String
    )
}