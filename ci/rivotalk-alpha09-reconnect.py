"""RivoTalk alpha09: resilient Bluetooth link without changing the encrypted protocol.

Apply after alpha08. Explicit identity confirmation is still mandatory on first
contact or whenever the remote identity changes. A known Bluetooth-address and
cryptographic identity pair can subsequently reconnect without new dialogs.
"""
from pathlib import Path
import sys

root=Path(sys.argv[1])/'app'
src=root/'src/main/java/com/ribhlab/rivotalk'
gradle=root/'build.gradle.kts'

def exact(path,old,new):
    text=path.read_text(encoding='utf-8')
    count=text.count(old)
    assert count==1,(str(path),repr(old[:100]),count)
    path.write_text(text.replace(old,new),encoding='utf-8')

exact(gradle,'versionCode = 8','versionCode = 9')
exact(gradle,'0.1.0-alpha08','0.1.0-alpha09')

engine=src/'TalkEngine.kt'
s=engine.read_text(encoding='utf-8')
assert 'private var previousSpeaker:String?=null' in s
assert 'private fun verify(socket:BluetoothSocket,link:SecureLink,g:Long):Boolean{' in s
assert 'Wire.PING->peers[id]?.send(Wire.PONG' in s

s=s.replace('import android.content.Context\n','import android.content.Context\nimport android.os.SystemClock\n',1)
s=s.replace('    private var holding=false;private var floorTimeout:',
'''    @Volatile private var reconnectThread:Thread?=null
    private var heartbeat:ScheduledFuture<*>?=null
    private var holding=false;private var floorTimeout:''',1)

start=s.index('    fun join(name:String,device:BluetoothDevice){')
end=s.index('    private fun verify(socket:BluetoothSocket,link:SecureLink,g:Long):Boolean{',start)
s=s[:start]+'''    /** Keep the selected paired device, and retry as it returns within range.
     * An explicit Leave stops retries immediately via the session epoch.
     */
    fun join(name:String,device:BluetoothDevice){
        leave()
        val g=epoch.get()
        synchronized(lock){
            myName=name.trim().take(48)
            stateMutable.value=SessionUi("client","Connecting to paired Bluetooth device…")
        }
        reconnectThread=thread(name="RivoReconnect",isDaemon=true){
            var attempt=0
            try{
                while(live(g)){
                    runCatching{adapter?.cancelDiscovery()}
                    var connected:BluetoothSocket?=null
                    for(slot in 0..3){
                        if(!live(g))break
                        var socket:BluetoothSocket?=null
                        try{
                            socket=device.createRfcommSocketToServiceRecord(uuid(slot))
                            track(socket,g)
                            val candidate=socket
                            val deadline=scheduler.schedule({runCatching{candidate.close()}},12,TimeUnit.SECONDS)
                            try{socket.connect()}finally{deadline.cancel(false)}
                            if(!live(g)){closeSocket(socket);break}
                            connected=socket
                            break
                        }catch(_:Exception){socket?.let{closeSocket(it)}}
                    }
                    if(!live(g))break
                    if(connected!=null){
                        attempt=0
                        status("Bluetooth link established · verifying identity")
                        connectClient(connected,g)
                    }
                    if(!live(g))break
                    attempt++
                    val delayMs=(4000L*attempt.coerceAtMost(5)).coerceAtMost(20000L)
                    status("Bluetooth out of range · retry in "+(delayMs/1000)+"s")
                    try{Thread.sleep(delayMs)}catch(_:InterruptedException){}
                }
            }finally{
                if(reconnectThread===Thread.currentThread())reconnectThread=null
            }
        }
    }
''' + s[end:]

start=s.index('    private fun verify(socket:BluetoothSocket,link:SecureLink,g:Long):Boolean{')
end=s.index('    fun confirm(id:String,yes:Boolean){',start)
s=s[:start]+'''    /** The original SAS is shown on first contact or whenever the long-term
     * signing identity changes. Only a mutually confirmed identity is pinned.
     * Never trust a display name, plain MAC address, or unverified key alone.
     */
    private fun verify(socket:BluetoothSocket,link:SecureLink,g:Long,fingerprint:String):Boolean{
        val key="bt-peer-identity:"+socket.remoteDevice.address
        if(preferences.getString(key,null)==fingerprint){
            link.send(Wire.CONFIRM,byteArrayOf(1))
            val other=link.receive()
            return other.type==Wire.CONFIRM && other.payload.contentEquals(byteArrayOf(1)) && live(g)
        }
        val id=UUID.randomUUID().toString()
        val answer=CompletableFuture<Boolean>()
        synchronized(lock){
            if(!live(g))return false
            pending[id]=answer
            stateMutable.value=stateMutable.value.copy(
                pending=stateMutable.value.pending+
                    Verification(id,socket.remoteDevice.name?:"Bluetooth device",link.verification))
        }
        try{
            val ok=answer.get(90,TimeUnit.SECONDS)
            link.send(Wire.CONFIRM,byteArrayOf(if(ok)1 else 0))
            val other=link.receive()
            val accepted=ok && other.type==Wire.CONFIRM &&
                other.payload.contentEquals(byteArrayOf(1)) && live(g)
            if(accepted)preferences.edit().putString(key,fingerprint).apply()
            return accepted
        }finally{
            synchronized(lock){
                pending.remove(id)
                stateMutable.value=stateMutable.value.copy(
                    pending=stateMutable.value.pending.filterNot{it.id==id})
            }
        }
    }
''' + s[end:]

