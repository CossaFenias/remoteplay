package com.cossa.remoteplay

// Bounded association of presentation timestamps with the local enqueue clock.
internal class FrameTimes {
    private val keys=LongArray(32) { Long.MIN_VALUE }
    private val starts=LongArray(32)
    private var cursor=0
    val pending get()=keys.any { it!=Long.MIN_VALUE }
    fun clear() { keys.fill(Long.MIN_VALUE); cursor=0 }
    fun add(pts:Long,now:Long) {
        keys[cursor]=pts
        starts[cursor]=now
        cursor=(cursor+1)%keys.size
    }
    fun remove(pts:Long):Long? {
        val i=keys.indexOf(pts)
        if (i<0 || pts==Long.MIN_VALUE) return null
        keys[i]=Long.MIN_VALUE
        return starts[i]
    }
}

// Compare one stable mode per attachment. The host tries HEVC first.
// Withdrawing one bit requests AVC without changing profile or user rights.
internal class CodecTrial {
    private val samples=IntArray(60)
    private var count=0
    private var mode=-1
    var avc:Int?=null
        private set
    var hevc:Int?=null
        private set
    var excluded=0
        private set

    fun observe(index:Int,ns:Long,mask:Int):Boolean {
        val i=index%6
        if (avc!=null || i==5 || ns<0) return false
        if (mode<0) {
            if (index<6 || mask and (1 shl i)==0) return false
            mode=i
        }
        if (mode!=i || (index>=6)!=(hevc==null)) return false
        if (++count<=15) return false
        samples[count-16]=(ns/1000).coerceAtMost(10_000_000).toInt()
        if (count<75) return false
        samples.sort()
        count=0
        if (index>=6) {
            hevc=samples[56]
            excluded=1 shl index
        } else {
            avc=samples[56]
            if (samples[56]>=checkNotNull(hevc)-1000) excluded=0
        }
        return true
    }
}

internal class DecoderPlan(private val hardware:List<String?>,private val backup:List<String?>) {
    private var trial=-1
    private var failed=0
    private var exhausted=0
    private var allowed=4095
    var contest=CodecTrial()
        private set
    var limited=false
        private set
    fun soft(index:Int)=hardware[index]==null || failed and (1 shl index)!=0
    fun name(index:Int):String?=if(!soft(index)) hardware[index] else if(index%6==5) backup[index] else null
    private fun available():Int {
        var result=0
        for(i in 0..11) if(name(i)!=null) result=result or (1 shl i)
        val valid=result and allowed and exhausted.inv()
        // Never select software HEVC over hardware AVC for the same fallback.
        return if(valid and 32!=0 && soft(11)) valid and (1 shl 11).inv() else valid
    }
    val mask get()=available() and contest.excluded.inv()

    fun reset(next:Int):Boolean {
        if (trial==next) return false
        trial=next
        failed=0
        exhausted=0
        allowed=4095
        limited=false
        contest=CodecTrial()
        return true
    }

    fun reject(index:Int) {
        val bit=1 shl index
        if(soft(index)) exhausted=exhausted or bit else failed=failed or bit
        limited=true
        contest=CodecTrial()
        val mode=index%6
        val peer=if(index>=6) mode else mode+6
        if (mode==1 && available() and (1 shl peer)==0) {
            // Preserve 720p30 and automatic 480p30 only, for either codec.
            allowed=33 or (33 shl 6)
        }
    }
}
