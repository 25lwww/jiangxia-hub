package edu.fjjxu.hub

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class GithubRelease(val version:String,val notes:String,val apkUrl:String,val ipaUrl:String,val pageUrl:String)

/** 更新弹窗用的数据结构（GitHub Release 来源）。 */
data class UpdateInfo(val version:String,val notes:String,val url:String,val must:Boolean=false)

/** 从 GitHub 仓库的 latest Release 检查更新（Android 取 .apk 资源）。 */
object GitHubUpdate {
    private const val API="https://api.github.com/repos/25lwww/jiangxia-hub/releases/latest"

    fun fetch():GithubRelease?=runCatching{
        val conn=(URL(API).openConnection() as HttpURLConnection).apply{
            connectTimeout=8000;readTimeout=10000
            setRequestProperty("Accept","application/vnd.github+json")
            setRequestProperty("User-Agent","JiangxiaHub/"+BuildConfig.VERSION_NAME)
        }
        try{
            if(conn.responseCode !in 200..299)return@runCatching null
            val text=conn.inputStream.bufferedReader(Charsets.UTF_8).use{it.readText()}
            val j=JSONObject(text)
            val tag=j.optString("tag_name").trim().removePrefix("v").removePrefix("V")
            if(tag.isEmpty())return@runCatching null
            var apk="";var ipa=""
            val assets=j.optJSONArray("assets")
            if(assets!=null)for(i in 0 until assets.length()){
                val a=assets.optJSONObject(i)?:continue
                val name=a.optString("name")
                val url=a.optString("browser_download_url")
                if(name.endsWith(".apk",ignoreCase=true)&&apk.isEmpty())apk=url
                if(name.endsWith(".ipa",ignoreCase=true)&&ipa.isEmpty())ipa=url
            }
            GithubRelease(tag,j.optString("body",""),apk,ipa,j.optString("html_url",""))
        }finally{conn.disconnect()}
    }.getOrNull()

    fun isNewer(remote:String,local:String):Boolean{
        val a=remote.trim().removePrefix("v").split(".").map{it.toIntOrNull()?:0}
        val b=local.trim().removePrefix("v").split(".").map{it.toIntOrNull()?:0}
        for(i in 0 until maxOf(a.size,b.size)){
            val x=a.getOrElse(i){0};val y=b.getOrElse(i){0}
            if(x!=y)return x>y
        }
        return false
    }

    /** 转成现有更新弹窗用的结构（Android 取 apk 下载地址）。 */
    fun asUpdate(r:GithubRelease?):UpdateInfo?{
        if(r==null||r.apkUrl.isBlank())return null
        return UpdateInfo(r.version,r.notes,r.apkUrl)
    }
}
