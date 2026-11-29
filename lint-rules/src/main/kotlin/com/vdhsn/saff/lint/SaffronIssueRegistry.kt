package com.vdhsn.saff.lint

import com.android.tools.lint.client.api.IssueRegistry
import com.android.tools.lint.client.api.Vendor
import com.android.tools.lint.detector.api.CURRENT_API

class SaffronIssueRegistry : IssueRegistry() {
    override val issues = DesignSystemDetector.ALL
    override val api = CURRENT_API
    override val vendor = Vendor(vendorName = "Saffron")
}
