package com.birthday.tv

import android.app.*
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var config: CelebrationConfig
    private lateinit var media: MediaManager

    private val selectedDate = Calendar.getInstance()

    private lateinit var dateButton: Button
    private lateinit var timeButton: Button
    private lateinit var messageInput: EditText
    private lateinit var statusText: TextView
    private lateinit var permissionText: TextView
    private lateinit var countdownText: TextView

    private val dark = Color.parseColor("#291521")
    private val panel = Color.parseColor("#432438")
    private val burgundy = Color.parseColor("#641F3D")
    private val gold = Color.parseColor("#E9C98B")
    private val ivory = Color.parseColor("#FFF5EA")
    private val rose = Color.parseColor("#D89BAA")

    private val prefs by lazy {
        getSharedPreferences("birthday", MODE_PRIVATE)
    }

    private fun dp(value: Int): Int {

        return (
            value * resources.displayMetrics.density
        ).toInt()
    }

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        config = CelebrationConfig(this)
        media = MediaManager(this, config)

        selectedDate.timeInMillis =
            ScheduleManager.getSelectedTime(this)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(dark)
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(24), dp(16),
                dp(24), dp(16)
            )
        }

        scroll.addView(root)

        setContentView(scroll)

        root.addView(
            label("♡ Birthday Surprise TV", 30f, gold)
        )

        root.addView(
            label("OUR BEAUTIFUL JOURNEY", 15f, rose)
        )

        val wide =
            resources.configuration.screenWidthDp >= 650

        val columns = LinearLayout(this).apply {

            orientation =
                if (wide) LinearLayout.HORIZONTAL
                else LinearLayout.VERTICAL
        }

        root.addView(columns)

        val left = createPanel()
        val right = createPanel()

        val leftParams = if (wide)
            LinearLayout.LayoutParams(0, -2, 1f)
        else LinearLayout.LayoutParams(-1, -2)

        val rightParams = if (wide)
            LinearLayout.LayoutParams(0, -2, 1f)
        else LinearLayout.LayoutParams(-1, -2)

        leftParams.setMargins(
            dp(4), dp(8), dp(4), dp(8)
        )

        rightParams.setMargins(
            dp(4), dp(8), dp(4), dp(8)
        )

        columns.addView(left, leftParams)
        columns.addView(right, rightParams)

        left.addView(
            label("Celebration settings", 23f, gold)
        )

        left.addView(
            label("Birthday message", 15f, rose)
        )

        messageInput = EditText(this).apply {

            setText(
                prefs.getString(
                    "message",
                    "Happy Birthday My Love!"
                )
            )

            setTextColor(ivory)

            textSize = 18f

            setSingleLine(false)

            maxLines = 3

            backgroundTintList =
                ColorStateList.valueOf(gold)

            setPadding(dp(8), dp(8), dp(8), dp(8))
        }

        left.addView(messageInput)

        dateButton = button(left, "Select date") {

            DatePickerDialog(
                this,
                { _, year, month, day ->

                    val hour = selectedDate.get(
                        Calendar.HOUR_OF_DAY
                    )

                    val minute = selectedDate.get(
                        Calendar.MINUTE
                    )

                    selectedDate.clear()

                    selectedDate.set(
                        year, month, day,
                        hour, minute, 0
                    )

                    saveSelection()
                },

                selectedDate.get(Calendar.YEAR),
                selectedDate.get(Calendar.MONTH),
                selectedDate.get(Calendar.DAY_OF_MONTH)

            ).show()
        }

        timeButton = button(left, "Select time") {

            TimePickerDialog(
                this,
                { _, hour, minute ->

                    selectedDate.set(
                        Calendar.HOUR_OF_DAY, hour
                    )

                    selectedDate.set(
                        Calendar.MINUTE, minute
                    )

                    selectedDate.set(
                        Calendar.SECOND, 0
                    )

                    selectedDate.set(
                        Calendar.MILLISECOND, 0
                    )

                    saveSelection()
                },

                selectedDate.get(Calendar.HOUR_OF_DAY),
                selectedDate.get(Calendar.MINUTE),
                false

            ).show()
        }

        countdownText = label("", 16f, rose)

        left.addView(countdownText)

        button(
            left,
            "Activate Surprise",
            primary = true
        ) {

            saveMessage()
            saveSelection()

            ScheduleManager.schedule(
                this,
                selectedDate.timeInMillis,
                config.countdownSeconds
            ).onSuccess {

                toast("Surprise activated successfully")

            }.onFailure {

                toast(it.message ?: "Scheduling failed")
            }

            refreshStatus()
        }

        button(left, "Cancel Scheduled Surprise") {

            ScheduleManager.cancel(this)

            refreshStatus()

            toast("Schedule cancelled")
        }

        right.addView(
            label("Your celebration", 23f, gold)
        )
        val storage = StorageManager(this)
        right.addView(label("Media source: " + storage.getFolderName(), 17f, gold))
        button(right, "Select Pen Drive Folder") {
            saveMessage()
            if (Build.VERSION.SDK_INT >= 30) {
                if (!android.os.Environment.isExternalStorageManager()) {
                    try {
                        startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
                    } catch (_: Exception) {
                        try { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
                        catch (_: Exception) { toast("All files access settings unavailable on this TV") }
                    }
                    toast("Grant All files access, then select the pen drive again")
                } else {
                    val roots = storage.usbVolumes()
                    if (roots.isEmpty()) toast("No mounted removable storage found")
                    else if (roots.size == 1) browseUsb(roots.first())
                    else AlertDialog.Builder(this).setTitle("Select USB drive").setItems(roots.map { it.path }.toTypedArray()) { _, i -> browseUsb(roots[i]) }.show()
                }
            } else {
                try { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION), 501) }
                catch (_: Exception) { toast("Folder picker unavailable") }
            }
        }
        button(right, "Use Built-in Media") {
            saveMessage()
            storage.useBuiltInStorage()
            recreate()
        }
        button(right, "Rescan Media") {
            saveMessage()
            recreate()
        }
        button(right, "Start Remote Monitoring") {
            try {
                startForegroundService(Intent(this, RemoteMonitorService::class.java))
                toast("Remote monitoring requested")
            } catch (e: Exception) {
                toast(e.message ?: "Unable to start monitoring")
            }
        }
        button(right, "Stop Remote Monitoring") {
            stopService(Intent(this, RemoteMonitorService::class.java))
            refreshStatus()
        }

        right.addView(
            label(
                "Photos: ${media.photos.size}",
                17f
            )
        )

        right.addView(
            label(
                "Videos: ${media.videos.size}",
                17f
            )
        )

        right.addView(
            label(
                "Songs: ${media.music.size}",
                17f
            )
        )

        right.addView(
            label(
                "Available quotes: ${config.quoteList().size}",
                17f
            )
        )

        val duration = media.estimatedDuration() / 1000

        right.addView(
            label(
                "Estimated show: " +
                    "${duration / 60}m ${duration % 60}s",
                17f,
                gold
            )
        )

        button(right, "Preview Full Show") {

            saveMessage()

            startActivity(
                Intent(
                    this,
                    SurpriseActivity::class.java
                ).putExtra("previewCountdown", 5)
            )
        }

        button(right, "Quick Test — 30 Seconds") {

            quickTest(30)
        }

        button(right, "Quick Test — 1 Minute") {

            quickTest(60)
        }

        button(right, "Grant Overlay Permission") {

            try {

                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )

            } catch (_: Exception) {

                toast("Open Special App Access in settings")
            }
        }

        button(right, "Grant Alarm Permission") {

            if (Build.VERSION.SDK_INT >= 31) {

                try {

                    startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:$packageName")
                        )
                    )

                } catch (_: Exception) {

                    toast("Check Alarms & reminders")
                }

            } else {

                toast("Alarm permission is available")
            }
        }

        val statusPanel = createPanel()

        root.addView(statusPanel)

        statusPanel.addView(
            label("Schedule diagnostics", 22f, gold)
        )

        permissionText = label("", 16f)

        statusPanel.addView(permissionText)

        statusText = label("", 17f)

        statusPanel.addView(statusText)

        button(statusPanel, "Refresh Status") {
            refreshStatus()
        }

        updateLabels()
        refreshStatus()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 501 || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val storage = StorageManager(this)
        if (storage.saveUsbFolder(uri)) {
            val errors = storage.validateStorage()
            toast(if (errors.isEmpty()) "Pen drive folder selected" else errors.joinToString("\n"))
            recreate()
        } else {
            toast("Unable to retain read access to selected folder")
        }
    }

    private fun browseUsb(folder: java.io.File) {
        val children = folder.listFiles()?.filter { it.isDirectory && it.canRead() }?.sortedBy { it.name } ?: emptyList()
        AlertDialog.Builder(this).setTitle(folder.path)
            .setItems((listOf("Use this folder") + children.map { it.name }).toTypedArray()) { _, index ->
                if (index == 0) {
                    val storage = StorageManager(this)
                    if (storage.saveDirectFolder(folder)) {
                        val errors = storage.validateStorage()
                        toast(if (errors.isEmpty()) "USB folder selected" else errors.joinToString("\n"))
                        recreate()
                    } else toast("Cannot read this folder")
                } else browseUsb(children[index - 1])
            }.setNegativeButton("Cancel", null).show()
    }

    private fun createPanel(): LinearLayout {

        return LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            background = GradientDrawable().apply {

                setColor(panel)

                cornerRadius = dp(14).toFloat()
            }

            setPadding(
                dp(16), dp(12),
                dp(16), dp(12)
            )
        }
    }

    private fun label(
        value: String,
        size: Float,
        color: Int = ivory
    ): TextView {

        return TextView(this).apply {

            text = value
            textSize = size

            setTextColor(color)

            gravity = Gravity.START

            typeface = Typeface.create(
                "sans-serif",
                Typeface.NORMAL
            )

            setPadding(
                dp(4), dp(5),
                dp(4), dp(5)
            )
        }
    }

    private fun button(
        parent: LinearLayout,
        value: String,
        primary: Boolean = false,
        action: () -> Unit
    ): Button {

        fun shape(
            fill: Int,
            stroke: Int,
            width: Int
        ): GradientDrawable {

            return GradientDrawable().apply {

                setColor(fill)

                cornerRadius = dp(9).toFloat()

                setStroke(dp(width), stroke)
            }
        }

        val normalColor =
            if (primary) gold else burgundy

        val drawable = StateListDrawable().apply {

            addState(
                intArrayOf(android.R.attr.state_focused),
                shape(
                    Color.parseColor("#B57D95"),
                    gold,
                    3
                )
            )

            addState(
                intArrayOf(),
                shape(normalColor, rose, 1)
            )
        }

        val b = Button(this).apply {

            text = value

            textSize = 16f

            isAllCaps = false

            isFocusable = true

            setTextColor(
                if (primary) dark else ivory
            )

            background = drawable

            minHeight = dp(48)

            setPadding(
                dp(10), dp(8),
                dp(10), dp(8)
            )

            setOnClickListener { action() }
        }

        val params = LinearLayout.LayoutParams(
            -1, -2
        ).apply {
            setMargins(0, dp(4), 0, dp(4))
        }

        parent.addView(b, params)

        return b
    }

    private fun saveMessage() {

        prefs.edit()
            .putString(
                "message",
                messageInput.text.toString()
                    .ifBlank { "Happy Birthday My Love!" }
            )
            .apply()
    }

    private fun saveSelection() {

        ScheduleManager.saveSelectedTime(
            this,
            selectedDate.timeInMillis
        )

        updateLabels()
    }

    private fun updateLabels() {

        dateButton.text = SimpleDateFormat(
            "dd MMMM yyyy",
            Locale.getDefault()
        ).format(selectedDate.time)

        timeButton.text = SimpleDateFormat(
            "hh:mm a",
            Locale.getDefault()
        ).format(selectedDate.time)

        countdownText.text =
            "Countdown starts:\n" +
                ScheduleManager.formatTime(
                    selectedDate.timeInMillis -
                        config.countdownSeconds * 1000L
                )
    }

    private fun quickTest(seconds: Int) {

        saveMessage()

        ScheduleManager.quickTest(
            this,
            seconds,
            10
        ).onSuccess {

            toast(
                "Test starts in $seconds seconds. " +
                    "Press Home."
            )

        }.onFailure {

            toast(it.message ?: "Test failed")
        }

        refreshStatus()
    }

    private fun refreshStatus() {

        val overlay =
            ScheduleManager.hasOverlayPermission(this)

        val alarm =
            ScheduleManager.hasAlarmPermission(this)

        permissionText.text =
            "Overlay permission: " +
                (if (overlay) "Granted" else "Required") +
                "\nExact alarm permission: " +
                (if (alarm) "Granted" else "Required")

        statusText.text =
            ScheduleManager.getStatus(this) + "\nMedia source: " + StorageManager(this).getFolderName() + "\nMedia warning: " + (prefs.getString("mediaWarning", "").orEmpty().ifBlank { "None" }) + "\nRemote monitoring: " +
                (if (getSharedPreferences("birthday_remote", MODE_PRIVATE).getBoolean("monitor_running", false)) "Running" else "Stopped")
    }

    override fun onResume() {

        super.onResume()

        if (::statusText.isInitialized) {
            refreshStatus()
        }
    }

    private fun toast(value: String) {

        Toast.makeText(
            this,
            value,
            Toast.LENGTH_LONG
        ).show()
    }
}
