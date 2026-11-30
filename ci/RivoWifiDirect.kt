package com.ribhlab.rivotalk

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.net.wifi.p2p.nsd.WifiP2pDnsSdServiceInfo
import android.net.wifi.p2p.nsd.WifiP2pDnsSdServiceRequest
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * RivoTalk Wi-Fi Direct transport discovery.
 *
 * The host advertises the ECDSA identity fingerprint via an app-specific DNS-SD
 * service. A guest may only auto-connect to the *exact* fingerprint authenticated
 * earlier using Bluetooth + the user-approved verification code.
 *
 * This class discovers and connects the devices. TalkEngine alone authenticates
 * and upgrades audio/data links. It never sends audio over unauthenticated TCP.
 *
 * This is Wi-Fi P2P (no router or internet), not an internet relay.
 */
@SuppressLint("MissingPermission")
internal class RivoWifiDirect(
    private val context:Context,
    private val onSocket:(Socket)->Unit,
    private val onUpdate:(String)->Unit
) {
    companion object { const val PORT=29491 }
    private val manager=context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel:WifiP2pManager.Channel?=null
    private val enabled=AtomicBoolean(false)
    private val connectingP2p=AtomicBoolean(false)
    private val connectingTcp=AtomicBoolean(false)
    @Volatile private var serviceFingerprint:String?=null
    @Volatile private var expectedFingerprint:String?=null
    @Volatile private var isHost=false
    @Volatile private var activeInfo:WifiP2pInfo?=null
    @Volatile private var listener:ServerSocket?=null
    @Volatile private var receiverRegistered=false
    @Volatile private var lastRequest=0L
    private var advertisedService:WifiP2pDnsSdServiceInfo?=null
    private var serviceRequest:WifiP2pDnsSdServiceRequest?=null

    private fun havePermission():Boolean {
        val needed=if(Build.VERSION.SDK_INT>=33) Manifest.permission.NEARBY_WIFI_DEVICES
                   else Manifest.permission.ACCESS_FINE_LOCATION
        return ContextCompat.checkSelfPermission(context,needed)==PackageManager.PERMISSION_GRANTED
    }
    private fun report(value:String){onUpdate(value)}
    private val receiver=object:BroadcastReceiver(){
        override fun onReceive(c:Context?,intent:Intent?){
            if(!enabled.get())return
            when(intent?.action){
                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION->refreshInfo()
                WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION->{
                    if(intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE,0)!=
                        WifiP2pManager.WIFI_P2P_STATE_ENABLED)report("Wi-Fi Direct disabled")
                    else {refreshInfo();startDiscoveryIfGuest()}
                }
            }
        }
    }
    fun startHost(fingerprint:String){
        startInternal(true,fingerprint,null)
    }
    fun startClient(expected:String?){
        startInternal(false,null,expected)
    }
    fun expectTrustedHost(fingerprint:String){
        expectedFingerprint=fingerprint
        if(enabled.get()&&!isHost)startDiscoveryIfGuest()
    }
    private fun startInternal(host:Boolean,own:String?,expected:String?){
        stop()
        isHost=host;serviceFingerprint=own;expectedFingerprint=expected
        if(manager==null){report("Wi-Fi Direct unsupported");return}
        if(!havePermission()){report("Wi-Fi Direct permission needed");return}
        val ch=runCatching{manager.initialize(context,context.mainLooper,null)}.getOrNull()
            ?:run{report("Wi-Fi Direct unavailable");return}
        channel=ch
        enabled.set(true)
        val filter=IntentFilter().apply{
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
        }
        try{
            if(Build.VERSION.SDK_INT>=33)
                context.registerReceiver(receiver,filter,Context.RECEIVER_EXPORTED)
            else @Suppress("DEPRECATION") context.registerReceiver(receiver,filter)
            receiverRegistered=true
        }catch(_:Exception){stop();report("Wi-Fi Direct receiver unavailable");return}
        if(host){
            val fp=own?:return
            val service=WifiP2pDnsSdServiceInfo.newInstance(
                "RivoTalk","_rivotalk._tcp",
                mapOf("fp" to fp,"proto" to "2"))
            advertisedService=service
            runCatching{
                manager.addLocalService(ch,service,object:WifiP2pManager.ActionListener{
                    override fun onSuccess(){report("Wi-Fi Direct standby")}
                    override fun onFailure(reason:Int){report("Wi-Fi service unavailable: $reason")}
                })
            }
        }else{
            manager.setDnsSdResponseListeners(
                ch,
                WifiP2pManager.DnsSdServiceResponseListener { _,_,_ -> },
                WifiP2pManager.DnsSdTxtRecordListener { domain,record,device ->
                    val fp=expectedFingerprint
                    if(enabled.get()&&fp!=null&&
                        domain.lowercase().contains("_rivotalk")&&record["fp"]==fp)
                        connectOnlyVerifiedP2p(device)
                }
            )
            startDiscoveryIfGuest()
        }
        refreshInfo()
    }
    private fun startDiscoveryIfGuest(){
        val m=manager?:return
        val ch=channel?:return
        if(!enabled.get()||isHost||expectedFingerprint==null||!havePermission())return
        if(activeInfo?.groupFormed==true)return
        val req=serviceRequest?:WifiP2pDnsSdServiceRequest.newInstance().also{
            serviceRequest=it
            runCatching{m.addServiceRequest(ch,it,object:WifiP2pManager.ActionListener{
                override fun onSuccess(){discoverNow()}
                override fun onFailure(reason:Int){report("Wi-Fi discovery unavailable: $reason")}
            })}
        }
        if(req===serviceRequest)discoverNow()
    }
    private fun discoverNow(){
        val m=manager?:return
        val ch=channel?:return
        if(!enabled.get()||isHost||!havePermission())return
        runCatching{m.discoverServices(ch,object:WifiP2pManager.ActionListener{
            override fun onSuccess(){report("Searching trusted Wi-Fi Direct peer")}
            override fun onFailure(reason:Int){report("Wi-Fi discovery code $reason")}
        })}
    }
    private fun connectOnlyVerifiedP2p(device:WifiP2pDevice){
        val m=manager?:return
        val ch=channel?:return
        if(!enabled.get()||!havePermission()||activeInfo?.groupFormed==true)return
        val now=SystemClock.elapsedRealtime()
        if(now-lastRequest<25_000L||!connectingP2p.compareAndSet(false,true))return
        lastRequest=now
        val config=WifiP2pConfig().apply{
            deviceAddress=device.deviceAddress
            groupOwnerIntent=0
        }
        runCatching{m.connect(ch,config,object:WifiP2pManager.ActionListener{
            override fun onSuccess(){
                connectingP2p.set(false)
                report("Wi-Fi Direct pairing requested")
            }
            override fun onFailure(reason:Int){
                connectingP2p.set(false)
                report("Wi-Fi Direct connect code $reason")
            }
        })}.onFailure{connectingP2p.set(false);report("Wi-Fi Direct connect unavailable")}
    }
    private fun refreshInfo(){
        val m=manager?:return
        val ch=channel?:return
        if(!enabled.get()||!havePermission())return
        runCatching{m.requestConnectionInfo(ch){info->
            if(!enabled.get())return@requestConnectionInfo
            activeInfo=info
            if(info.groupFormed){
                report("Wi-Fi Direct link ready")
                if(info.isGroupOwner)startTcpListener()
                else startTcpConnector(info)
            }
        }}
    }
    private fun startTcpListener(){
        if(listener!=null)return
        thread(name="RivoP2pListener",isDaemon=true){
            var server:ServerSocket?=null
            try{
                server=ServerSocket(PORT).apply{reuseAddress=true}
                listener=server
                while(enabled.get()){
                    val socket=server.accept()
                    if(!enabled.get()){socket.close();break}
                    socket.tcpNoDelay=true
                    onSocket(socket)
                }
            }catch(_:Exception){if(enabled.get())report("Wi-Fi Direct listener stopped")}
            finally{
                runCatching{server?.close()}
                if(listener===server)listener=null
            }
        }
    }
    private fun startTcpConnector(info:WifiP2pInfo){
        if(!connectingTcp.compareAndSet(false,true))return
        thread(name="RivoP2pConnect",isDaemon=true){
            try{
                repeat(8){
                    if(!enabled.get()||activeInfo?.groupFormed!=true)return@thread
                    val socket=Socket()
                    try{
                        socket.connect(java.net.InetSocketAddress(info.groupOwnerAddress,PORT),3500)
                        socket.tcpNoDelay=true
                        if(!enabled.get()){socket.close();return@thread}
                        onSocket(socket)
                        return@thread
                    }catch(_:Exception){runCatching{socket.close()}}
                    try{Thread.sleep(1800)}catch(_:InterruptedException){return@thread}
                }
                if(enabled.get())report("Wi-Fi Direct TCP connection unavailable")
            }finally{connectingTcp.set(false)}
        }
    }
    fun stop(){
        enabled.set(false)
        runCatching{listener?.close()};listener=null
        if(receiverRegistered){runCatching{context.unregisterReceiver(receiver)};receiverRegistered=false}
        val m=manager;val ch=channel
        if(m!=null&&ch!=null){
            advertisedService?.let{service->runCatching{
                m.removeLocalService(ch,service,object:WifiP2pManager.ActionListener{
                    override fun onSuccess(){}
                    override fun onFailure(reason:Int){}
                })
            }}
            serviceRequest?.let{req->runCatching{
                m.removeServiceRequest(ch,req,object:WifiP2pManager.ActionListener{
                    override fun onSuccess(){}
                    override fun onFailure(reason:Int){}
                })
            }}
        }
        channel=null;advertisedService=null;serviceRequest=null;activeInfo=null
        connectingP2p.set(false);connectingTcp.set(false)
        expectedFingerprint=null;serviceFingerprint=null
    }
}
