package com.cossa.remoteplay

import android.app.Activity
import android.app.Instrumentation
import android.os.Build
import android.os.Bundle

/** Headless device test. Supply expectedBits to verify the loaded Rust binary. */
class BridgeInstrumentation : Instrumentation() {
    private var expectedBits = 0

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        expectedBits = arguments?.getString("expectedBits")?.toIntOrNull() ?: 0
        start()
    }

    override fun onStart() {
        val report = Bundle()
        report.putInt("api", Build.VERSION.SDK_INT)
        report.putInt("bits", expectedBits)
        try {
            check(expectedBits == 32 || expectedBits == 64)
            check(targetContext.packageName == "com.cossa.remoteplay.dev")
            BridgeChecks.run(expectedBits)
            report.putString("result", "PASS 1000 cycles")
            finish(Activity.RESULT_OK, report)
        } catch (failure: Throwable) {
            report.putString("result", "FAIL " + failure.javaClass.simpleName)
            finish(Activity.RESULT_CANCELED, report)
        }
    }
}
