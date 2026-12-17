package edu.fjjxu.hub

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Deep-link entries adapted from QuickJump (https://github.com/chuhe0719/QuickJump, MIT). */
data class ExpressChain(val pkg:String,val uris:List<String>)
data class ExpressEntry(val title:String,val app:String,val chains:List<ExpressChain>,val openAppPkgs:List<String> = emptyList(),val webUri:String?=null,val icon:Int=0)

object ExpressLauncher {
    private const val PKG_DOUYIN="com.ss.android.ugc.aweme"
    private const val PKG_DOUYIN_LITE="com.ss.android.ugc.aweme.lite"

    val entries:List<ExpressEntry> = listOf(
        ExpressEntry("菜鸟身份码","菜鸟裹裹",listOf(ExpressChain("com.cainiao.wireless",listOf("cainiao://desktop/station_code","cainiao://client.main"))),listOf("com.cainiao.wireless"),null,icon=R.drawable.ic_qj_cainiao),
        ExpressEntry("淘宝身份码","淘宝",listOf(ExpressChain("com.taobao.taobao",listOf(
            "taobao://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fpages-fast.m.taobao.com%2Fwow%2Fz%2Funiapp%2F1011717%2Flast-mile-fe%2Fend-collect-platform%2Fidentity-code%3Fx-ssr%3Dtrue",
            "tbopen://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fpages-fast.m.taobao.com%2Fwow%2Fz%2Funiapp%2F1011717%2Flast-mile-fe%2Fend-collect-platform%2Fidentity-code%3Fx-ssr%3Dtrue"))),webUri="https://pages-fast.m.taobao.com/wow/z/uniapp/1011717/last-mile-fe/end-collect-platform/identity-code?x-ssr=true",icon=R.drawable.ic_qj_taobao),
        ExpressEntry("淘宝待取快递","淘宝",listOf(ExpressChain("com.taobao.taobao",listOf(
            "taobao://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fpages-fast.m.taobao.com%2Fwow%2Fz%2Funiapp%2F1100333%2Flast-mile-fe%2Fm-end-school-tab%2Fhome",
            "tbopen://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fpages-fast.m.taobao.com%2Fwow%2Fz%2Funiapp%2F1100333%2Flast-mile-fe%2Fm-end-school-tab%2Fhome"))),webUri="https://pages-fast.m.taobao.com/wow/z/uniapp/1100333/last-mile-fe/m-end-school-tab/home",icon=R.drawable.ic_qj_taobao),
        ExpressEntry("拼多多身份码","拼多多",listOf(ExpressChain("com.xunmeng.pinduoduo",listOf(
            "pinduoduo://com.xunmeng.pinduoduo/mdkd/package?tab=ID_CODE&entry_source=11&refer_page_name=login&refer_page_sn=10169",
            "pinduoduo://com.xunmeng.pinduoduo/mdkd/package?tab=ID_CODE&entry_source=11",
            "pinduoduo://com.xunmeng.pinduoduo/mdkd/package"))),webUri="https://m.pinduoduo.net/mdkd/package?entry_source=18&extra_params=from_wx_jump%3D1&p_channel=0",icon=R.drawable.ic_qj_pdd),
        ExpressEntry("拼多多待取快递","拼多多",listOf(ExpressChain("com.xunmeng.pinduoduo",listOf("pinduoduo://com.xunmeng.pinduoduo/mdkd/package"))),listOf("com.xunmeng.pinduoduo"),"https://m.pinduoduo.net/mdkd/package?entry_source=18&extra_params=from_wx_jump%3D1&p_channel=0",icon=R.drawable.ic_qj_pdd),
        ExpressEntry("抖音待取快递","抖音 / 抖音极速版",listOf(
            ExpressChain(PKG_DOUYIN,listOf("snssdk1128://ecom_order_list","snssdk1128://wallet")),
            ExpressChain(PKG_DOUYIN_LITE,listOf("snssdk2329://ecom_order_list","snssdk2329://wallet"))),listOf(PKG_DOUYIN,PKG_DOUYIN_LITE),icon=R.drawable.ic_qj_douyin),
        ExpressEntry("京东待取快递","京东",listOf(ExpressChain("com.jingdong.app.mall",listOf("openjd://virtual?params=%7B%22category%22%3A%22jump%22%2C%22des%22%3A%22orderlist%22%7D"))),listOf("com.jingdong.app.mall"),"https://order.jd.com/center/list.action",icon=R.drawable.ic_qj_jd)
    )

    private fun tryOpen(c:Context,uri:String,pkg:String?):Boolean{
        val i=Intent(Intent.ACTION_VIEW,Uri.parse(uri))
        if(pkg!=null)i.setPackage(pkg)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return try{c.startActivity(i);true}catch(_:Exception){false}
    }
    /** Same fallback order as QuickJump: direct links -> open app home -> web page. Returns a user message or null on success. */
    fun launch(c:Context,e:ExpressEntry):String?{
        for(chain in e.chains)for(u in chain.uris)if(tryOpen(c,u,chain.pkg))return null
        for(pkg in e.openAppPkgs){
            val launch=c.packageManager.getLaunchIntentForPackage(pkg)?:continue
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if(runCatching{c.startActivity(launch)}.isSuccess){
                Toast.makeText(c,"${e.title}没有公开直达链接，已打开${e.app}，请在 App 内查看",Toast.LENGTH_LONG).show()
                return null
            }
        }
        e.webUri?.let{web->
            for(chain in e.chains)if(tryOpen(c,web,chain.pkg))return null
            if(tryOpen(c,web,null))return null
        }
        return "暂时无法打开「${e.title}」，请确认已安装${e.app}或稍后重试"
    }
}

@Composable fun ExpressPage(fg:Color,secondary:Color,surface:Color,padding:PaddingValues){
    val context=androidx.compose.ui.platform.LocalContext.current
    var status by remember{mutableStateOf("")}
    Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal=18.dp)){
        Spacer(Modifier.height(16.dp))
        Text("快递取件",style=MaterialTheme.typography.headlineSmall,color=fg)
        Text("本地快捷跳转 · 不登录平台账号、不读取快递数据",fontSize=12.sp,color=secondary)
        Spacer(Modifier.height(12.dp))
        ExpressLauncher.entries.forEach{entry->
            Surface(
                onClick={status=ExpressLauncher.launch(context,entry).orEmpty()},
                modifier=Modifier.fillMaxWidth().padding(bottom=9.dp),
                shape=RoundedCornerShape(20.dp),
                color=surface,tonalElevation=1.dp
            ){
                Row(Modifier.fillMaxWidth().padding(15.dp),verticalAlignment=Alignment.CenterVertically){
                    Image(painter=painterResource(entry.icon),contentDescription=entry.title,modifier=Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)),contentScale=ContentScale.Crop)
                    Spacer(Modifier.width(13.dp))
                    Column{
                        Text(entry.title,color=fg,fontWeight=FontWeight.SemiBold)
                        Text("${entry.app} · 点击直达",fontSize=12.sp,color=secondary)
                    }
                    Spacer(Modifier.weight(1f))
                    HubIcon("chevron",Modifier.size(18.dp),secondary)
                }
            }
        }
        if(status.isNotBlank())Text(status,Modifier.padding(vertical=6.dp),fontSize=12.sp,color=secondary)
        Text("入口清单参考 QuickJump（MIT），入口失效时会依次尝试备用链接、打开目标 App 或网页。",fontSize=11.sp,color=secondary,modifier=Modifier.padding(vertical=6.dp))
        Spacer(Modifier.height(16.dp))
    }
}
