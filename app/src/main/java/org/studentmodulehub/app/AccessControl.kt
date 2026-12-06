package org.studentmodulehub.app

import android.app.Activity
import android.content.Context
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.AdError
import kotlinx.coroutines.delay

private const val TEST_BANNER_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
private const val TEST_REWARDED_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
private const val TRIAL_TOTAL_MS = 10L * 60L * 1000L
private const val TRIAL_GRACE_TRIGGER_MS = 7L * 60L * 1000L
private const val GRACE_PERIOD_MS = 3L * 60L * 1000L
private const val REWARDED_ACCESS_MS = 2L * 60L * 60L * 1000L

data class AccessStatus(
    val allowed: Boolean = true,
    val remainingMs: Long = TRIAL_TOTAL_MS,
    val phase: String = "trial"
)

/**
 * Local access timer. The first seven trial minutes and every two-hour unlock
 * use wall-clock time. The final three-minute grace period only runs while
 * the app is in the foreground. This is a convenience gate, not tamper-proof
 * licensing: a device clock change can affect local timestamps.
 */
class AccessController(private val prefs: android.content.SharedPreferences) {
    var status by mutableStateOf(AccessStatus())
        private set

    private var graceForegroundStartedAt = 0L
    private var graceStartedWithMs = 0L

    fun startIfNeeded(now: Long = System.currentTimeMillis()) {
        if (prefs.getLong("ad_access_trial_started_at", 0L) == 0L) {
            prefs.edit().putLong("ad_access_trial_started_at", now).apply()
        }
    }

    fun onForeground(now: Long = System.currentTimeMillis()) {
        startIfNeeded(now)
        val unlockUntil = prefs.getLong("ad_access_unlock_until", 0L)
        if (unlockUntil > now) {
            graceForegroundStartedAt = 0L
            graceStartedWithMs = 0L
            status = AccessStatus(true, unlockUntil - now, "unlocked")
            return
        }
        if (unlockUntil > 0L) beginGraceIfNeeded()
        else if (now - prefs.getLong("ad_access_trial_started_at", now) >= TRIAL_GRACE_TRIGGER_MS) beginGraceIfNeeded()

        if (prefs.contains("ad_access_grace_remaining")) {
            graceStartedWithMs = prefs.getLong("ad_access_grace_remaining", GRACE_PERIOD_MS)
            graceForegroundStartedAt = now
            refresh(now)
        } else {
            val elapsed = (now - prefs.getLong("ad_access_trial_started_at", now)).coerceAtLeast(0L)
            status = AccessStatus(true, (TRIAL_TOTAL_MS - elapsed).coerceAtLeast(0L), "trial")
        }
    }

    fun onBackground(now: Long = System.currentTimeMillis()) {
        if (graceForegroundStartedAt > 0L && prefs.contains("ad_access_grace_remaining")) {
            val remaining = (graceStartedWithMs -
                (now - graceForegroundStartedAt).coerceAtLeast(0L)).coerceAtLeast(0L)
            prefs.edit().putLong("ad_access_grace_remaining", remaining).apply()
            graceForegroundStartedAt = 0L
            graceStartedWithMs = remaining
            status = AccessStatus(remaining > 0L, remaining, if (remaining > 0L) "grace" else "locked")
        }
    }

    fun tick(now: Long = System.currentTimeMillis()) {
        val unlockUntil = prefs.getLong("ad_access_unlock_until", 0L)
        if (unlockUntil > now) {
            status = AccessStatus(true, unlockUntil - now, "unlocked")
            return
        }
        if (unlockUntil > 0L) beginGraceIfNeeded()
        else if (!prefs.contains("ad_access_grace_remaining") &&
            now - prefs.getLong("ad_access_trial_started_at", now) >= TRIAL_GRACE_TRIGGER_MS
        ) beginGraceIfNeeded()

        if (prefs.contains("ad_access_grace_remaining")) {
            if (graceForegroundStartedAt == 0L) {
                graceStartedWithMs = prefs.getLong("ad_access_grace_remaining", GRACE_PERIOD_MS)
                graceForegroundStartedAt = now
            }
            refresh(now)
        } else {
            val elapsed = (now - prefs.getLong("ad_access_trial_started_at", now)).coerceAtLeast(0L)
            status = AccessStatus(true, (TRIAL_TOTAL_MS - elapsed).coerceAtLeast(0L), "trial")
        }
    }

    fun grantReward(now: Long = System.currentTimeMillis()) {
        prefs.edit()
            .putLong("ad_access_unlock_until", now + REWARDED_ACCESS_MS)
            .remove("ad_access_grace_remaining")
            .apply()
        graceForegroundStartedAt = 0L
        graceStartedWithMs = 0L
        status = AccessStatus(true, REWARDED_ACCESS_MS, "unlocked")
    }

