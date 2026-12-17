// Transaction flow adapted from LinYu BleShowerController (https://github.com/yehu-imei/linyu),
// Copyright 2026 LinYu Contributors, MIT License; see third_party/linyu/LICENSE.
package edu.fjjxu.hub

import android.content.Context
import edu.fjjxu.hub.ble.BleConnectResult
import edu.fjjxu.hub.ble.BleController
import edu.fjjxu.hub.ble.DeviceQueryState
import edu.fjjxu.hub.qizhi.BleSignBuilder
import edu.fjjxu.hub.qizhi.KlcxkjCrypto
import edu.fjjxu.hub.qizhi.MacFormat
import kotlinx.coroutines.delay

/** Adapted transaction flow from LinYu BleShowerController; no raw valve command bypasses this class. */
object QizhiBleController {
    data class BleSession(val mac:String,val ledgerMac:String,val deviceId:String,val sn:String,val projectId:String,val accountId:String,val protocol:String,val random:String,val consumeDate:String,val orderNo:String)
    sealed interface OpenResult { data class Opened(val session:BleSession):OpenResult;data class Failed(val message:String):OpenResult;data class Unconfirmed(val message:String):OpenResult;data object NotBleDevice:OpenResult }
    sealed interface CloseResult { data class Closed(val result:QizhiClient.ApiResult?):CloseResult;data class Pending(val message:String):CloseResult;data class Failed(val message:String):CloseResult }
    private val active=java.util.concurrent.ConcurrentHashMap<String,BleController>()

    suspend fun open(context:Context,account:QizhiClient.Session,device:QizhiClient.FullDevice,radioMac:String):OpenResult{
        val ledgerMac=device.mac
        val connectMac=MacFormat.connectAddressFor(ledgerMac)
        val ble=BleController(context.applicationContext)
        when(val c=ble.connect(connectMac)){
            BleConnectResult.Ready->Unit
            BleConnectResult.NoService->{ble.disconnect();return OpenResult.NotBleDevice}
            is BleConnectResult.Failed->{ble.disconnect();return OpenResult.Failed(c.reason)}
        }
        val state=ble.query()?:run{ble.disconnect();return OpenResult.Failed("未能读取设备状态")}
        // Only explicit idle is safe for a fresh BLE opening. Unknown and recovery states are not guessed.
        if(state.state!=0){ble.disconnect();return OpenResult.Failed("设备状态为 ${state.state}，需要先按 LinYu 遗留订单流程恢复；本次未开阀")}
        val signature=BleSignBuilder.signRateOrder(account.loginCode,account.telephone,device.id,"0",state.randomNumber)
            ?:run{ble.disconnect();return OpenResult.Failed("费率签名失败")}
        val rateCall=runCatching{QizhiClient.bleRate(account,device.id,ledgerMac,BleSignBuilder.macType(state.devType,state.a1),device.bigTypeId.toString(),device.smallTypeId.toString(),state.protocolType,state.randomNumber,"0",signature)}.getOrNull()
        if(rateCall==null){ble.disconnect();return OpenResult.Failed("网络异常，未向设备写入费率包")}
        val (api,rate)=rateCall
        if(!api.ok||rate==null||rate.downData.isBlank()){ble.disconnect();return OpenResult.Failed(api.message.ifBlank{"服务端没有返回蓝牙费率包"})}
        val bytes=edu.fjjxu.hub.ble.BleFrame.fromHex(rate.downData)?:run{ble.disconnect();return OpenResult.Failed("费率包格式无效，未写入设备")}
        val opened=ble.writeRate(bytes)
        if(!opened){ble.disconnect();return OpenResult.Unconfirmed("费率命令已发送但设备未确认，结果未知；请检查设备，勿重复操作")}
        val session=BleSession(connectMac,ledgerMac,device.id,device.sn,device.projectId,account.accountId,state.protocolType,state.randomNumber,rate.consumeDate,rate.orderNo)
        runCatching{QizhiStore.saveBleSession(context,account,session.toJson(),System.currentTimeMillis())}
        active[session.sn]=ble
        return OpenResult.Opened(session)
    }

