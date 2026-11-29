package com.vdhsn.saff.launcher

import android.content.Context

private object NoCatalogService : CatalogService {
    override val available = false
    override fun open() = Unit
}

@Suppress("UNUSED_PARAMETER")
fun catalogService(context: Context): CatalogService = NoCatalogService
