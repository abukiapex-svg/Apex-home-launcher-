package com.apex.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {

    private lateinit var root: LinearLayout
    private lateinit var desktop: FrameLayout
    private lateinit var topPanel: LinearLayout
    private lateinit var dock: LinearLayout
    private lateinit var startPanel: LinearLayout
    private lateinit var clockView: TextView
    private lateinit var batteryView: TextView

    private val ui = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private val workspaceDir by lazy {
        File(filesDir, "Workspace").apply { mkdirs() }
    }

    private var lightMode = false
    private var windowCount = 0
    private var startVisible = false

    private val darkBg = Color.rgb(10, 17, 30)
    private val lightBg = Color.rgb(229, 236, 246)
    private val darkPanel = Color.rgb(13, 23, 40)
    private val lightPanel = Color.rgb(247, 249, 253)
    private val darkWindow = Color.rgb(27, 40, 60)
    private val lightWindow = Color.rgb(255, 255, 255)
    private val accent = Color.rgb(48, 145, 245)

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()

    private fun bg(): Int = if (lightMode) lightBg else darkBg
    private fun panelColor(): Int = if (lightMode) lightPanel else darkPanel
    private fun windowColor(): Int = if (lightMode) lightWindow else darkWindow
    private fun fg(): Int = if (lightMode) Color.rgb(25, 35, 50) else Color.WHITE
    private fun muted(): Int = if (lightMode) Color.rgb(85, 100, 120) else Color.rgb(190, 205, 225)

    private fun shape(color: Int, radius: Float = 16f): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun label(text: String, size: Float = 14f, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(fg())
            gravity = Gravity.CENTER_VERTICAL
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(7), dp(10), dp(7))
        }

    private fun button(text: String, action: () -> Unit): TextView =
        label(text, 13f, true).apply {
            gravity = Gravity.CENTER
            background = shape(if (lightMode) Color.rgb(226, 236, 249) else Color.rgb(38, 57, 82), 12f)
            setOnClickListener { action() }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lightMode = getPreferences(MODE_PRIVATE).getBoolean("light_mode", false)
        buildDesktop()
        updateClock()
    }

    override fun onResume() {
        super.onResume()
        refreshInstalledAppsIfReady()
    }

    override fun onDestroy() {
        super.onDestroy()
        ui.removeCallbacksAndMessages(null)
        executor.shutdownNow()
    }

    private fun buildDesktop() {
        window.statusBarColor = darkBg
        window.navigationBarColor = darkBg
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg())
        }

        topPanel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(7), dp(3), dp(7), dp(3))
            setBackgroundColor(panelColor())
        }

        val brand = label("◆ APEX", 16f, true).apply {
            setTextColor(accent)
        }
        topPanel.addView(brand)

        val clockSpace = Space(this)
        topPanel.addView(clockSpace, LinearLayout.LayoutParams(0, dp(40), 1f))

        clockView = label("", 12f, true)
        batteryView = label("", 11f)
        topPanel.addView(clockView)
        topPanel.addView(batteryView)

        desktop = FrameLayout(this).apply {
            setBackgroundResource(R.drawable.apex_wallpaper)
            clipChildren = false
            clipToPadding = false
        }

        val center = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        center.addView(label("APEX", 42f, true).apply {
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
        })
        center.addView(label("DESKTOP LAUNCHER", 14f, true).apply {
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
        })
        center.addView(label("Tap START to open apps", 12f).apply {
            gravity = Gravity.CENTER
            setTextColor(Color.LTGRAY)
        })
        desktop.addView(center, FrameLayout.LayoutParams(-1, -1))

        startPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(if (lightMode) Color.rgb(248, 250, 255) else Color.rgb(18, 30, 49), 18f)
            elevation = dp(18).toFloat()
            setPadding(dp(10), dp(10), dp(10), dp(10))
            visibility = View.GONE
        }
        desktop.addView(startPanel, FrameLayout.LayoutParams(
            dp(270), dp(420), Gravity.BOTTOM or Gravity.START
        ).apply {
            leftMargin = dp(9)
            bottomMargin = dp(8)
        })

        dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(4), dp(4), dp(4))
            setBackgroundColor(panelColor())
        }

        val start = label("⊞\nSTART", 11f, true).apply {
            gravity = Gravity.CENTER
            setTextColor(accent)
            setOnClickListener { toggleStart() }
        }
        dock.addView(start, LinearLayout.LayoutParams(0, dp(58), 1f))
        addDock("📁\nFiles") { openFileManager() }
        addDock("⌨\nTerminal") { openTerminal() }
        addDock("</>\nCode") { openCodeEditor(null) }
        addDock("⚙\nSettings") { openSettings() }
        addDock("▦\nApps") { openAppDrawer() }

        root.addView(topPanel, LinearLayout.LayoutParams(-1, dp(44)))
        root.addView(desktop, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(dock, LinearLayout.LayoutParams(-1, dp(64)))
        setContentView(root)
        rebuildStartPanel()
    }

    private fun addDock(text: String, action: () -> Unit) {
        val item = label(text, 10f, true).apply {
            gravity = Gravity.CENTER
            setOnClickListener { action() }
        }
        dock.addView(item, LinearLayout.LayoutParams(0, dp(58), 1f))
    }

    private fun updateClock() {
        if (isFinishing) return
        clockView.text = SimpleDateFormat("EEE  HH:mm", Locale.getDefault()).format(Date())
        val battery = registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        batteryView.text = if (level >= 0 && scale > 0) "  ${level * 100 / scale}%  " else ""
        ui.postDelayed({ updateClock() }, 30_000)
    }

    private fun toggleStart() {
        startVisible = !startVisible
        startPanel.visibility = if (startVisible) View.VISIBLE else View.GONE
        if (startVisible) startPanel.bringToFront()
    }

    private fun rebuildStartPanel() {
        startPanel.removeAllViews()
        startPanel.addView(label("APEX APPLICATIONS", 16f, true))
        startPanel.addView(label("Tools and installed Android apps", 11f).apply {
            setTextColor(muted())
        })
        listOf(
            "📁  File Manager" to { openFileManager() },
            "⌨  Terminal" to { openTerminal() },
            "</>  Code Editor" to { openCodeEditor(null) },
            "🧰  Developer Workspace" to { openDeveloperWorkspace() },
            "⚙  Settings & Themes" to { openSettings() },
            "▦  Installed Applications" to { openAppDrawer() }
        ).forEach { (name, action) ->
            val item = label(name, 14f).apply {
                setOnClickListener {
                    startPanel.visibility = View.GONE
                    startVisible = false
                    action()
                }
            }
            startPanel.addView(item)
        }
        startPanel.addView(button("Close menu") {
            startPanel.visibility = View.GONE
            startVisible = false
        })
    }

    private fun openWindow(titleText: String, content: View, widthDp: Int = 330, heightDp: Int = 420) {
        windowCount++

        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(windowColor(), 15f)
            elevation = dp(20).toFloat()
            clipToOutline = true
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(if (lightMode) Color.rgb(214, 230, 250) else Color.rgb(24, 53, 86))
        }

        val title = label("◆  $titleText", 13f, true)
        header.addView(title, LinearLayout.LayoutParams(0, dp(44), 1f))

        val minimize = label("—", 17f).apply { gravity = Gravity.CENTER }
        val maximize = label("□", 17f).apply { gravity = Gravity.CENTER }
        val close = label("×", 21f).apply { gravity = Gravity.CENTER }
        header.addView(minimize, LinearLayout.LayoutParams(dp(35), dp(44)))
        header.addView(maximize, LinearLayout.LayoutParams(dp(35), dp(44)))
        header.addView(close, LinearLayout.LayoutParams(dp(38), dp(44)))

        val bodyScroll = ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        }

        shell.addView(header)
        shell.addView(bodyScroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val lp = FrameLayout.LayoutParams(dp(widthDp), dp(heightDp), Gravity.TOP or Gravity.START).apply {
            leftMargin = dp(12 + ((windowCount - 1) % 4) * 12)
            topMargin = dp(35 + ((windowCount - 1) % 4) * 18)
        }
        desktop.addView(shell, lp)
        shell.bringToFront()
        if (startPanel.visibility == View.VISIBLE) startPanel.bringToFront()

        close.setOnClickListener { desktop.removeView(shell) }
        minimize.setOnClickListener { shell.visibility = View.GONE }

        var maximized = false
        var oldX = lp.leftMargin
        var oldY = lp.topMargin
        var oldW = lp.width
        var oldH = lp.height

        maximize.setOnClickListener {
            val p = shell.layoutParams as FrameLayout.LayoutParams
            if (!maximized) {
                oldX = p.leftMargin
                oldY = p.topMargin
                oldW = p.width
                oldH = p.height
                p.width = -1
                p.height = -1
                p.leftMargin = 0
                p.topMargin = 0
                p.gravity = Gravity.TOP or Gravity.START
            } else {
                p.width = oldW
                p.height = oldH
                p.leftMargin = oldX
                p.topMargin = oldY
            }
            maximized = !maximized
            shell.layoutParams = p
        }

        var downRawX = 0f
        var downRawY = 0f
        var originX = 0f
        var originY = 0f
        header.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    shell.bringToFront()
                    downRawX = event.rawX
                    downRawY = event.rawY
                    originX = shell.x
                    originY = shell.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!maximized) {
                        shell.x = (originX + event.rawX - downRawX).coerceIn(0f, (desktop.width - shell.width).toFloat().coerceAtLeast(0f))
                        shell.y = (originY + event.rawY - downRawY).coerceIn(0f, (desktop.height - dp(45)).toFloat().coerceAtLeast(0f))
                    }
                    true
                }
                else -> true
            }
        }
    }

    private fun bodyColumn(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12), dp(10), dp(12), dp(12))
        setBackgroundColor(windowColor())
    }

    private fun openFileManager() {
        var current = workspaceDir
        val column = bodyColumn()
        val pathLabel = label("", 11f).apply { setTextColor(muted()) }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        fun refresh() {
            pathLabel.text = "Workspace / " + current.relativeTo(workspaceDir).path.let {
                if (it == ".") "" else it
            }
            list.removeAllViews()
            if (current != workspaceDir) {
                list.addView(label("⬆  .. (Parent folder)").apply {
                    setOnClickListener {
                        current = current.parentFile ?: workspaceDir
                        refresh()
                    }
                })
            }
            val entries = current.listFiles()?.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
                ?: emptyList()
            if (entries.isEmpty()) list.addView(label("This folder is empty.", 12f).apply { setTextColor(muted()) })
            entries.forEach { file ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val item = label((if (file.isDirectory) "📁  " else "📄  ") + file.name, 13f)
                row.addView(item, LinearLayout.LayoutParams(0, dp(44), 1f))
                val delete = label("⋮", 18f).apply {
                    setOnClickListener {
                        AlertDialog.Builder(this@MainActivity)
                            .setTitle(file.name)
                            .setItems(arrayOf("Open", "Rename", "Delete")) { _, which ->
                                when (which) {
                                    0 -> if (file.isDirectory) {
                                        current = file
                                        refresh()
                                    } else openCodeEditor(file)
                                    1 -> renameFile(file) { refresh() }
                                    2 -> AlertDialog.Builder(this@MainActivity)
                                        .setMessage("Delete ${file.name}?")
                                        .setNegativeButton("Cancel", null)
                                        .setPositiveButton("Delete") { _, _ ->
                                            file.deleteRecursively()
                                            refresh()
                                        }.show()
                                }
                            }.show()
                    }
                }
                row.addView(delete)
                item.setOnClickListener {
                    if (file.isDirectory) {
                        current = file
                        refresh()
                    } else openCodeEditor(file)
                }
                list.addView(row)
            }
        }

        actions.addView(button("+ File") { createFile(current, false) })
        actions.addView(Space(this), LinearLayout.LayoutParams(dp(6), 1))
        actions.addView(button("+ Folder") { createFile(current, true) })
        column.addView(pathLabel)
        column.addView(actions)
        column.addView(list)
        refresh()
        openWindow("File Manager", column, 340, 450)
    }

    private fun createFile(parent: File, directory: Boolean) {
        val input = EditText(this).apply { hint = if (directory) "Folder name" else "filename.txt" }
        AlertDialog.Builder(this)
            .setTitle(if (directory) "New folder" else "New file")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Create") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotBlank() && !name.contains("/") && name != "." && name != "..") {
                    val target = File(parent, name)
                    if (directory) target.mkdirs() else if (!target.exists()) target.writeText("")
                    openFileManager()
                }
            }.show()
    }

    private fun renameFile(file: File, done: () -> Unit) {
        val input = EditText(this).apply { setText(file.name) }
        AlertDialog.Builder(this)
            .setTitle("Rename")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val newName = input.text.toString().trim()
                if (newName.isNotBlank() && !newName.contains("/")) {
                    file.renameTo(File(file.parentFile, newName))
                    done()
                }
            }.show()
    }

    private fun openCodeEditor(file: File?) {
        val target = file ?: File(workspaceDir, "untitled.txt")
        if (!target.exists()) target.writeText("// APEX workspace file\n")
        val column = bodyColumn()
        val filename = label("File: ${target.name}", 12f, true)
        val editor = EditText(this).apply {
            setText(target.readText())
            textSize = 13f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            minLines = 12
            setTextColor(fg())
            setHintTextColor(muted())
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = shape(if (lightMode) Color.rgb(241, 245, 251) else Color.rgb(13, 21, 34), 8f)
        }
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        controls.addView(button("Save") {
            target.writeText(editor.text.toString())
            Toast.makeText(this, "Saved ${target.name}", Toast.LENGTH_SHORT).show()
        })
        controls.addView(Space(this), LinearLayout.LayoutParams(dp(8), 1))
        controls.addView(button("Save as…") {
            saveEditorAs(editor.text.toString())
        })
        column.addView(filename)
        column.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f))
        column.addView(controls)
        openWindow("Code Editor", column, 350, 470)
    }

    private fun saveEditorAs(contents: String) {
        val input = EditText(this).apply { hint = "newfile.kt" }
        AlertDialog.Builder(this)
            .setTitle("Save file in Workspace")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotBlank() && !name.contains("/")) {
                    File(workspaceDir, name).writeText(contents)
                    Toast.makeText(this, "Saved $name", Toast.LENGTH_SHORT).show()
                }
            }.show()
    }

    private fun openTerminal() {
        val column = bodyColumn()
        var cwd = workspaceDir
        val output = TextView(this).apply {
            text = "APEX TERMINAL\nApp-sandbox shell. Type help for examples.\n\n"
            typeface = Typeface.MONOSPACE
            textSize = 12f
            setTextColor(if (lightMode) Color.BLACK else Color.rgb(190, 230, 190))
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        val scroll = ScrollView(this).apply {
            addView(output)
            background = shape(if (lightMode) Color.rgb(242, 245, 249) else Color.rgb(5, 10, 17), 8f)
        }
        val input = EditText(this).apply {
            hint = "Enter command…"
            singleLine = true
            textSize = 13f
            typeface = Typeface.MONOSPACE
        }
        val run = button("Run") {
            val command = input.text.toString().trim()
            if (command.isNotEmpty()) {
                input.setText("")
                output.append("\n$ $command\n")
                if (command == "help") {
                    output.append("Available: pwd, ls, cd NAME, mkdir NAME, touch NAME, cat FILE, echo TEXT > FILE, rm FILE, clear, date, whoami\n")
                } else if (command == "clear") {
                    output.text = ""
                } else {
                    executor.execute {
                        val result = runShellCommand(command, cwd)
                        if (command.startsWith("cd ") && result.second == 0) {
                            val candidate = File(cwd, command.removePrefix("cd ").trim()).canonicalFile
                            if (candidate.path.startsWith(workspaceDir.canonicalPath)) cwd = candidate
                        }
                        runOnUiThread {
                            output.append(result.first + if (result.first.endsWith("\n") || result.first.isEmpty()) "" else "\n")
                            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
                        }
                    }
                }
            }
        }
        column.addView(label("Working directory: app-private Workspace", 11f).apply { setTextColor(muted()) })
        column.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        column.addView(input)
        column.addView(run)
        openWindow("Terminal", column, 350, 460)
    }

    private fun runShellCommand(command: String, directory: File): Pair<String, Int> {
        return try {
            // The shell runs with this app's Android UID and is sandbox-limited.
            val process = ProcessBuilder("sh", "-c", command)
                .directory(directory)
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(4, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                "Command timed out (4 seconds)." to 124
            } else {
                val text = process.inputStream.bufferedReader().use { it.readText() }
                text to process.exitValue()
            }
        } catch (e: Exception) {
            "Error: ${e.message}" to 1
        }
    }

    private fun openSettings() {
        val column = bodyColumn()
        column.addView(label("APPEARANCE", 13f, true))
        column.addView(label("Choose the desktop color theme.", 12f).apply { setTextColor(muted()) })
        column.addView(button(if (lightMode) "Switch to Dark Theme" else "Switch to Light Theme") {
            lightMode = !lightMode
            getPreferences(MODE_PRIVATE).edit().putBoolean("light_mode", lightMode).apply()
            Toast.makeText(this, "Theme saved. Reopen desktop to refresh all panels.", Toast.LENGTH_LONG).show()
            recreate()
        })
        column.addView(label("ABOUT", 13f, true))
        column.addView(label("APEX Desktop Launcher 1.0\nAndroid home-screen launcher\nPackage: com.apex.launcher", 12f))
        column.addView(label("Storage and terminal are limited to this app's private Workspace unless you add Android file permissions or a document picker.", 11f).apply {
            setTextColor(muted())
        })
        openWindow("Settings & Themes", column, 330, 350)
    }

    private fun openDeveloperWorkspace() {
        val column = bodyColumn()
        column.addView(label("DEVELOPER WORKSPACE", 16f, true))
        column.addView(label("Your project files are stored in the app-private Workspace folder.", 12f).apply {
            setTextColor(muted())
        })
        column.addView(button("Open Code Editor") { openCodeEditor(null) })
        column.addView(button("Open Terminal") { openTerminal() })
        column.addView(button("Browse project files") { openFileManager() })
        column.addView(button("Create Kotlin starter file") {
            val starter = File(workspaceDir, "Main.kt")
            if (!starter.exists()) starter.writeText("fun main() {\n    println(\"Hello from APEX\")\n}\n")
            openCodeEditor(starter)
        })
        openWindow("Developer Workspace", column, 340, 360)
    }

    private fun openAppDrawer() {
        val column = bodyColumn()
        val search = EditText(this).apply {
            hint = "Search installed applications"
            singleLine = true
        }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(list) }

        fun populate(filter: String = "") {
            list.removeAllViews()
            val apps = getLaunchableApps().filter {
                it.loadLabel(packageManager).toString().contains(filter, true)
            }
            apps.forEach { info ->
                val appName = info.loadLabel(packageManager).toString()
                val row = label("▣  $appName", 14f)
                row.setOnClickListener { launchApp(info) }
                list.addView(row)
            }
            if (apps.isEmpty()) list.addView(label("No matching apps.", 12f))
        }

        search.addTextChangedListener(SimpleTextWatcher { populate(it) })
        column.addView(search)
        column.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        populate()
        openWindow("Installed Android Apps", column, 350, 470)
    }

    private fun getLaunchableApps(): List<ResolveInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }
    }

    private fun launchApp(info: ResolveInfo) {
        val intent = packageManager.getLaunchIntentForPackage(info.activityInfo.packageName)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(this, "Cannot open this app: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun refreshInstalledAppsIfReady() {
        // App list is queried when the app drawer opens, so newly installed apps appear automatically.
    }
}

/** Minimal text watcher helper used by the app drawer search field. */
private class SimpleTextWatcher(
    val changed: (String) -> Unit
) : android.text.TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
        changed(s?.toString() ?: "")
    }
    override fun afterTextChanged(s: android.text.Editable?) {}
}
