package com.vdhsn.saff.launcher

import android.service.notification.NotificationListenerService

/** Does nothing itself: having access to it lets saff read the media sessions, for the track playing. */
class SaffNotificationListener : NotificationListenerService()
