package com.luxxcas.notilab.notification

/** Implemented by Application so the platform service never depends on :app. */
interface NotificationProcessorProvider {
    val notificationProcessor: NotificationProcessor
}
