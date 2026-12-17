package edu.fjjxu.hub

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import edu.fjjxu.hub.qizhi.MacFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private data class FoundWaterDevice(val mac:String,val rssi:Int)
private data class WaterDevice(
    val name:String,val mac:String,val sn:String,val id:String,val projectId:String,
    val smallTypeId:Int,val bigTypeId:Int,val isBle:Boolean?=true,val favourite:Boolean=false,
    val activeOrder:String="",val owner:Boolean=false,val autoEndAt:Long=0L,val ledgerMac:String=mac
)

private val COUNTDOWN_CHOICES=listOf(0 to "关闭",5 to "5分",10 to "10分",15 to "15分",20 to "20分",30 to "30分")

@Composable fun QizhiPage(activity:Activity,fg:Color,secondary:Color,surface:Color,padding:PaddingValues){
    val context=activity.applicationContext
    val scope=rememberCoroutineScope()
    var session by remember{mutableStateOf(QizhiClient.saved(context))}
    var phone by remember{mutableStateOf(session?.telephone.orEmpty())}
    var smsCode by remember{mutableStateOf("")}
    var smsSent by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    var scanning by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    var wallet by remember{mutableStateOf("")}
    var keepScreen by remember{mutableStateOf(context.getSharedPreferences("qizhi_session",0).getBoolean("keep_screen",false))}
    var countdownChoice by remember{mutableIntStateOf(context.getSharedPreferences("qizhi_session",0).getInt("countdown_minutes",0))}
    var bills by remember{mutableStateOf(emptyList<QizhiClient.Bill>())}
    var billMonth by remember{mutableStateOf(java.time.YearMonth.now())}
    val found=remember{mutableStateListOf<FoundWaterDevice>()}
    val devices=remember{mutableStateListOf<WaterDevice>()}
    var activeOrder by remember{mutableStateOf<WaterDevice?>(null)}
    var pendingBleStart by remember{mutableStateOf<WaterDevice?>(null)}
    var startedAt by remember{mutableLongStateOf(0L)}
    var elapsed by remember{mutableLongStateOf(0L)}
    val adapter=(context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter

    DisposableEffect(keepScreen){
        context.getSharedPreferences("qizhi_session",0).edit().putBoolean("keep_screen",keepScreen).apply()
        if(keepScreen)activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose{activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)}
    }
    LaunchedEffect(activeOrder?.activeOrder,startedAt){
        while(activeOrder?.activeOrder?.isNotBlank()==true&&startedAt>0){
            elapsed=((System.currentTimeMillis()-startedAt)/1000).coerceAtLeast(0);delay(1000)
        }
    }

    fun setDevice(d:WaterDevice){
        val i=devices.indexOfFirst{it.mac==d.mac}
        if(i<0)devices.add(d) else devices[i]=d
        if(d.activeOrder.isNotBlank()&&d.owner){activeOrder=d;if(startedAt==0L)startedAt=System.currentTimeMillis()}
    }
    fun setFavorite(d:WaterDevice,favourite:Boolean){
        val index=devices.indexOfFirst{it.mac==d.mac};if(index>=0)devices[index]=devices[index].copy(favourite=favourite)
    }
    fun clearActiveOrder(d:WaterDevice){
        val s=session?:return
        activeOrder=null;startedAt=0L;elapsed=0L
        setDevice(d.copy(activeOrder="",owner=false,autoEndAt=0))
        QizhiStore.clearOrder(context,s);QizhiStore.clearBleSession(context,s);QizhiWatchService.stop(context)
    }
    fun registerActiveOrder(d:WaterDevice,order:String,at:Long,ble:QizhiBleController.BleSession?=null){
        val s=session?:return
        val end=if(countdownChoice>0)at+countdownChoice*60_000L else 0L
        val updated=d.copy(activeOrder=order,owner=true,autoEndAt=end)
        setDevice(updated);activeOrder=updated;startedAt=at
        QizhiStore.saveOrder(context,s,d.id,d.sn,order,at,end)
        if(ble!=null)QizhiStore.saveBleSession(context,s,QizhiBleController.serialize(ble),at) else QizhiStore.clearBleSession(context,s)
        QizhiWatchService.start(context)
    }
    fun setFavoriteState(device:WaterDevice,isFavorite:Boolean){
        val s=session?:return
        val json=JSONObject().put("projectId",device.projectId).put("deviceId",device.id).put("deviceName",device.name)
            .put("snCode",device.sn).put("macAddress",device.ledgerMac).put("bigTypeId",device.bigTypeId)
            .put("smallTypeId",device.smallTypeId).put("isBle",device.isBle)
        val entries=QizhiStore.favorites(context,s).toMutableList()
        val index=entries.indexOfFirst{it.optString("snCode")==device.sn&&it.optString("projectId")==device.projectId}
        if(isFavorite&&index<0)entries.add(json) else if(!isFavorite&&index>=0)entries.removeAt(index)
        QizhiStore.saveFavorites(context,s,entries);setFavorite(device,isFavorite)
    }
    suspend fun hydrate(s:QizhiClient.Session,d:WaterDevice):WaterDevice?{
        var info:QizhiClient.FullDevice?=null
        var ledger=d.ledgerMac.takeIf{it.isNotBlank()}?:d.mac
        for(candidate in MacFormat.lookupVariants(d.mac)){
            val pair=withContext(Dispatchers.IO){runCatching{QizhiClient.fullDeviceByMac(s,candidate)}}.getOrNull() ?: continue
            if(pair.first.ok&&pair.second!=null){info=pair.second;ledger=candidate;break}
        }
        val resolved=info?:return null
        val order=withContext(Dispatchers.IO){runCatching{QizhiClient.queryUsing(s,resolved.sn)}}.getOrNull()?:return null
        if(!order.apiOk||(order.orderNo.isNotBlank()&&!order.isOwner))return null
        return d.copy(name=resolved.name,sn=resolved.sn,id=resolved.id,projectId=resolved.projectId,bigTypeId=resolved.bigTypeId,
            smallTypeId=resolved.smallTypeId,isBle=resolved.isBle?:true,ledgerMac=ledger,
            activeOrder=order.orderNo.takeIf{order.isOwner}.orEmpty(),owner=order.orderNo.isNotBlank()&&order.isOwner)
    }
    fun loadLocalState(){
        val s=session?:return
        val favorites=QizhiStore.favorites(context,s)
        favorites.forEach{j->val mac=j.optString("macAddress")
            if(mac.isNotBlank()&&devices.none{it.mac==mac})devices.add(WaterDevice(
                j.optString("deviceName","热水设备"),mac,j.optString("snCode"),j.optString("deviceId"),
                j.optString("projectId",s.projectId),j.optInt("smallTypeId"),j.optInt("bigTypeId"),
                if(j.has("isBle")&&!j.isNull("isBle"))j.optBoolean("isBle") else true,true,ledgerMac=mac))}
        val saved=QizhiStore.activeOrder(context,s)
        if(saved!=null){
            val row=devices.firstOrNull{it.sn==saved.optString("sn")}
            if(row!=null){
                val order=row.copy(activeOrder=saved.optString("order"),owner=true,autoEndAt=saved.optLong("autoEnd"))
                setDevice(order);startedAt=saved.optLong("started",System.currentTimeMillis())
                QizhiWatchService.start(context)
            }
        }
    }
    fun refreshWallet(){
        val s=session?:return
        scope.launch{busy=true;val res=withContext(Dispatchers.IO){runCatching{QizhiClient.wallet(s)}};busy=false
            res.onSuccess{wallet=it.data?.optString("money","").orEmpty();status=it.message}.onFailure{status=it.message?:"余额读取失败"}}
    }
    fun refreshBills(){
        val s=session?:return
        val month=billMonth.toString()
        scope.launch{busy=true;val res=withContext(Dispatchers.IO){runCatching{QizhiClient.monthBills(s,month)}};busy=false
            res.onSuccess{(api,rows)->bills=rows;status=if(api.ok)"$month 账单 ${rows.size} 条" else api.message}
                .onFailure{status=it.message?:"账单读取失败"}}
    }
    fun restoreFavorites(){
        val s=session?:return
        val favorites=QizhiStore.favorites(context,s)
        scope.launch{busy=true
            for(j in favorites){
                val mac=j.optString("macAddress");if(mac.isBlank()||devices.any{it.mac==mac})continue
                val d=WaterDevice(j.optString("deviceName","常用热水设备"),mac,j.optString("snCode"),j.optString("deviceId"),
                    j.optString("projectId",s.projectId),j.optInt("smallTypeId"),j.optInt("bigTypeId"),
                    if(j.has("isBle")&&!j.isNull("isBle"))j.optBoolean("isBle") else true,true,ledgerMac=mac)
                val hydrated=hydrate(s,d)
                if(hydrated!=null)setDevice(hydrated) else if(devices.none{it.mac==mac})setDevice(d)
            }
            busy=false
        }
    }
    fun inspectDevice(d:WaterDevice){
        val s=session?:return
        scope.launch{busy=true
            val hydrated=hydrate(s,d)
            if(hydrated==null){busy=false;status="未能核验设备信息/订单状态，暂不加入可控设备";return@launch}
            val favorite=QizhiStore.favorites(context,s).any{it.optString("snCode")==hydrated.sn&&it.optString("projectId")==hydrated.projectId}
            setDevice(hydrated.copy(favourite=favorite));busy=false
            status=if(hydrated.activeOrder.isNotBlank())"已恢复本人进行中的订单" else "设备已验证空闲，可以开始使用"
        }
    }
    fun startUsage(device:WaterDevice){
        val s=session?:return
        scope.launch{busy=true
            try{
                if(device.isBle!=false){
                    val bleDevice=QizhiClient.FullDevice(device.id,device.name,device.sn,device.ledgerMac,"",1,device.bigTypeId,device.smallTypeId,device.projectId,true)
                    when(val result=QizhiBleController.open(context,s,bleDevice,device.mac)){
                        is QizhiBleController.OpenResult.Opened->{registerActiveOrder(device,result.session.orderNo,System.currentTimeMillis(),result.session);status="已通过蓝牙流程确认开阀"}
                        is QizhiBleController.OpenResult.NotBleDevice->status="此设备不包含水控蓝牙服务"
                        is QizhiBleController.OpenResult.Unconfirmed->status=result.message
                        is QizhiBleController.OpenResult.Failed->status=result.message
                    }
                    return@launch
                }
                val pre=withContext(Dispatchers.IO){runCatching{QizhiClient.currentOrder(s,device.sn)}}.getOrNull()
                if(pre?.ok!=true||pre.data==null){status="无法确认设备空闲，未发送开水请求";return@launch}
                val occupied=pre.data.optString("orderNo","");val owner=pre.data.optBoolean("isOwner",false)
                if(occupied.isNotBlank()){
                    if(owner){registerActiveOrder(device,occupied,System.currentTimeMillis());status="已恢复本人进行中的订单"}
                    else status="设备正由其他账户使用，未发送开水请求"
                    return@launch
                }
                val started=withContext(Dispatchers.IO){runCatching{QizhiClient.start(s,device.sn)}}.getOrNull()
                if(started?.ok!=true){status="开水请求未确认：${started?.message?:"网络失败"}；请先核对设备状态，不会自动重发";return@launch}
                var confirmed:JSONObject?=null
                for(attempt in 1..8){
                    delay(900)
                    val check=withContext(Dispatchers.IO){runCatching{QizhiClient.startResult(s,device.sn)}}.getOrNull()
                    val data=check?.data
                    if(check?.ok==true&&data!=null&&data.optString("orderNo").isNotBlank()&&data.optString("deviceSnCode")==device.sn){confirmed=data;break}
                }
                val no=confirmed?.optString("orderNo","").orEmpty()
                if(no.isBlank())status="开水结果尚未确认，未重复提交请求；请手动刷新订单状态"
                else{registerActiveOrder(device,no,System.currentTimeMillis());status="已确认开始用水"}
            }catch(t:Throwable){
                status="操作失败：${t.message?:t.javaClass.simpleName}"
            }finally{busy=false}
        }
    }
    fun stopUsage(device:WaterDevice){
        val s=session?:return
        scope.launch{busy=true
            try{
                val bleJson=QizhiStore.bleSession(context,s)
                val ble=bleJson?.optString("json")?.takeIf{it.isNotBlank()}?.let{runCatching{QizhiBleController.fromJson(it)}.getOrNull()}
                if(ble!=null&&ble.sn==device.sn){
                    when(val res=QizhiBleController.close(context,s,ble)){
                        is QizhiBleController.CloseResult.Closed->{clearActiveOrder(device);val money=res.result?.data?.optString("upMoney").orEmpty();status="蓝牙用水已结束并完成结算"+(if(money.isNotBlank())" · 消费 ¥$money" else "")}
                        is QizhiBleController.CloseResult.Pending->status=res.message
                        is QizhiBleController.CloseResult.Failed->status=res.message
                    }
                    return@launch
                }
                val pre=withContext(Dispatchers.IO){runCatching{QizhiClient.currentOrder(s,device.sn)}}.getOrNull()
                val order=pre?.data?.optString("orderNo","").orEmpty();val isOwner=pre?.data?.optBoolean("isOwner",false)?:false
                if(pre?.ok!=true||!isOwner||order!=device.activeOrder){status="无法确认订单仍归属当前账户，未发送关水请求";return@launch}
                val close=withContext(Dispatchers.IO){runCatching{QizhiClient.stop(s,device.sn,device.activeOrder)}}.getOrNull()
                if(close?.ok!=true){status="关水命令未确认：${close?.message?:"网络失败"}";return@launch}
                status="关水请求已受理，正在检查设备订单状态"
                for(attempt in 1..6){
                    delay(1500)
                    val check=withContext(Dispatchers.IO){runCatching{QizhiClient.currentOrder(s,device.sn)}}.getOrNull()
                    if(check?.ok==true){
                        val current=check.data?.optString("orderNo","").orEmpty();val stillOwner=check.data?.optBoolean("isOwner",false)?:false
                        if(current.isBlank()||current!=device.activeOrder){
                            val result=withContext(Dispatchers.IO){runCatching{QizhiClient.consumeResult(s,device.sn,device.activeOrder)}}.getOrNull()
                            clearActiveOrder(device)
                            val raw=result?.data?.optDouble("consumeMoney",Double.NaN)?:Double.NaN
                            status=if(raw.isFinite())"关水已确认，消费 ¥${"%.3f".format(raw/1000.0)}" else "关水已确认，结算金额稍后更新"
                            return@launch
                        }
                        if(!stillOwner){status="订单状态变化，已停止自动复核，请重新检查";return@launch}
                    }
                    if(attempt==6)status="设备仍未确认空闲；保留订单状态，请稍后重试"
                }
            }catch(t:Throwable){
                status="操作失败：${t.message?:t.javaClass.simpleName}"
            }finally{busy=false}
        }
    }

    LaunchedEffect(session?.loginCode){
        if(session!=null){phone=session!!.telephone;loadLocalState();restoreFavorites()}
    }
    val permissionLauncher=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){result->
        if(result.values.all{it}){
            val pending=pendingBleStart
            if(pending!=null){pendingBleStart=null;status="";startUsage(pending)}
            else beginWaterScan(context,adapter,found,{scanning=true},{scanning=false;status=it})
        } else {pendingBleStart=null;status="蓝牙权限未授予，可在设置中允许后重试"}
    }
    fun blePermissions():Array<String> = if(Build.VERSION.SDK_INT>=31)arrayOf(Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT) else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    fun missingBlePermission():Boolean=blePermissions().any{ContextCompat.checkSelfPermission(activity,it)!=PackageManager.PERMISSION_GRANTED}
    fun scan(){
        if(adapter==null||!adapter.isEnabled){status="请先开启蓝牙";return}
        if(missingBlePermission())permissionLauncher.launch(blePermissions())
        else beginWaterScan(context,adapter,found,{scanning=true},{scanning=false;status=it})
    }

    Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal=18.dp)){
        Spacer(Modifier.height(16.dp))
        Text("趣智校园",style=MaterialTheme.typography.headlineSmall,color=fg)
        Text("宿舍热水 · 智能蓝牙/云端水控",fontSize=12.sp,color=secondary)
        Spacer(Modifier.height(12.dp))
        if(session==null){
            QzCard(surface){
                Text("手机号登录",style=MaterialTheme.typography.titleMedium,color=fg)
                OutlinedTextField(value=phone,onValueChange={phone=it.filter(Char::isDigit).take(11);smsSent=false},modifier=Modifier.fillMaxWidth(),label={Text("手机号")},singleLine=true,enabled=!busy)
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    OutlinedTextField(value=smsCode,onValueChange={smsCode=it.filter(Char::isDigit).take(6)},modifier=Modifier.weight(1f),label={Text("短信验证码")},singleLine=true,enabled=!busy)
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick={scope.launch{
                            busy=true
                            val r=withContext(Dispatchers.IO){runCatching{QizhiClient.sendSms(phone)}}
                            busy=false
                            r.onSuccess{status=it.message;smsSent=it.ok}.onFailure{status=it.message?:"验证码发送失败"}
                        }},
                        enabled=!busy&&phone.length==11&&!smsSent
                    ){Text(if(smsSent)"已发送" else "获取验证码")}
                }
                Button(
                    onClick={scope.launch{
                        busy=true
                        val r=withContext(Dispatchers.IO){runCatching{QizhiClient.loginSms(phone,smsCode)}}
                        busy=false
                        r.onSuccess{(s,msg)->if(s==null)status=msg else{
                            val saved=QizhiClient.save(context,s)
                            if(!saved){status="登录成功，但保存本机会话失败，请重试"}else{session=s;status=msg;refreshWallet()}
                        }}.onFailure{status=it.message?:"登录失败"}
                    }},
                    modifier=Modifier.fillMaxWidth(),enabled=!busy&&smsSent&&smsCode.length==6
                ){Text(if(busy)"处理中…" else "登录趣智校园")}
                Text("发码和登录均由你主动操作。会话令牌经 Android Keystore 加密后保存在本机。",fontSize=11.sp,color=secondary)
            }
        }else{
            QzCard(surface){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){Text(session?.userName?.ifBlank{"趣智校园账户"}?:"趣智校园账户",style=MaterialTheme.typography.titleMedium,color=fg);Text(phone,fontSize=12.sp,color=secondary)}
                    TextButton(onClick={QizhiClient.clear(context);session=null;devices.clear();activeOrder=null;startedAt=0;wallet="";status="已退出登录"}){Text("退出")}
                }
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                    Button(onClick={scan()},enabled=!busy&&!scanning){Text(if(scanning)"正在扫描…" else "扫描附近热水器")}
                    TextButton(onClick={refreshWallet()},enabled=!busy){Text(if(wallet.isBlank())"读取余额" else "余额 ¥$wallet")}
                }
                Row(verticalAlignment=Alignment.CenterVertically){Text("用水时屏幕常亮",Modifier.weight(1f),fontSize=13.sp,color=fg);Switch(keepScreen,{keepScreen=it})}
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp),verticalAlignment=Alignment.CenterVertically){
                    Text("超时关水",fontSize=12.sp,color=secondary)
                    COUNTDOWN_CHOICES.forEach{(m,label)->FilterChip(countdownChoice==m,{countdownChoice=m;context.getSharedPreferences("qizhi_session",0).edit().putInt("countdown_minutes",m).apply()},label={Text(label,maxLines=1,softWrap=false)})}
                }
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    TextButton(onClick={refreshBills()},enabled=!busy){Text("读取账单")}
                    TextButton(onClick={restoreFavorites()},enabled=!busy){Text("刷新常用")}
                }
            }
            if(found.isNotEmpty())QzCard(surface){
                Text("附近设备",style=MaterialTheme.typography.titleSmall,color=fg)
                found.sortedByDescending{it.rssi}.forEach{f->Row(Modifier.fillMaxWidth().clickable{inspectDevice(WaterDevice("热水器",f.mac,"","","",0,0,null))}.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(f.mac,color=fg,fontSize=12.sp);Text("信号 ${f.rssi} dBm",color=secondary,fontSize=11.sp)};Text("查询并添加",color=MaterialTheme.colorScheme.primary,fontSize=12.sp)}}
            }
            if(bills.isNotEmpty())QzCard(surface){
                Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={billMonth=billMonth.minusMonths(1);refreshBills()}){Text("‹")};Text(billMonth.toString(),Modifier.weight(1f),color=fg);TextButton(onClick={billMonth=billMonth.plusMonths(1);refreshBills()}){Text("›")}}
                bills.take(20).forEach{b->Row(Modifier.fillMaxWidth().padding(vertical=3.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(b.description.ifBlank{"趣智消费"},fontSize=12.sp,color=fg);Text(b.date,fontSize=10.sp,color=secondary)};Text("¥${b.money}",fontSize=12.sp,color=fg)}}
            }
            devices.forEach{device->
                QzCard(surface){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f)){Text(device.name,style=MaterialTheme.typography.titleSmall,color=fg);Text(device.sn,color=secondary,fontSize=11.sp)}
                        TextButton(onClick={setFavoriteState(device,!device.favourite);status=if(!device.favourite)"已加入常用设备" else "已移出常用设备"}){Text(if(device.favourite)"★ 常用" else "☆ 收藏")}
                    }
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text(if(device.isBle!=false)"通道：蓝牙直连" else "通道：云端",fontSize=12.sp,color=secondary,modifier=Modifier.weight(1f))
                        TextButton(onClick={val currentlyBle=device.isBle!=false;val next=!currentlyBle;setDevice(device.copy(isBle=next));status=if(next)"已切换为蓝牙直连" else "已切换为云端"}){Text("切换通道")}
                    }
                    if(device.activeOrder.isNotBlank()){
                        Text("用水中 · ${elapsed/60}分${elapsed%60}秒",color=Color(0xFF4C9875),fontSize=13.sp)
                        Button(onClick={stopUsage(device)},enabled=!busy){Text(if(busy)"正在复核…" else "结束用水")}
                    }else{
                        Button(onClick={
                            if(device.isBle!=false&&missingBlePermission()){
                                pendingBleStart=device
                                status="请授予附近设备/蓝牙权限后自动开始"
                                permissionLauncher.launch(blePermissions())
                            } else startUsage(device)
                        },enabled=!busy){Text(if(busy)"处理中…" else "开始用水")}
                    }
                }
            }
        }
        if(status.isNotBlank())Text(status,Modifier.padding(vertical=8.dp),fontSize=12.sp,color=secondary)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable private fun QzCard(surface:Color,content:@Composable ColumnScope.()->Unit){
    Surface(Modifier.fillMaxWidth().padding(bottom=10.dp),shape=RoundedCornerShape(22.dp),color=surface,tonalElevation=1.dp){
        Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp),content=content)
    }
}

