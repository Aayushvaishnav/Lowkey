package io.github.aayushvaishnav.lowkey.ime

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.UserManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LockSnapshot(
    val isUserUnlocked: Boolean,
    val isKeyguardLocked: Boolean,
) {
    /** Credential-encrypted Room & DataStore are only safe to open once the user has unlocked after boot. */
    val isStorageAccessible: Boolean
        get() = isUserUnlocked

    /** History UI, clipboard capture, and learning are disabled whenever locked or before first unlock. */
    val isRestricted: Boolean
        get() = !isUserUnlocked || isKeyguardLocked
}

interface DeviceLockStateProvider {
    val state: StateFlow<LockSnapshot>
    fun refresh()
}

class DeviceLockState(
    private val context: Context,
    private val userUnlockedCheck: () -> Boolean = {
        val um = context.getSystemService(UserManager::class.java)
        um?.isUserUnlocked ?: true
    },
    private val keyguardLockedCheck: () -> Boolean = {
        val km = context.getSystemService(KeyguardManager::class.java)
        km?.isKeyguardLocked ?: false
    },
) : DeviceLockStateProvider {

    private val _state = MutableStateFlow(currentSnapshot())
    override val state: StateFlow<LockSnapshot> = _state.asStateFlow()

    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            refresh()
        }
    }

    private fun currentSnapshot(): LockSnapshot = LockSnapshot(
        isUserUnlocked = runCatching { userUnlockedCheck() }.getOrDefault(false),
        isKeyguardLocked = runCatching { keyguardLockedCheck() }.getOrDefault(true),
    )

    override fun refresh() {
        _state.value = currentSnapshot()
    }

    fun register() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_UNLOCKED)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                context.registerReceiver(receiver, filter)
            }
            registered = true
        }
        refresh()
    }

    fun unregister() {
        if (!registered) return
        runCatching { context.unregisterReceiver(receiver) }
        registered = false
    }
}