    private fun beginGraceIfNeeded() {
        if (!prefs.contains("ad_access_grace_remaining")) {
            prefs.edit().putLong("ad_access_grace_remaining", GRACE_PERIOD_MS).apply()
        }
    }

    private fun refresh(now: Long) {
        val remaining = (graceStartedWithMs -
            (now - graceForegroundStartedAt).coerceAtLeast(0L)).coerceAtLeast(0L)
        status = AccessStatus(remaining > 0L, remaining, if (remaining > 0L) "grace" else "locked")
    }
}

@Composable
fun AccessLifecycle(controller: AccessController, enabled: Boolean) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, controller, enabled) {
        if (!enabled) return@DisposableEffect onDispose { }
        controller.startIfNeeded()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> controller.onForeground()
                Lifecycle.Event.ON_STOP -> controller.onBackground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) controller.onForeground()
        onDispose {
            controller.onBackground()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    LaunchedEffect(controller, enabled, lifecycleOwner) {
        if (enabled) {
            while (true) {
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) controller.tick()
                delay(1000L)
            }
        }
    }
}

@Composable
fun HomeBannerAd() {
    val context = LocalContext.current
    AndroidView(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        factory = {
            AdView(it).apply {
                adUnitId = TEST_BANNER_UNIT_ID
                setAdSize(AdSize.BANNER)
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                loadAd(AdRequest.Builder().build())
            }
        }
    )
}

@Composable
fun AccessLockScreen(
    controller: AccessController,
    onUnlocked: () -> Unit,
    locked: Boolean = true,
    remainingMs: Long = 0L
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var rewardedAd by remember { mutableStateOf<RewardedAd?>(null) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Connect to the internet to load a rewarded advert.") }
    var rewardGranted by remember { mutableStateOf(false) }

    fun loadRewardedAd() {
        if (loading || rewardedAd != null) return
        if (activity == null) {
            message = "The advert cannot be opened from this screen."
            return
        }
        loading = true
        message = "Loading advert…"
        RewardedAd.load(
            context,
            TEST_REWARDED_UNIT_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    loading = false
                    message = "Advert ready. Watch it to unlock two hours of access."
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewardedAd = null
                    loading = false
                    message = "No advert is available right now. Check your connection and try again."
                }
            }
        )
    }

    LaunchedEffect(Unit) { loadRewardedAd() }

    val panelModifier = if (locked) {
        Modifier.fillMaxSize().background(Color(0xFF0B1220)).padding(24.dp)
    } else {
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)
    }
    Box(
        panelModifier,
        contentAlignment = if (locked) Alignment.Center else Alignment.TopCenter
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF17243A))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    if (locked) "Study access paused" else "Your 3-minute access reminder",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    if (locked) "Your free access period has ended. Watch one rewarded advert to unlock the entire app for 2 hours."
                    else "You have ${formatAccessTime(remainingMs)} left. Watch a rewarded advert before this grace period ends to unlock the entire app for 2 hours.",
                    color = Color(0xFFD8E1EF),
                    style = MaterialTheme.typography.bodyMedium
                )
                if (loading) CircularProgressIndicator(color = Color(0xFFE0B65A))
                Button(
                    onClick = {
                        val ad = rewardedAd
                        if (ad == null) {
                            loadRewardedAd()
                        } else if (activity != null) {
                            rewardedAd = null
                            rewardGranted = false
                            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                                override fun onAdDismissedFullScreenContent() {
                                    if (!rewardGranted) {
                                        message = "The advert ended without a completed reward. No access was added."
                                        loadRewardedAd()
                                    }
                                }
                                override fun onAdFailedToShowFullScreenContent(error: AdError) {
                                    message = "The advert could not be displayed. Please try again."
                                    loadRewardedAd()
                                }
                            }
                            ad.show(activity) {
                                if (!rewardGranted) {
                                    rewardGranted = true
                                    controller.grantReward()
                                    onUnlocked()
                                }
                            }
                        }
                    },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE0B65A), contentColor = Color(0xFF0B1220))
                ) {
                    Text(if (rewardedAd == null) "Load / watch advert" else "Watch advert — unlock 2 hours")
                }
                Text(message, color = Color(0xFFD8E1EF), style = MaterialTheme.typography.bodySmall)
                Text(
                    if (locked) "The final 3-minute grace period pauses while the app is closed. An internet connection is required to load the advert."
                    else "The countdown pauses when you close the app. An internet connection is required to load the advert.",
                    color = Color(0xFF9EACC0),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
\nprivate fun formatAccessTime(milliseconds: Long): String {\n    val totalSeconds = (milliseconds.coerceAtLeast(0L) + 999L) / 1000L\n    val minutes = totalSeconds / 60L\n    val seconds = totalSeconds % 60L\n    return String.format(java.util.Locale.ROOT, "%d:%02d", minutes, seconds)\n}\n