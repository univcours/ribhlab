"""RivoTalk alpha11: real link-health estimate from encrypted RFCOMM PING/PONG.
Unlike an RSSI receiver it does not require Bluetooth discovery, which would
interfere with live Classic Bluetooth audio. Null means not measured yet.
"""
from pathlib import Path
import sys
root=Path(sys.argv[1])/'app'
src=root/'src/main/java/com/ribhlab/rivotalk'
def exact(f,old,new):
    s=f.read_text(encoding='utf-8')
    assert s.count(old)==1,(str(f),repr(old[:100]),s.count(old))
    f.write_text(s.replace(old,new),encoding='utf-8')
gradle=root/'build.gradle.kts'
exact(gradle,'versionCode = 10','versionCode = 11')
exact(gradle,'0.1.0-alpha10','0.1.0-alpha11')
engine=src/'TalkEngine.kt'
exact(engine,'val blocked:List<String> = emptyList(),val audit:List<AuditEntry> = emptyList())',
 'val blocked:List<String> = emptyList(),val audit:List<AuditEntry> = emptyList(),val linkQuality:Int?=null,val linkDelayMs:Long?=null)')
exact(engine,'    private var heartbeat:ScheduledFuture<*>?=null',
 '    private var heartbeat:ScheduledFuture<*>?=null\n    private var hostHeartbeat:ScheduledFuture<*>?=null')
exact(engine,'        val lastPong=AtomicLong(SystemClock.elapsedRealtime())',
 '''        val lastPong=AtomicLong(SystemClock.elapsedRealtime())
        @Volatile var rttMs:Long?=null''')
exact(engine,'        for(slot in 0..3)thread(name="RivoSlot-$slot",isDaemon=true){',
 '        startHostProbes(g)\n        for(slot in 0..3)thread(name="RivoSlot-$slot",isDaemon=true){')
exact(engine,'    private fun startHeartbeat(peer:Peer,g:Long){',
 '''    /** No CLASSIC RSSI is exposed for an existing Android RFCOMM socket.
     * Estimate LINK QUALITY from smoothed RTT + missing heartbeat replies.
     * Do not start Bluetooth discovery while a radio conversation is active.
     */
    private fun pingStamp():ByteArray=
        java.nio.ByteBuffer.allocate(8).putLong(SystemClock.elapsedRealtime()).array()
    private fun recordPong(peer:Peer,payload:ByteArray,g:Long){
        val now=SystemClock.elapsedRealtime()
        peer.lastPong.set(now)
        if(payload.size==8){
            val sent=java.nio.ByteBuffer.wrap(payload).long
            val rtt=now-sent
            if(rtt in 0L..60_000L){
                val old=peer.rttMs
                peer.rttMs=if(old==null)rtt else (old*3+rtt)/4
            }
        }
        refreshLinkQuality(g)
    }
    private fun refreshLinkQuality(g:Long){
        if(!live(g))return
        synchronized(lock){
            if(!live(g))return
            val links=if(host)peers.values.filter{!it.closed}.toList()
                      else listOfNotNull(upstream?.takeUnless{it.closed})
            val now=SystemClock.elapsedRealtime()
            val grades=links.map{p->
                val age=now-p.lastPong.get()
                when{
                    age>32_000L->0
                    age>18_000L->1
                    p.rttMs==null->-1
                    p.rttMs!!<90L->4
                    p.rttMs!!<200L->3
                    p.rttMs!!<450L->2
                    else->1
                }
            }
            val level=if(grades.any{it<0})null else grades.minOrNull()
            val delay=links.mapNotNull{it.rttMs}.maxOrNull()
            val old=stateMutable.value
            if(old.linkQuality!=level||old.linkDelayMs!=delay)
                stateMutable.value=old.copy(linkQuality=level,linkDelayMs=delay)
        }
    }
    /** Every host participant gets independent quality monitoring. */
    private fun startHostProbes(g:Long){
        hostHeartbeat?.cancel(false)
        hostHeartbeat=scheduler.scheduleAtFixedRate({
            if(live(g)){
                val list=synchronized(lock){peers.values.toList()}
                val now=SystemClock.elapsedRealtime()
                list.forEach{p->
                    if(!p.closed){
                        if(now-p.lastPong.get()>38_000L)p.close()
                        else p.send(Wire.PING,pingStamp())
                    }
                }
                refreshLinkQuality(g)
            }
        },5,6,TimeUnit.SECONDS)
    }
    private fun startHeartbeat(peer:Peer,g:Long){''')
