package com.cossa.remoteplay

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class DiagnosticTest {
    @Test fun controlledCalibration() {
        val sample=(11L shl 40) or (16000L shl 16) or 13L
        val ok=summarize(listOf(sample,sample,sample))
        val hw=Hardware(3,128,true,true)
        assertEquals(Trial(12,16000,0,10),ok)
        assertEquals(1,ok.recommendation(hw,9))
        assertEquals(0,ok.recommendation(hw,21))
        assertEquals(50,summarize(listOf(0L,sample)).loss)
        assertNull(summarize(listOf(0L)).rtt)
        assertNull(ok.recommendation(Hardware(0),9))
        assertNull(Lab(hw,ok).estimate)
        assertEquals(27,Lab(hw,ok,Timing(9,2)).estimate)
    }

    @Test fun privateExportAndThirtyDays() {
        val context=RuntimeEnvironment.getApplication()
        val s=Ui(pin="991234",machines=listOf("personal-name 192.0.2.55"),layout=Layout(name="private-layout"))
        for (json in listOf(false,true)) {
            val report=s.diagnosticReport(json)
            for (secret in listOf("991234","192.0.2.55","personal-name","private-layout")) assertFalse(report.contains(secret))
            if(json) assertFalse(org.json.JSONObject(report).getBoolean("debug"))
        }
        context.noBackupFilesDir.resolve("diagnostics.db").delete()
        assertEquals(1,keepReports(context,10,s.diagnosticReport(true)))
        assertEquals(1,keepReports(context,2592000009L))
        assertEquals(0,keepReports(context,2592000010L))
    }
}
