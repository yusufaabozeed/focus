package com.example.focuslock

import android.Manifest
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.materialswitch.MaterialSwitch

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: FocusPrefs
    private lateinit var tvStats: TextView
    private lateinit var tvDurationLabel: TextView
    private lateinit var btnOverlayPerm: Button
    private lateinit var btnUsagePerm: Button
    private lateinit var btnDndPerm: Button
    private var selectedMinutes = 45

    private val notifPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = FocusPrefs(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (prefs.isSessionActive && prefs.sessionEndMillis > System.currentTimeMillis()) {
            startActivity(Intent(this, FocusLockActivity::class.java))
        }

        tvStats = findViewById(R.id.tvFocusStats)
        tvDurationLabel = findViewById(R.id.tvDurationLabel)
        btnOverlayPerm = findViewById(R.id.btnPermOverlay)
        btnUsagePerm = findViewById(R.id.btnPermUsage)
        btnDndPerm = findViewById(R.id.btnPermDnd)

        val etSubject: EditText = findViewById(R.id.etStudySubject)
        etSubject.setText(prefs.sessionSubject)

        val seekDuration: SeekBar = findViewById(R.id.seekDuration)
        seekDuration.progress = selectedMinutes
        updateDurationLabel()
        seekDuration.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                selectedMinutes = progress.coerceAtLeast(5)
                updateDurationLabel()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        findViewById<Button>(R.id.btnPreset25).setOnClickListener { selectedMinutes = 25; seekDuration.progress = 25; updateDurationLabel() }
        findViewById<Button>(R.id.btnPreset45).setOnClickListener { selectedMinutes = 45; seekDuration.progress = 45; updateDurationLabel() }
        findViewById<Button>(R.id.btnPreset60).setOnClickListener { selectedMinutes = 60; seekDuration.progress = 60; updateDurationLabel() }
        findViewById<Button>(R.id.btnPreset90).setOnClickListener { selectedMinutes = 90; seekDuration.progress = 90; updateDurationLabel() }

        val swStrict: MaterialSwitch = findViewById(R.id.swStrictMode)
        val swDnd: MaterialSwitch = findViewById(R.id.swDndMode)
        val swNoise: MaterialSwitch = findViewById(R.id.swBrownNoise)

        swStrict.isChecked = prefs.strictMode
        swDnd.isChecked = prefs.enableDnd
        swNoise.isChecked = prefs.enableBrownNoise

        btnOverlayPerm.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        }
        btnUsagePerm.setOnClickListener {
            if (!hasUsageStatsPermission()) {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
        }
        btnDndPerm.setOnClickListener {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (!nm.isNotificationPolicyAccessGranted) {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }
        }

        findViewById<Button>(R.id.btnStartFocus).setOnClickListener {
            if (!Settings.canDrawOverlays(this) || !hasUsageStatsPermission()) {
                Toast.makeText(this, "فعّل صلاحية الظهور فوق التطبيقات والوصول للاستخدام الأول!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            prefs.sessionSubject = etSubject.text.toString().trim().ifEmpty { "جلسة مذاكرة" }
            prefs.strictMode = swStrict.isChecked
            prefs.enableDnd = swDnd.isChecked
            prefs.enableBrownNoise = swNoise.isChecked
            prefs.isSessionActive = true
            prefs.sessionEndMillis = System.currentTimeMillis() + selectedMinutes * 60_000L

            val svc = Intent(this, FocusService::class.java).apply {
                action = FocusService.ACTION_START
                putExtra(FocusService.EXTRA_MINUTES, selectedMinutes)
            }
            ContextCompat.startForegroundService(this, svc)
        }
    }

    override fun onResume() {
        super.onResume()
        tvStats.text = "مذاكرة اليوم: ${prefs.todayFocusedMinutes} دقيقة • إجمالي الجلسات: ${prefs.totalSessionsCompleted}"
        btnOverlayPerm.text = if (Settings.canDrawOverlays(this)) "1. الظهور فوق التطبيقات ✓" else "1. تفعيل الظهور فوق التطبيقات"
        btnUsagePerm.text = if (hasUsageStatsPermission()) "2. مراقبة التطبيقات ✓" else "2. تفعيل مراقبة التطبيقات"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        btnDndPerm.text = if (nm.isNotificationPolicyAccessGranted) "3. وضع عدم الإزعاج ✓" else "3. تفعيل وضع عدم الإزعاج"
    }

    private fun updateDurationLabel() {
        tvDurationLabel.text = "مدة قفل الموبايل: $selectedMinutes دقيقة"
    }

    private fun hasUsageStatsPermission(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }
}
