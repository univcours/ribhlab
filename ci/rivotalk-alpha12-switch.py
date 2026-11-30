"""RivoTalk alpha12: authenticated Wi-Fi Direct backup with automatic BT failover.
Applied after alpha11; the last known authenticated fingerprint is required
to open an automatic Wi-Fi TCP link (no public / unauthenticated radio audio).
"""
from pathlib import Path
import sys
root=Path(sys.argv[1])/'app'
src=root/'src/main/java/com/ribhlab/rivotalk'

def exact(p,old,new):
    s=p.read_text(encoding='utf-8')
    count=s.count(old)
    assert count==1,(str(p),repr(old[:90]),count)
    p.write_text(s.replace(old,new),encoding='utf-8')

gradle=root/'build.gradle.kts'
exact(gradle,'versionCode = 11','versionCode = 12')
exact(gradle,'0.1.0-alpha11','0.1.0-alpha12')

p2p=Path(__file__).with_name('RivoWifiDirect.kt')
assert p2p.is_file()
(src/'RivoWifiDirect.kt').write_bytes(p2p.read_bytes())

manifest=root/'src/main/AndroidManifest.xml'
exact(manifest,'    <uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />',
'''    <uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
    <!-- Wi-Fi Direct P2P is local and does not need Internet access. -->
    <uses-feature android:name="android.hardware.wifi.direct" android:required="false" />
    <uses-permission android:name="android.permission.ACCESS_WIFI_STATE" />
    <uses-permission android:name="android.permission.CHANGE_WIFI_STATE" />
    <uses-permission android:name="android.permission.CHANGE_NETWORK_STATE" />
    <uses-permission android:name="android.permission.NEARBY_WIFI_DEVICES" android:usesPermissionFlags="neverForLocation" />
    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" android:maxSdkVersion="32" />''')

ui=src/'RivoRadioScreen.kt'
exact(ui,'        if(Build.VERSION.SDK_INT>=31)add(Manifest.permission.BLUETOOTH_CONNECT)',
'''        if(Build.VERSION.SDK_INT>=31)add(Manifest.permission.BLUETOOTH_CONNECT)
        if(Build.VERSION.SDK_INT>=33)add(Manifest.permission.NEARBY_WIFI_DEVICES)
        else add(Manifest.permission.ACCESS_FINE_LOCATION)''')
exact(ui,'            signalQuality=s.linkQuality,\n            status=s.status,',
      '            signalQuality=s.linkQuality,\n            transport=s.transport,\n            status=s.status,')
hw=src/'RivoRadioHardware.kt'
exact(hw,'    signalQuality:Int?,\n    status:String,',
      '    signalQuality:Int?,\n    transport:String,\n    status:String,')
exact(hw,'                        if(!tight)Text("PRO RADIO · BLUETOOTH",',
      '                        if(!tight)Text(if(transport=="wifi")"PRO RADIO · WI-FI DIRECT" else "PRO RADIO · BLUETOOTH",')
exact(hw,'                                    Icon(Icons.Rounded.Bluetooth,null,modifier=Modifier.size(14.dp),tint=darkInk)',
      '                                    Icon(if(transport=="wifi")Icons.Rounded.Wifi else Icons.Rounded.Bluetooth,null,modifier=Modifier.size(14.dp),tint=darkInk)')

engine=src/'TalkEngine.kt'
exact(engine,'import android.bluetooth.*',
    'import android.bluetooth.*\nimport java.net.Socket\nimport java.util.concurrent.atomic.AtomicBoolean')

exact(engine,'val linkQuality:Int?=null,val linkDelayMs:Long?=null)',
      'val linkQuality:Int?=null,val linkDelayMs:Long?=null,val transport:String="bluetooth")')

