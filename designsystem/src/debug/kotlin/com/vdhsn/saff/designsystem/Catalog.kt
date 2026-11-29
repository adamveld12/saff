package com.vdhsn.saff.designsystem

import android.content.Context
import android.content.Intent
import com.airbnb.android.showkase.models.Showkase
import com.airbnb.android.showkase.annotation.ShowkaseRoot
import com.airbnb.android.showkase.annotation.ShowkaseRootModule

/** Root of the component catalog; debug builds only, so release builds carry no Showkase. */
@ShowkaseRoot
class SaffronShowkaseRoot : ShowkaseRootModule

/** The Showkase browser, listing every @ShowkaseComposable in this module. */
fun catalogIntent(context: Context): Intent = Showkase.getBrowserIntent(context)
