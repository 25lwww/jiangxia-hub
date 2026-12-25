package edu.fjjxu.hub

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

fun openDormPower(context:Context){
    context.startActivity(Intent(context,DormPowerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

class DormPowerActivity:HapticActivity(){
    override fun onCreate(savedInstanceState:Bundle?){
        enableEdgeToEdge();super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true){override fun handleOnBackPressed(){finish()}})
        setContent{
            val plan=remember{PlanStore.load(applicationContext)}
            val dark=when(plan.theme){1->true;2->false;else->isSystemInDarkTheme()}
            val colors=if(dark)JwxtDataColors(
                bg=Color(0xFF131821),surface=Color(0xFF202733),fg=Color(0xFFF2F4F8),
                secondary=Color(0xFFB4BECC),accent=Color(0xFF9DB4FF),danger=Color(0xFFFF8A8A)
            )else JwxtDataColors(
                bg=Color(0xFFF8F9FC),surface=Color.White,fg=Color(0xFF202634),
                secondary=Color(0xFF747D8D),accent=Color(0xFF5577D8),danger=Color(0xFFB24F5F)
            )
            val scheme=if(dark)darkColorScheme(primary=colors.accent,secondary=Color(0xFFB6C3E0),background=colors.bg,surface=colors.surface,onBackground=colors.fg,onSurface=colors.fg,error=colors.danger)
                else lightColorScheme(primary=colors.accent,secondary=Color(0xFF6483DC),background=colors.bg,surface=colors.surface,onBackground=colors.fg,onSurface=colors.fg,error=colors.danger)
            SideEffect{
                runCatching{
                    val c=WindowCompat.getInsetsController(window,window.decorView)
                    c.isAppearanceLightStatusBars=!dark
                    c.isAppearanceLightNavigationBars=!dark
                }
            }
            MaterialTheme(colorScheme=scheme){HubInteractionFeedback{DormPowerScreen(colors,onBack={finish()})}}
        }
    }
}

@Composable private fun DormPowerScreen(colors:JwxtDataColors,onBack:()->Unit){
    val context=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    var areas by remember{mutableStateOf<List<WanxiaoPower.RoomNode>>(emptyList())}
    var buildings by remember{mutableStateOf<List<WanxiaoPower.RoomNode>>(emptyList())}
    var units by remember{mutableStateOf<List<WanxiaoPower.RoomNode>>(emptyList())}
    var rooms by remember{mutableStateOf<List<WanxiaoPower.RoomNode>>(emptyList())}
    var areaId by remember{mutableStateOf("")};var areaName by remember{mutableStateOf("")}
    var buildId by remember{mutableStateOf("")};var buildName by remember{mutableStateOf("")}
    var unitId by remember{mutableStateOf("")};var unitName by remember{mutableStateOf("")}
    var roomVerify by remember{mutableStateOf(DormPowerStore.roomVerify(context))}
    var roomName by remember{mutableStateOf(DormPowerStore.roomName(context))}
    var reading by remember{mutableStateOf(DormPowerStore.cachedReading(context))}
    var loading by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var rebind by remember{mutableStateOf(false)}
    var enabled by remember{mutableStateOf(DormPowerStore.enabled(context))}
    var intervalText by remember{mutableStateOf(DormPowerStore.intervalHours(context).toString())}
    var thresholdText by remember{mutableStateOf(String.format(Locale.US,"%.1f",DormPowerStore.threshold(context)))}
    val permLauncher=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){}

    fun loadAreas(){
        loading=true;message="正在读取校区…"
        scope.launch{
            try{
                areas=withContext(Dispatchers.IO){WanxiaoPower.fetchAreas()}
                message=""
            }catch(t:Throwable){message="读取校区失败：${t.message?:t.javaClass.simpleName}"}
            loading=false
        }
    }
    fun chooseArea(node:WanxiaoPower.RoomNode){
        areaId=node.id;areaName=node.name;buildId="";buildName="";unitId="";unitName="";buildings=emptyList();units=emptyList();rooms=emptyList()
        loading=true;message="正在读取楼栋…"
        scope.launch{
            try{buildings=withContext(Dispatchers.IO){WanxiaoPower.fetchBuildings(node.id)};message=""}
            catch(t:Throwable){message="读取楼栋失败：${t.message}"}
            loading=false
        }
    }
    fun chooseBuilding(node:WanxiaoPower.RoomNode){
        buildId=node.id;buildName=node.name;unitId="";unitName="";units=emptyList();rooms=emptyList()
        loading=true;message="正在读取单元/楼层…"
        scope.launch{
            try{units=withContext(Dispatchers.IO){WanxiaoPower.fetchUnits(areaId,node.id)};message=""}
            catch(t:Throwable){message="读取单元失败：${t.message}"}
            loading=false
        }
    }
    fun chooseUnit(node:WanxiaoPower.RoomNode){
        unitId=node.id;unitName=node.name;rooms=emptyList()
        loading=true;message="正在读取房间…"
        scope.launch{
            try{rooms=withContext(Dispatchers.IO){WanxiaoPower.fetchRooms(areaId,buildId,node.id)};message=""}
            catch(t:Throwable){message="读取房间失败：${t.message}"}
            loading=false
        }
    }
    fun chooseRoom(node:WanxiaoPower.RoomNode){
        roomName=node.name;roomVerify=node.id;reading=null;rooms=emptyList();rebind=false
        DormPowerStore.saveBinding(context,"",WanxiaoPower.DEFAULT_SCHOOL_CODE,node.name,node.id)
        DormPowerScheduler.schedule(context);DormPowerScheduler.runNow(context)
    }
    fun refresh(){
        if(loading)return
        if(roomVerify.isBlank()){message="请先选择宿舍房间";return}
        loading=true;message="正在查询电量…"
        scope.launch{
            try{
                val r=withContext(Dispatchers.IO){WanxiaoPower.fetchReading(roomName,roomVerify)}
                reading=r;DormPowerStore.record(context,r);message=""
            }catch(t:Throwable){message="查询失败：${t.message?:t.javaClass.simpleName}"}
            loading=false
        }
    }
    fun saveSchedule(){
        val hours=intervalText.toIntOrNull();val threshold=thresholdText.toDoubleOrNull()
        if(hours==null||hours !in 1..24){message="查询间隔请输入 1-24 小时";return}
        if(threshold==null||threshold<0.0){message="请输入有效的低电阈值";return}
        DormPowerStore.setEnabled(context,enabled);DormPowerStore.setSchedule(context,hours,threshold)
        if(enabled&&Build.VERSION.SDK_INT>=33&&ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        DormPowerScheduler.schedule(context);if(enabled)DormPowerScheduler.runNow(context)
        message=if(enabled)"已保存：每 $hours 小时自动查询" else "已关闭定时查询"
    }
    LaunchedEffect(Unit){if(roomVerify.isBlank()||rebind)loadAreas()else if(reading==null)refresh()}
    LaunchedEffect(rebind){if(rebind&&areas.isEmpty()&&!loading)loadAreas()}
    LaunchedEffect(roomVerify,loading){if(roomVerify.isNotBlank()&&reading==null&&!loading)refresh()}

    val avg=reading?.let{DormPowerMath.averageDailyUse(it,DormPowerStore.history(context))}
    val remainHours=reading?.let{DormPowerMath.remainingHours(it.odd,avg)}
    val forecast=reading?.let{DormPowerMath.forecastTime(System.currentTimeMillis(),it.odd,avg)}
    val alert=reading?.let{DormPowerMath.alertMessage(it,avg,thresholdText.toDoubleOrNull()?:DormPowerStore.threshold(context),System.currentTimeMillis())}

    Column(Modifier.fillMaxSize().background(colors.bg).windowInsetsPadding(WindowInsets.safeDrawing)){
        Row(Modifier.fillMaxWidth().padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically){
            TextButton(onClick=onBack){Text("返回",color=colors.accent)}
            Text("宿舍电量查询",Modifier.weight(1f),fontSize=18.sp,fontWeight=FontWeight.SemiBold,color=colors.fg)
            if(roomVerify.isNotBlank())TextButton(onClick={refresh()},enabled=!loading){Text("刷新",color=colors.accent)}
        }
        if(message.isNotBlank())Text(message,Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp),fontSize=12.sp,
            color=if(message.contains("失败"))colors.danger else colors.secondary)
        if(loading)LinearProgressIndicator(Modifier.fillMaxWidth(),color=colors.accent)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=14.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            if(roomVerify.isBlank()||rebind){
                Surface(shape=RoundedCornerShape(16.dp),color=colors.surface,tonalElevation=1.dp,modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                        Text("选择缴费房间",fontSize=15.sp,fontWeight=FontWeight.SemiBold,color=colors.fg)
                        Text("缴费单位：福建江夏学院 · 项目：电费支出（云缴费）",fontSize=12.sp,color=colors.secondary)
                        Text("按 主校区 → 楼栋 → 单元/楼层 → 房间 选择；无需登录账号。",fontSize=11.sp,color=colors.secondary)
                        if(areaId.isNotBlank())Text("当前：$areaName${if(buildName.isNotBlank())" · $buildName" else ""}${if(unitName.isNotBlank())" · $unitName" else ""}",fontSize=12.sp,color=colors.accent)
                        TreeStep("校区",areas,areaId,colors,::chooseArea)
                        if(areaId.isNotBlank())TreeStep("楼栋",buildings,buildId,colors,::chooseBuilding)
                        if(buildId.isNotBlank())TreeStep("单元/楼层",units,unitId,colors,::chooseUnit)
                        if(unitId.isNotBlank())TreeStep("房间",rooms,"",colors,::chooseRoom)
                        if(roomVerify.isNotBlank())TextButton(onClick={rebind=false}){Text("取消更换",color=colors.accent)}
                    }
                }
            }else{
                Surface(shape=RoundedCornerShape(16.dp),color=colors.surface,tonalElevation=1.dp,modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Text(roomName.ifBlank{"已绑定房间"},Modifier.weight(1f),fontSize=15.sp,fontWeight=FontWeight.SemiBold,color=colors.fg)
                            TextButton(onClick={rebind=true;areas=emptyList();buildings=emptyList();units=emptyList();rooms=emptyList();message=""}){Text("更换房间",color=colors.accent)}
                        }
                        Text("缴费单位：福建江夏学院 · 项目：电费支出（云缴费）",fontSize=11.sp,color=colors.secondary)
                    }
                }
                Surface(shape=RoundedCornerShape(16.dp),color=colors.surface,tonalElevation=1.dp,modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        Text("当前电量",fontSize=15.sp,fontWeight=FontWeight.SemiBold,color=colors.fg)
                        if(reading==null)Text(if(loading)"正在查询…" else "暂无数据，点击右上角刷新",fontSize=13.sp,color=colors.secondary)
                        else{
                            val r=reading!!
                            Text("${String.format(Locale.US,"%.1f",r.odd)} 度",fontSize=32.sp,fontWeight=FontWeight.Bold,color=colors.accent)
                            Text("约 ¥${String.format(Locale.US,"%.2f",r.odd*WanxiaoPower.ELECTRIC_PRICE)}（电价 0.533 元/度）",fontSize=12.sp,color=colors.secondary)
                            Text("近期日均：${avg?.let{String.format(Locale.US,"%.1f",it)+" 度/天"}?:"数据积累中"}",fontSize=12.sp,color=colors.fg)
                            Text("当前电量还能用：${DormPowerMath.durationText(remainHours)}",fontSize=12.sp,color=colors.fg)
                            Text("预计用完：${DormPowerMath.formatTime(forecast)}",fontSize=12.sp,color=colors.fg)
                            Text("最近查询：${DormPowerMath.formatTime(r.at)}",fontSize=11.sp,color=colors.secondary)
                        }
                        if(alert!=null)Text(alert,fontSize=12.sp,color=colors.danger,lineHeight=17.sp)
                        Text("学校每日 00:00–00:30 为一卡通结算时段；低电预警按“撑到次日 08:00 + 20% 余量”计算，避免夜间突然断电。",
                            fontSize=11.sp,color=colors.secondary,lineHeight=16.sp)
                    }
                }
                Surface(shape=RoundedCornerShape(16.dp),color=colors.surface,tonalElevation=1.dp,modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        Text("定时查询与低电预警",fontSize=15.sp,fontWeight=FontWeight.SemiBold,color=colors.fg)
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Text("开启定时查询",Modifier.weight(1f),fontSize=13.sp,color=colors.fg)
                            Switch(checked=enabled,onCheckedChange={
                                enabled=it
                                if(it&&Build.VERSION.SDK_INT>=33&&ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            })
                        }
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            Text("每",fontSize=13.sp,color=colors.fg)
                            OutlinedTextField(intervalText,{intervalText=it.filter{ch->ch.isDigit()}},Modifier.width(72.dp),label={Text("小时")},singleLine=true)
                            Text("小时自动查询",fontSize=13.sp,color=colors.fg)
                        }
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            Text("低电阈值",fontSize=13.sp,color=colors.fg)
                            OutlinedTextField(thresholdText,{thresholdText=it.filter{ch->ch.isDigit()||ch=='.'}},Modifier.width(84.dp),label={Text("度")},singleLine=true)
                            Text("度（低于或撑不到次日早晨时提醒）",fontSize=11.sp,color=colors.secondary)
                        }
                        Button(onClick={saveSchedule()},modifier=Modifier.fillMaxWidth()){Text("保存设置")}
                        Text("定时查询由系统 WorkManager 执行；请允许通知，并尽量将本应用加入电池优化白名单。",fontSize=11.sp,color=colors.secondary,lineHeight=16.sp)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable private fun TreeStep(title:String,nodes:List<WanxiaoPower.RoomNode>,selectedId:String,colors:JwxtDataColors,onPick:(WanxiaoPower.RoomNode)->Unit){
    if(nodes.isEmpty())return
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(1.dp)){
        Text(title,fontSize=12.sp,fontWeight=FontWeight.SemiBold,color=colors.secondary,modifier=Modifier.padding(top=4.dp))
        nodes.forEach{node->
            val selected=node.id==selectedId
            Row(Modifier.fillMaxWidth().clickable{onPick(node)}.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
                Text(node.name,Modifier.weight(1f),fontSize=13.sp,color=if(selected)colors.accent else colors.fg)
                if(selected)Text("已选",fontSize=11.sp,color=colors.accent)
            }
        }
    }
}