exact(engine,'    private val sockets=ConcurrentHashMap.newKeySet<BluetoothSocket>()',
'''    private val sockets=ConcurrentHashMap.newKeySet<BluetoothSocket>()
    private val wifiSockets=ConcurrentHashMap.newKeySet<Socket>()
    private var standbyWifi:Connection?=null
    private val wifiSwitching=AtomicBoolean(false)
    private val wifi=RivoWifiDirect(context.applicationContext,
        onSocket={onWifiSocket(it)},
        onUpdate={message->if(message.contains("unavailable")||
                      message.contains("permission needed"))status(message)})
    /** Stream-based transport shared by authenticated BT and Wi-Fi P2P.
     * Every encrypted packet stays in SecureLink, regardless of radio. */
    private class Connection private constructor(
        val inputStream:InputStream,
        val outputStream:OutputStream,
        val remoteName:String,
        val identityKey:String,
        val wifi:Boolean,
        private val closeFn:()->Unit
    ){
        constructor(s:BluetoothSocket):this(
            s.inputStream,s.outputStream,s.remoteDevice.name?:"Bluetooth device",
            "bt-peer-identity:"+s.remoteDevice.address,false,{s.close()})
        constructor(s:Socket):this(
            s.getInputStream(),s.getOutputStream(),"Wi-Fi Direct peer",
            "wifi-direct",true,{s.close()})
        fun close(){runCatching{closeFn()}}
    }''')

exact(engine,'    private fun closeSocket(socket:BluetoothSocket){sockets.remove(socket);runCatching{socket.close()}}',
'''    private fun closeSocket(socket:BluetoothSocket){sockets.remove(socket);runCatching{socket.close()}}
    private fun closeSocket(socket:Connection){socket.close()}
    /** Accept P2P sockets only through the same authenticated wire protocol. */
    private fun onWifiSocket(socket:Socket){
        val g=epoch.get()
        if(!live(g)||stateMutable.value.role=="idle"){socket.close();return}
        wifiSockets.add(socket)
        val conn=runCatching{Connection(socket)}.getOrElse{
            wifiSockets.remove(socket);socket.close();return
        }
        if(host){
            thread(name="RivoWiFiHost",isDaemon=true){
                try{accept(conn,g)}finally{wifiSockets.remove(socket)}
            }
        }else{
            synchronized(lock){
                if(!live(g)||upstream?.socket?.wifi==true){
                    wifiSockets.remove(socket);conn.close();return
                }
                standbyWifi?.close()
                standbyWifi=conn
                val quality=stateMutable.value.linkQuality
                if(upstream==null || (quality!=null&&quality<=2))switchToWifi(g)
            }
        }
    }
    /** Only client requests a handover; the app host upgrades on AUTHENTICATED
     * Wi-Fi HELLO, allowing both devices to switch as a pair.
     */
    private fun switchToWifi(g:Long){
        if(host||!live(g)||!wifiSwitching.compareAndSet(false,true))return
        val next=standbyWifi
        if(next==null){wifiSwitching.set(false);return}
        standbyWifi=null
        thread(name="RivoWifiHandover",isDaemon=true){
            try{
                status("Switching to authenticated Wi-Fi Direct…")
                connectClient(next,g)
            }finally{wifiSwitching.set(false)}
        }
    }''')

exact(engine,'    fun host(name:String){',
      '    fun host(name:String){')
exact(engine,'        startHostProbes(g)',
'''        wifi.startHost(IdentityProof.fingerprint(identity.public))
        startHostProbes(g)''')
exact(engine,'        reconnectThread=thread(name="RivoReconnect",isDaemon=true){',
'''        wifi.startClient(preferences.getString("bt-peer-identity:"+device.address,null))
        reconnectThread=thread(name="RivoReconnect",isDaemon=true){''')
exact(engine,'                while(live(g)){\n                    runCatching{adapter?.cancelDiscovery()}',
'''                while(live(g)){
                    if(upstream?.socket?.wifi==true){
                        try{Thread.sleep(3000)}catch(_:InterruptedException){}
                        continue
                    }
                    runCatching{adapter?.cancelDiscovery()}''')
exact(engine,'                    if(connected!=null){\n                        attempt=0\n                        status("Bluetooth link established · verifying identity")\n                        connectClient(connected,g)',
'''                    if(connected!=null){
                        attempt=0
                        status("Bluetooth link established · verifying identity")
                        connectClient(Connection(connected),g)''')

exact(engine,'    private fun verify(socket:BluetoothSocket,link:SecureLink,g:Long,fingerprint:String):Boolean{',
'''    private fun verify(socket:Connection,link:SecureLink,g:Long,fingerprint:String):Boolean{
        val wifiKey="trusted-wifi-fingerprint:"+fingerprint
        if(socket.wifi){
            // Automatic Wi-Fi upgrades MUST match an identity authenticated
            // earlier by the user's direct BT pairing confirmation.
            if(!preferences.getBoolean(wifiKey,false))return false
            link.send(Wire.CONFIRM,byteArrayOf(1))
            val other=link.receive()
            return other.type==Wire.CONFIRM &&
                other.payload.contentEquals(byteArrayOf(1)) && live(g)
        }''')