private fun beginWaterScan(context:Context,adapter:BluetoothAdapter?,found:MutableList<FoundWaterDevice>,onStart:()->Unit,onStop:(String)->Unit){
    if(adapter==null){onStop("设备不支持蓝牙");return}
    val scanner=runCatching{adapter.bluetoothLeScanner}.getOrNull()?:run{onStop("蓝牙扫描器不可用");return}
    found.clear();onStart();val main=Handler(Looper.getMainLooper())
    val callback=object:ScanCallback(){
        override fun onScanResult(type:Int,result:ScanResult){
            val name=runCatching{result.device.name?:result.scanRecord?.deviceName.orEmpty()}.getOrDefault("")
            if(name.contains("KLCXKJ-Water",true)){val item=FoundWaterDevice(result.device.address,result.rssi);main.post{if(found.none{it.mac==item.mac})found.add(item)}}
        }
        override fun onScanFailed(errorCode:Int){main.post{onStop("蓝牙扫描失败（$errorCode）")}}
    }
    val settings=ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
    runCatching{scanner.startScan(null,settings,callback)}.onFailure{main.post{onStop(it.message?:"启动扫描失败")}}
    Thread{Thread.sleep(12_000);runCatching{scanner.stopScan(callback)};main.post{onStop(if(found.isEmpty())"扫描结束，未发现趣智校园热水器" else "扫描结束，发现 ${found.size} 台设备")}}.start()
}
