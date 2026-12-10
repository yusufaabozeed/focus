package com.example.focuslock

import android.app.AlertDialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

class FocusLockActivity : AppCompatActivity() {

    private lateinit var prefs: FocusPrefs
    private lateinit var tvTimer: TextView
    private lateinit var tvSubject: TextView
    private lateinit var progressSession: ProgressBar
    private val handler = Handler(Looper.getMainLooper())
    private var totalDurationMillis = 1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setupLockFlags()
        setContentView(R.layout.activity_focus_lock)

        prefs = FocusPrefs(this)
        tvTimer = findViewById(R.id.tvLockCountdown)
        tvSubject = findViewById(R.id.tvLockSubject)
        progressSession = findViewById(R.id.progressLockSession)
        val btnEmergency: Button = findViewById(R.id.btnEmergencyUnlock)

        tvSubject.text = prefs.sessionSubject
        val remaining = (prefs.sessionEndMillis - System.currentTimeMillis()).coerceAtLeast(1000L)
        totalDurationMillis = remaining

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                Toast.makeText(this@FocusLockActivity, "ركز في مذاكرتك! الموبايل مقفول", Toast.LENGTH_SHORT).show()
            }
        })

        btnEmergency.setOnClickListener {
            showEmergencyChallengeDialog()
        }

        startTick()
    }

    private fun startTick() {
        handler.post(object : Runnable {
            override fun run() {
                if (!prefs.isSessionActive) {
                    finish()
                    return
                }
                val rem = prefs.sessionEndMillis - System.currentTimeMillis()
                if (rem <= 0L) {
                    tvTimer.text = "00:00"
                    progressSession.progress = 100
                    finish()
                    return
                }
                val totalSec = (rem / 1000L).toInt()
                val min = totalSec / 60
                val sec = totalSec % 60
                tvTimer.text = String.format("%02d:%02d", min, sec)
                val elapsedPct = (((totalDurationMillis - rem).toDouble() / totalDurationMillis) * 100).toInt().coerceIn(0, 100)
                progressSession.progress = elapsedPct
                handler.postDelayed(this, 500)
            }
        })
    }

    private fun showEmergencyChallengeDialog() {
        if (!prefs.strictMode) {
            stopService(Intent(this, FocusService::class.java).apply { action = FocusService.ACTION_STOP })
            finish()
            return
        }
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val code = (1..12).map { chars.random() }.joinToString("")
        val input = EditText(this).apply {
            hint = "اكتب الكود ده حرفياً للفتح"
        }

        AlertDialog.Builder(this)
            .setTitle("فتح طوارئ (الوضع الصارم)")
            .setMessage("عشان تخرج بدري، اكتب الكود ده بدون نسخ:\n\n$code")
            .setView(input)
            .setPositiveButton("تأكيد") { _, _ ->
                if (input.text.toString().trim().uppercase() == code) {
                    stopService(Intent(this, FocusService::class.java).apply { action = FocusService.ACTION_STOP })
                    finish()
                } else {
                    Toast.makeText(this, "الكود غلط! كمل مذاكرة", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("رجوع للمذاكرة", null)
            .show()
    }

    private fun setupLockFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