    suspend fun close(context:Context,account:QizhiClient.Session,session:BleSession):CloseResult{
        val ble=active[session.sn]?:BleController(context.applicationContext).also{active[session.sn]=it}
        if(!ble.isReady){
            when(val c=ble.connect(session.mac)){BleConnectResult.Ready->Unit;BleConnectResult.NoService->{ble.disconnect();return CloseResult.Failed("設備未提供兼容蓝牙水控服务")};is BleConnectResult.Failed->{ble.disconnect();return CloseResult.Pending("关水流程需要重新连接：${c.reason}")}}
        }
        if(!ble.closeValve()){ble.disconnect();return CloseResult.Pending("设备未确认关水；保留订单，重新连接后可复核")}
        ble.disconnect();delay(600)
        val reconnect=ble.connect(session.mac)
        if(reconnect !is BleConnectResult.Ready)return CloseResult.Pending("设备已确认关阀，结算待复核；请重新靠近设备重试")
        var state:DeviceQueryState?=null
        repeat(3){if(state==null){state=ble.query(4000L);if(state==null)delay(600)}}
        if(state==null)return CloseResult.Pending("关阀已发出，设备状态暂未确认")
        if(state!!.state==0){ble.disconnect();active.remove(session.sn);QizhiStore.clearBleSession(context,account);return CloseResult.Closed(null)}
        val payload=ble.collect()?:return CloseResult.Pending("设备关阀后消费数据未读取，等待重试")
        if(payload.size<42||payload[0].toInt() and 0xff!=0x80)return CloseResult.Pending("设备返回数据未通过校验，未上传结算")
        val xfData=edu.fjjxu.hub.ble.BleFrame.toHex(payload).lowercase()
        val sig=BleSignBuilder.signUpload(account.loginCode,account.telephone,xfData)?:return CloseResult.Pending("结算签名失败")
        val uploadCall=runCatching{QizhiClient.bleUpload(account,session.protocol,session.random,xfData,sig)}.getOrNull()
        if(uploadCall==null)return CloseResult.Pending("结算上传网络异常，保留记录等待核对")
        val result=uploadCall
        if(!result.ok&&result.code !in setOf(206,209)){
            val failSig=BleSignBuilder.signFail(account.loginCode,account.telephone,session.consumeDate)
            if(failSig!=null)runCatching{QizhiClient.bleFail(account,session.consumeDate,failSig)}
            return CloseResult.Pending("结算上传未确认（${result.code}），保留记录等待核对")
        }
        val clData=result.data?.optString("clData").orEmpty();val plain=KlcxkjCrypto.decryptByAes(clData)
        val backHex=plain?.let{if('-' in it)it.substringAfter('-') else it}.orEmpty()
        val back=edu.fjjxu.hub.ble.BleFrame.fromHex(backHex)
        if(back==null||back.isEmpty()||!ble.writeBack(back))return CloseResult.Pending("服务端已接收消费数据，设备清理未确认；请重试连接并复核")
        ble.disconnect();active.remove(session.sn);QizhiStore.clearBleSession(context,account)
        return CloseResult.Closed(result)
    }

    private fun BleSession.toJson()=org.json.JSONObject().put("mac",mac).put("ledgerMac",ledgerMac).put("deviceId",deviceId).put("sn",sn).put("projectId",projectId).put("accountId",accountId).put("protocol",protocol).put("random",random).put("consumeDate",consumeDate).put("orderNo",orderNo).toString()
    fun fromJson(raw:String)=org.json.JSONObject(raw).let{BleSession(it.optString("mac"),it.optString("ledgerMac"),it.optString("deviceId"),it.optString("sn"),it.optString("projectId"),it.optString("accountId"),it.optString("protocol"),it.optString("random"),it.optString("consumeDate"),it.optString("orderNo"))}
    fun serialize(session:BleSession)=session.toJson()
}