old='''            val fingerprint=link.exchangeIdentity(identity.public,identity.private,true)
            synchronized(lock){if(!live(g)||admission.admit(fingerprint)==null||fingerprint in fingerprints.values)return}
            if(!verify(socket,link,g))return'''
new='''            val fingerprint=link.exchangeIdentity(identity.public,identity.private,true)
            synchronized(lock){if(!live(g)||admission.admit(fingerprint)==null||fingerprint in fingerprints.values)return}
            if(!verify(socket,link,g,fingerprint))return'''
assert s.count(old)==1
s=s.replace(old,new)
old='''val link=SecureLink.handshake(socket.inputStream,socket.outputStream,false);link.exchangeIdentity(identity.public,identity.private,false);if(!verify(socket,link,g)){'''
new='''val link=SecureLink.handshake(socket.inputStream,socket.outputStream,false);val remoteIdentity=link.exchangeIdentity(identity.public,identity.private,false);if(!verify(socket,link,g,remoteIdentity)){'''
assert s.count(old)==1
s=s.replace(old,new)

old='''        val queue=ArrayBlockingQueue<Queued>(96)'''
assert s.count(old)==1
s=s.replace(old,'''        val lastPong=AtomicLong(SystemClock.elapsedRealtime())
        val queue=ArrayBlockingQueue<Queued>(96)''',1)

old='''    private fun connectClient(socket:BluetoothSocket,g:Long){'''
assert s.count(old)==1
s=s.replace(old,'''    /** Heartbeats reveal silent RFCOMM stalls so a disconnected client can retry. */
    private fun startHeartbeat(peer:Peer,g:Long){
        heartbeat?.cancel(false)
        peer.lastPong.set(SystemClock.elapsedRealtime())
        heartbeat=scheduler.scheduleAtFixedRate({
            if(live(g) && !peer.closed){
                if(SystemClock.elapsedRealtime()-peer.lastPong.get()>38_000L){
                    peer.close()
                }else{
                    peer.send(Wire.PING)
                }
            }
        },12,12,TimeUnit.SECONDS)
    }
    private fun connectClient(socket:BluetoothSocket,g:Long){''',1)

old='''            synchronized(lock){if(!live(g))return;myId=id;upstream=peer;peer.start();stateMutable.value=stateMutable.value.copy(myId=id,status="Connected • Bluetooth only")}'''
assert s.count(old)==1
s=s.replace(old,old+'''
            startHeartbeat(peer,g)''',1)

old='''        Wire.KICK->{status("Removed by host");upstream?.close()}'''
assert s.count(old)==1
s=s.replace(old,'''        Wire.PONG->upstream?.lastPong?.set(SystemClock.elapsedRealtime())
        Wire.KICK->{status("Removed by host");upstream?.close()}''',1)

old='''finally{deadline.cancel(false);p?.close();closeSocket(socket);synchronized(lock){if(live(g)){holding=false;audio.close();upstream=null;members.clear();myId="";stateMutable.value=stateMutable.value.copy(myId="",members=emptyList(),speaker=null,target=null)}}}'''
assert s.count(old)==1
s=s.replace(old,'''finally{deadline.cancel(false);heartbeat?.cancel(false);heartbeat=null;p?.close();closeSocket(socket);synchronized(lock){if(live(g)){holding=false;audio.close();upstream=null;members.clear();myId="";stateMutable.value=stateMutable.value.copy(myId="",members=emptyList(),speaker=null,target=null,status="Connection lost · reconnecting…")}}}''',1)

old='''fun leave(){synchronized(lock){epoch.incrementAndGet();previousSpeaker=null;'''
assert s.count(old)==1
s=s.replace(old,'''fun leave(){synchronized(lock){epoch.incrementAndGet();reconnectThread?.interrupt();reconnectThread=null;heartbeat?.cancel(false);heartbeat=null;previousSpeaker=null;''',1)
engine.write_text(s,encoding='utf-8')

assert s.count('fun join(name:String,device:BluetoothDevice)')==1
assert s.count('private fun verify(socket:BluetoothSocket,link:SecureLink,g:Long,fingerprint:String)')==1
assert 'status("Connection lost · reconnecting…")' in s
assert 'lastPong.get()>38_000L' in s
assert 'peer.send(Wire.PING)' in s
assert 'Wire.PONG->upstream?.lastPong' in s
assert 'preferences.edit().putString(key,fingerprint).apply()' in s
print('PASS alpha09: version 9; encrypted identity pinning; automatic Bluetooth reconnect; heartbeat and cancellation')
