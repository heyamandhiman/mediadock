package com.mediadock.app

import android.service.notification.NotificationListenerService

// The system requires an enabled listener component for access to active media sessions.
// No notification callbacks, notification contents or notification history are used.
class MediaAccessService : NotificationListenerService()
