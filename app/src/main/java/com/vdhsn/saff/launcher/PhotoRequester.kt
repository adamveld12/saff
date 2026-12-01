package com.vdhsn.saff.launcher

/** Opens the camera or the gallery; a chosen photo comes back as a chat Attach event, a cancel as nothing. */
interface PhotoRequester {
    fun camera()
    fun gallery()
}