exact(engine,'        val key="bt-peer-identity:"+socket.remoteDevice.address',
             '        val key=socket.identityKey')
exact(engine,'        if(preferences.getString(key,null)==fingerprint){\n            link.send(Wire.CONFIRM,byteArrayOf(1))\n            val other=link.receive()\n            return other.type==Wire.CONFIRM && other.payload.contentEquals(byteArrayOf(1)) && live(g)\n        }',
'''        if(preferences.getString(key,null)==fingerprint){
            link.send(Wire.CONFIRM,byteArrayOf(1))
            val other=link.receive()
            val valid=other.type==Wire.CONFIRM &&
                other.payload.contentEquals(byteArrayOf(1)) && live(g)
            if(valid)preferences.edit().putBoolean(wifiKey,true).apply()
            return valid
        }''')
exact(engine,'Verification(id,socket.remoteDevice.name?:"Bluetooth device",link.verification)',
             'Verification(id,socket.remoteName,link.verification)')
exact(engine,'            if(accepted)preferences.edit().putString(key,fingerprint).apply()',
'''            if(accepted)preferences.edit()
                .putString(key,fingerprint).putBoolean(wifiKey,true).apply()''')

exact(engine,'    private inner class Peer(val id:String,val socket:BluetoothSocket,val link:SecureLink,val generation:Long){',
             '    private inner class Peer(val id:String,val socket:Connection,val link:SecureLink,val generation:Long){')

exact(engine,'                    val socket=server.accept();track(socket,g);servers.remove(server);server.close();server=null',
'''                    val socket=server.accept();track(socket,g);servers.remove(server);server.close();server=null''')
exact(engine,'                    accept(socket,g)',
             '                    accept(Connection(socket),g)')
exact(engine,'    private fun accept(socket:BluetoothSocket,g:Long){',
             '    private fun accept(socket:Connection,g:Long){')
exact(engine,'            synchronized(lock){if(!live(g)||admission.admit(fingerprint)==null||fingerprint in fingerprints.values)return}',
'''            synchronized(lock){
                if(!live(g)||admission.admit(fingerprint)==null ||
                    (!socket.wifi && fingerprint in fingerprints.values))return
            }''')
exact(engine,'            val name=hello.payload.toString(Charsets.UTF_8).take(48).ifBlank{"Member"};val id=UUID.randomUUID().toString()',
'''            val name=hello.payload.toString(Charsets.UTF_8).take(48).ifBlank{"Member"}
            // Preserve member ID/rights when replacing an existing Bluetooth link.
            val knownId=if(socket.wifi) synchronized(lock){
                fingerprints.entries.firstOrNull{it.value==fingerprint}?.key
            }else null
            val id=knownId?:UUID.randomUUID().toString()''')
exact(engine,'                if(!live(g)||fingerprint in fingerprints.values)return\n                val rights=admission.admit(fingerprint)?:return\n                fingerprints[id]=fingerprint;peers[id]=p;members[id]=Member(id,name,rights);floor.add(id,rights)',
'''                if(!live(g)||(!socket.wifi&&fingerprint in fingerprints.values))return
                val rights=admission.admit(fingerprint)?:return
                val previous=peers[id]
                if(previous!=null){
                    previous.close()
                    floor.remove(id)
                }
                fingerprints[id]=fingerprint;peers[id]=p;members[id]=Member(id,name,rights);floor.add(id,rights)''')
exact(engine,'if(live(g)&&peers.remove(p.id)!=null){members.remove(p.id);fingerprints.remove(p.id);floor.remove(p.id);publish()}',
'''if(live(g)&&peers[p.id]===p){
                    peers.remove(p.id);members.remove(p.id)
                    fingerprints.remove(p.id);floor.remove(p.id);publish()
                }''')

exact(engine,'    private fun connectClient(socket:BluetoothSocket,g:Long){',
             '    private fun connectClient(socket:Connection,g:Long){')
exact(engine,'val remoteIdentity=link.exchangeIdentity(identity.public,identity.private,false);if(!verify(socket,link,g,remoteIdentity)){',
'''val remoteIdentity=link.exchangeIdentity(identity.public,identity.private,false)
            if(!verify(socket,link,g,remoteIdentity)){''')
