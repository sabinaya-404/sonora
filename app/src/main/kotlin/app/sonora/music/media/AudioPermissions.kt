package app.sonora.music.media

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

object AudioPermissions {
    const val READ_MEDIA_AUDIO = "android.permission.READ_MEDIA_AUDIO"
    const val READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"
    const val POST_NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS"

    fun requiredAudioPermissions(sdkInt: Int = Build.VERSION.SDK_INT): Array<String> =
        if (sdkInt >= 33) {
            arrayOf(READ_MEDIA_AUDIO)
        } else {
            arrayOf(READ_EXTERNAL_STORAGE)
        }

    fun requiredNotificationPermissions(sdkInt: Int = Build.VERSION.SDK_INT): Array<String> =
        if (sdkInt >= 33) {
            arrayOf(POST_NOTIFICATIONS)
        } else {
            emptyArray()
        }

    fun hasAudioPermission(context: Context, sdkInt: Int = Build.VERSION.SDK_INT): Boolean {
        val permission = if (sdkInt >= 33) READ_MEDIA_AUDIO else READ_EXTERNAL_STORAGE
        return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    }
}