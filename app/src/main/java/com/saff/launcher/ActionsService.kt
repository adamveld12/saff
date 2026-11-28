package com.saff.launcher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent

interface ActionsService {
    /** Starts the Settings screen or panel for [intentAction]; false if nothing handles it. */
    fun open(intentAction: String): Boolean
}

class SystemActionsService(private val context: Context) : ActionsService {
    override fun open(intentAction: String) = try {
        context.startActivity(Intent(intentAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