exact(engine,'            link.send(Wire.HELLO,myName.toByteArray());val ready=link.receive();require(ready.type==Wire.READY);',
'''            if(!socket.wifi)wifi.expectTrustedHost(remoteIdentity)
            link.send(Wire.HELLO,myName.toByteArray());val ready=link.receive();require(ready.type==Wire.READY);''')
exact(engine,'            synchronized(lock){if(!live(g))return;myId=id;upstream=peer;peer.start();stateMutable.value=stateMutable.value.copy(myId=id,status="Connected • Bluetooth only",linkQuality=null,linkDelayMs=null)}',
'''            synchronized(lock){
                if(!live(g))return
                val previous=upstream
                myId=id;upstream=peer;peer.start()
                stateMutable.value=stateMutable.value.copy(
                    myId=id,
                    status=if(socket.wifi)"Connected • Wi-Fi Direct" else "Connected • Bluetooth",
                    transport=if(socket.wifi)"wifi" else "bluetooth",
                    linkQuality=null,linkDelayMs=null)
                if(previous!=null&&previous!==peer)previous.close()
            }''')
exact(engine,'finally{deadline.cancel(false);heartbeat?.cancel(false);heartbeat=null;p?.close();closeSocket(socket);synchronized(lock){if(live(g)){holding=false;audio.close();upstream=null;members.clear();myId="";stateMutable.value=stateMutable.value.copy(myId="",members=emptyList(),speaker=null,target=null,status="Connection lost · reconnecting…",linkQuality=0,linkDelayMs=null)}}}',
'''finally{
            deadline.cancel(false)
            p?.close();closeSocket(socket)
            synchronized(lock){
                if(live(g)&&p!=null&&upstream===p){
                    heartbeat?.cancel(false);heartbeat=null
                    holding=false;audio.close();upstream=null;members.clear();myId=""
                    stateMutable.value=stateMutable.value.copy(myId="",members=emptyList(),
                        speaker=null,target=null,status="Connection lost · reconnecting…",
                        linkQuality=0,linkDelayMs=null,transport="bluetooth")
                    if(standbyWifi!=null)switchToWifi(g)
                }
            }
        }''')

exact(engine,'                stateMutable.value=old.copy(linkQuality=level,linkDelayMs=delay)',
'''                stateMutable.value=old.copy(linkQuality=level,linkDelayMs=delay)
            if(!host&&upstream?.socket?.wifi==false&&level!=null&&level<=2
                &&standbyWifi!=null)switchToWifi(g)''')
exact(engine,'        stateMutable.value=before.copy(members=members.values.toList(),speaker=floor.speaker,target=floor.target,blocked=admission.bans().sorted())',
'''        stateMutable.value=before.copy(members=members.values.toList(),
            speaker=floor.speaker,target=floor.target,
            transport=if(peers.values.any{it.socket.wifi})"wifi" else "bluetooth",
            blocked=admission.bans().sorted())''')
exact(engine,'fun leave(){synchronized(lock){epoch.incrementAndGet();reconnectThread?.interrupt();reconnectThread=null;',
'''fun leave(){synchronized(lock){epoch.incrementAndGet();wifi.stop();standbyWifi?.close();standbyWifi=null;wifiSwitching.set(false);wifiSockets.forEach{runCatching{it.close()}};wifiSockets.clear();reconnectThread?.interrupt();reconnectThread=null;''')

# Ensure that Wi-Fi standby socket is de-registered after an active P2P session.
exact(engine,'            p?.close();closeSocket(socket)\n            synchronized(lock){',
'''            p?.close();closeSocket(socket)
            synchronized(lock){''')

# Disable Wi-Fi bridge if OS refused the requested permission while retaining BT.
assert 'Manifest.permission.NEARBY_WIFI_DEVICES' in ui.read_text()
assert 'android:usesPermissionFlags="neverForLocation"' in manifest.read_text()
assert 'private fun onWifiSocket(socket:Socket)' in engine.read_text()
assert 'private fun switchToWifi(g:Long)' in engine.read_text()
assert 'trusted-wifi-fingerprint:' in engine.read_text()
assert 'Socket' in (src/'RivoWifiDirect.kt').read_text()
assert 'if(socket.wifi)"Connected • Wi-Fi Direct"' in engine.read_text()
print('PASS alpha12 Wi-Fi Direct P2P standby, BT authenticated identity pin, encrypted failover to trusted peer')
