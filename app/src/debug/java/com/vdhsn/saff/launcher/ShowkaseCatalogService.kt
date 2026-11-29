package com.vdhsn.saff.launcher

import android.content.Context
import android.content.Intent
import com.vdhsn.saff.designsystem.catalogIntent

private class ShowkaseCatalogService(private val context: Context) : CatalogService {
    override val available = true
    override fun open() = context.startActivity(catalogIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun catalogService(context: Context): CatalogService = ShowkaseCatalogService(context)