exact(engine,'                    peer.send(Wire.PING)',
             '                    peer.send(Wire.PING,pingStamp())')
exact(engine,'        },12,12,TimeUnit.SECONDS)',
             '        },5,6,TimeUnit.SECONDS)')
exact(engine,'        Wire.PING->peers[id]?.send(Wire.PONG,f.payload.take(16).toByteArray())',
 '''        Wire.PING->peers[id]?.send(Wire.PONG,f.payload.take(16).toByteArray())
        Wire.PONG->peers[id]?.let{recordPong(it,f.payload,epoch.get())}''')
exact(engine,'        Wire.PONG->upstream?.lastPong?.set(SystemClock.elapsedRealtime())',
 '''        Wire.PING->upstream?.send(Wire.PONG,f.payload.take(16).toByteArray())
        Wire.PONG->upstream?.let{recordPong(it,f.payload,epoch.get())}''')
exact(engine,'stateMutable.value=stateMutable.value.copy(myId=id,status="Connected • Bluetooth only")',
 'stateMutable.value=stateMutable.value.copy(myId=id,status="Connected • Bluetooth only",linkQuality=null,linkDelayMs=null)')
exact(engine,'status="Connection lost · reconnecting…")',
 'status="Connection lost · reconnecting…",linkQuality=0,linkDelayMs=null)')
exact(engine,'heartbeat?.cancel(false);heartbeat=null;previousSpeaker=null;',
 'heartbeat?.cancel(false);heartbeat=null;hostHeartbeat?.cancel(false);hostHeartbeat=null;previousSpeaker=null;')

ui=src/'RivoRadioScreen.kt'
exact(ui,'            active=active,\n            status=s.status,',
 '            active=active,\n            signalQuality=s.linkQuality,\n            status=s.status,')
hw=src/'RivoRadioHardware.kt'
exact(hw,'    active:Boolean,\n    status:String,',
 '    active:Boolean,\n    signalQuality:Int?,\n    status:String,')
exact(hw,'                                    else speakerName?:status,',
 '''                                    else if(active && speakerName==null && signalQuality!=null && signalQuality<=1)
                                        stringResource(R.string.link_weak_warning)
                                    else speakerName?:status,''')
exact(hw,'                                    Text("▂▄▆",color=darkInk,fontSize=11.sp)',
 '                                    LinkMeter11(signalQuality,active)')
with hw.open('a',encoding='utf-8') as f:
    f.write('''
/** Responsive to real encrypted ping replies; NOT a physical RSSI meter. */
@Composable
private fun LinkMeter11(level:Int?,active:Boolean){
    val ink=when{
        !active||level==null->Color(0xFF8EA39B)
        level<=1->Color(0xFFB5432D)
        level==2->Color(0xFF9C6C18)
        else->Color(0xFF20372C)
    }
    Row(verticalAlignment=Alignment.Bottom,
        horizontalArrangement=Arrangement.spacedBy(2.dp)){
        Text(
            when{
                !active->"OFF"
                level==null->"…"
                level<=1->"WEAK"
                else->"LINK"
            },
            fontSize=8.sp,color=ink,fontWeight=FontWeight.Bold
        )
        repeat(4){i->
            Box(Modifier.width(3.dp).height((5+i*3).dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if(active && level!=null && level>i)ink else Color(0xFF8EA39B)))
        }
    }
}
''')
for lang,msg in [
('values','Weak Bluetooth link · move closer'),
('values-fr','Liaison Bluetooth faible · rapprochez-vous'),
('values-ar','اتصال البلوتوث ضعيف · اقترب من الهاتف')
]:
    f=root/'src/main/res'/lang/'strings.xml'
    exact(f,'</resources>','<string name="link_weak_warning">'+msg+'</string></resources>')
for token in ['val linkQuality:Int?=null','recordPong(it,f.payload','startHostProbes(g)','linkQuality=0,linkDelayMs=null','hostHeartbeat?.cancel(false)']:
    assert token in engine.read_text(),token
assert 'LinkMeter11(signalQuality,active)' in hw.read_text()
print('PASS alpha11: measured ping latency + stale replies, host and client health, 4-bar low-link warning; no false RSSI')
