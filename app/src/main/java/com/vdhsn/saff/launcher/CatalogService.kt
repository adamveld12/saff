package com.vdhsn.saff.launcher

/** The debug-only component catalog; [catalogService] is the real one in debug builds and an unavailable one elsewhere. */
interface CatalogService {
    val available: Boolean
    fun open()
}
