package edu.fjjxu.hub

import android.util.Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class WeiyanUpdate(val version:String,val notes:String,val url:String,val must:Boolean)

/**
 * 微验 V2 公告与更新接口（无加密模式）。
 * 微验平台要求每个调用ID对应一个接口；请求令牌与调用ID从本地 local.properties 生成 BuildConfig，不提交公开仓库。
 */
object WeiyanClient {
    private const val TAG="Weiyan"
    private val baseUrl:String get()=BuildConfig.WEIYAN_BASE_URL.ifBlank{"https://wy.llua.cn/v2/"}.trimEnd('/')+"/"
    private fun expectedCode():Int=BuildConfig.WEIYAN_SUCCESS_CODE.trim().toIntOrNull()?:200
    /** Live V2 endpoints observed returning 200 even when the console shows a custom success code. */
    private fun isSuccess(code:Int):Boolean=code==expectedCode()||code==200

    private fun post(callId:String):JSONObject?{
        val token=BuildConfig.WEIYAN_APITOKEN.trim()
        if(token.isBlank()||callId.isBlank())return null
        val conn=(URL(baseUrl+token).openConnection() as HttpURLConnection).apply{
            requestMethod="POST";doOutput=true;connectTimeout=8000;readTimeout=10000
            setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8")
            setRequestProperty("Accept","application/json")
        }
        return try{
            conn.outputStream.use{it.write(("id=$callId").toByteArray(Charsets.UTF_8))}
            val http=conn.responseCode
            val text=conn.inputStream.bufferedReader(Charsets.UTF_8).use{it.readText()}
            if(http !in 200..299){Log.w(TAG,"http $http");null}else JSONObject(text)
        }catch(e:Exception){Log.w(TAG,"request failed: ${e.message}");null}finally{conn.disconnect()}
    }

    fun configured():Boolean=BuildConfig.WEIYAN_APITOKEN.isNotBlank()&&BuildConfig.WEIYAN_ANNOUNCE_ID.isNotBlank()&&BuildConfig.WEIYAN_UPDATE_ID.isNotBlank()

    fun fetchAnnouncement():String?{
        val json=post(BuildConfig.WEIYAN_ANNOUNCE_ID.trim())?:return null
        if(!isSuccess(json.optInt("code",-1)))return null
        val msg=json.opt("msg")
        return when(msg){
            is JSONObject->msg.optString("app_gg").takeIf{it.isNotBlank()}
            is String->msg.takeIf{it.isNotBlank()}
            else->null
        }
    }

    fun fetchUpdate():WeiyanUpdate?{
        val json=post(BuildConfig.WEIYAN_UPDATE_ID.trim())?:return null
        if(!isSuccess(json.optInt("code",-1)))return null
        val msg=json.optJSONObject("msg")?:return null
        val version=msg.optString("version").trim()
        val url=msg.optString("updateurl").trim()
        if(version.isBlank())return null
        // Never trap the user in a forced-update dialog that has no download URL (e.g. console test data).
        if(url.isBlank())return null
        return WeiyanUpdate(version,msg.optString("updateshow",""),url,msg.optString("updatemust","n").equals("y",ignoreCase=true))
    }

    /** Remote-variable retrieval needs kami/device signature and is deferred until card-key auth is enabled. */
    fun remoteVarId():String=BuildConfig.WEIYAN_VAR_ID

    fun isNewer(remote:String,local:String):Boolean{
        fun nums(s:String)=Regex("\\d+").findAll(s).mapNotNull{it.value.toIntOrNull()}.toList()
        val r=nums(remote);val l=nums(local)
        for(i in 0 until maxOf(r.size,l.size)){
            val a=r.getOrNull(i)?:0;val b=l.getOrNull(i)?:0
            if(a!=b)return a>b
        }
        return false
    }
}
