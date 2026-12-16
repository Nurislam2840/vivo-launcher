package com.nurislam.vivolauncher

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class LauncherNotificationListener : NotificationListenerService() {

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        refreshNotifications()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshNotifications()
    }

    private fun refreshNotifications() {
        val list = try {
            activeNotifications?.toList()?.sortedByDescending { it.postTime } ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
        _notifications.value = list
    }

    fun clearAll() {
        try {
            activeNotifications?.forEach { cancelNotification(it.key) }
        } catch (_: Exception) {
        }
        refreshNotifications()
    }

    fun dismissKey(key: String) {
        try {
            cancelNotification(key)
        } catch (_: Exception) {
        }
        refreshNotifications()
    }

    companion object {
        @Volatile
        var instance: LauncherNotificationListener? = null

        private val _notifications = MutableStateFlow<List<StatusBarNotification>>(emptyList())
        val notifications: StateFlow<List<StatusBarNotification>> = _notifications

        fun clearAllNotifications() {
            instance?.clearAll()
            _notifications.value = emptyList()
        }
    }
}