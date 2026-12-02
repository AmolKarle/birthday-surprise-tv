package com.birthday.tv

import android.app.Activity
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private val selectedDate = Calendar.getInstance()
    private lateinit var statusText: TextView
    private lateinit var dateButton: Button
    private lateinit var timeButton: Button
    private lateinit var messageInput: EditText

    private val prefs by lazy {
        getSharedPreferences("birthday", MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        selectedDate.add(Calendar.MINUTE, 2)

        val scroll = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 24, 48, 24)
            setBackgroundColor(Color.parseColor("#151B29"))
        }

        scroll.addView(layout)
        setContentView(scroll)

        val title = TextView(this).apply {
            text = "Birthday Surprise TV"
            textSize = 30f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        layout.addView(title)

        dateButton = addButton(layout, "Select Date") {
            DatePickerDialog(
                this,
                { _, year, month, day ->
                    selectedDate.set(Calendar.YEAR, year)
                    selectedDate.set(Calendar.MONTH, month)
                    selectedDate.set(Calendar.DAY_OF_MONTH, day)
                    updateLabels()
                },
                selectedDate.get(Calendar.YEAR),
                selectedDate.get(Calendar.MONTH),
                selectedDate.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        timeButton = addButton(layout, "Select Time") {
            TimePickerDialog(
                this,
                { _, hour, minute ->
                    selectedDate.set(Calendar.HOUR_OF_DAY, hour)
                    selectedDate.set(Calendar.MINUTE, minute)
                    selectedDate.set(Calendar.SECOND, 0)
                    selectedDate.set(Calendar.MILLISECOND, 0)
                    updateLabels()
                },
                selectedDate.get(Calendar.HOUR_OF_DAY),
                selectedDate.get(Calendar.MINUTE),
                false
            ).show()
        }

        messageInput = EditText(this).apply {
            setText(
                prefs.getString(
                    "message",
                    "Happy Birthday My Love!"
                )
            )
            setTextColor(Color.WHITE)
            textSize = 20f
            setSingleLine(true)
        }

        layout.addView(
            messageInput,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addButton(layout, "Save & Activate") {
            scheduleSurprise(selectedDate.timeInMillis)
        }

        addButton(layout, "Quick Test - 30 Seconds") {
            scheduleSurprise(
                System.currentTimeMillis() + 30000
            )
        }

        addButton(layout, "Quick Test - 1 Minute") {
            scheduleSurprise(
                System.currentTimeMillis() + 60000
            )
        }

        addButton(layout, "Quick Test - 5 Minutes") {
            scheduleSurprise(
                System.currentTimeMillis() + 300000
            )
        }

        addButton(layout, "Preview Birthday Screen") {
            saveMessage()
            startActivity(
                Intent(this, SurpriseActivity::class.java)
            )
        }

        addButton(layout, "Grant Overlay Permission") {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            } catch (e: Exception) {
                showToast("Open special app access in TV settings")
            }
        }

        addButton(layout, "Grant Alarm Permission") {
            requestAlarmPermission()
        }

        addButton(layout, "Cancel Scheduled Surprise") {
            val manager = getSystemService(
                ALARM_SERVICE
            ) as AlarmManager

            manager.cancel(getAlarmIntent())
            prefs.edit().remove("scheduledTime").apply()
            refreshStatus()
            showToast("Schedule cancelled")
        }

        statusText = TextView(this).apply {
            textSize = 18f
            setTextColor(Color.parseColor("#9BE7A0"))
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 16)
        }

        layout.addView(statusText)

        updateLabels()
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::statusText.isInitialized) {
            refreshStatus()
        }
    }

    private fun addButton(
        layout: LinearLayout,
        label: String,
        action: () -> Unit
    ): Button {
        val button = Button(this).apply {
            text = label
            textSize = 18f
            isFocusable = true
            isAllCaps = false
            setOnClickListener { action() }
        }

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

        params.setMargins(0, 6, 0, 6)
        layout.addView(button, params)

        return button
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
    }

    private fun saveMessage() {
        prefs.edit()
            .putString(
                "message",
                messageInput.text.toString()
            )
            .apply()
    }

    private fun getAlarmIntent(): PendingIntent {
        val intent = Intent(
            this,
            AlarmReceiver::class.java
        )

        return PendingIntent.getBroadcast(
            this,
            100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun requestAlarmPermission() {
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:$packageName")
                    )
                )
            } catch (e: Exception) {
                showToast("Check Alarms & reminders in TV settings")
            }
        } else {
            showToast("Alarm permission is available")
        }
    }

    private fun scheduleSurprise(triggerTime: Long) {

        if (triggerTime <= System.currentTimeMillis()) {
            showToast("Please select a future time")
            return
        }

        val manager = getSystemService(
            ALARM_SERVICE
        ) as AlarmManager

        if (Build.VERSION.SDK_INT >= 31 &&
            !manager.canScheduleExactAlarms()
        ) {
            requestAlarmPermission()
            showToast("Grant permission and schedule again")
            return
        }

        if (!Settings.canDrawOverlays(this)) {
            showToast("Grant overlay permission before scheduling")
            return
        }

        saveMessage()

        try {
            manager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerTime,
                getAlarmIntent()
            )

            prefs.edit()
                .putLong("scheduledTime", triggerTime)
                .apply()

            refreshStatus()

            showToast("Surprise activated. Press Home to test.")

        } catch (e: SecurityException) {
            showToast("Unable to schedule. Check permissions.")
        }
    }

    private fun refreshStatus() {

        val scheduledTime = prefs.getLong(
            "scheduledTime",
            0L
        )

        statusText.text =
            if (scheduledTime > System.currentTimeMillis()) {

                val formatted = SimpleDateFormat(
                    "dd MMM yyyy, hh:mm:ss a",
                    Locale.getDefault()
                ).format(Date(scheduledTime))

                "Status: Scheduled for $formatted"

            } else {
                "Status: No upcoming surprise"
            }
    }

    private fun showToast(message: String) {
        Toast.makeText(
            this,
            message,
            Toast.LENGTH_LONG
        ).show()
    }
}
