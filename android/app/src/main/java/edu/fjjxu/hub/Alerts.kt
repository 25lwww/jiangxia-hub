package edu.fjjxu.hub

import android.app.*
import android.content.*
import android.os.Build
import androidx.core.app.NotificationCompat
import java.time.*
import java.util.Locale

class Alerts: BroadcastReceiver() {
 override fun onReceive(context: Context, intent: Intent) {
  if(intent.action=="edu.fjjxu.hub.ALERT.REPLAN"){reschedule(context);refreshWidgets(context);return}
  if(intent.action=="edu.fjjxu.hub.ALERT.KEEPALIVE"){KeepAliveService.updateNotification(context);return}
  val title=intent.getStringExtra("title")?:"课程提醒"
  val body=intent.getStringExtra("body")?:"课程即将开始"
  val day=intent.getStringExtra("date")?:LocalDate.now().toString()
  val lesson=intent.getStringExtra("lesson")?:""
  val go=Intent(context,MainActivity::class.java).putExtra("date",day).putExtra("lesson",lesson).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
  val pi=PendingIntent.getActivity(context,lesson.hashCode(),go,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val p=PlanStore.load(context)
  val channel=channelFor(p.sound)
  ensureChannels(context)
  val nm=context.getSystemService(NotificationManager::class.java)
  nm.notify(lesson.hashCode(),NotificationCompat.Builder(context,channel).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(body).setStyle(NotificationCompat.BigTextStyle().bigText(body)).setContentIntent(pi).setAutoCancel(true).setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setPriority(NotificationCompat.PRIORITY_HIGH).build())
  reschedule(context)
 }
}

class BootReceiver:BroadcastReceiver(){ override fun onReceive(context:Context,intent:Intent){ if(intent.action==Intent.ACTION_BOOT_COMPLETED&&KeepAliveService.enabled(context)){KeepAliveService.start(context)}; reschedule(context)} }

/** 提示方式三档：0 强（响铃+震动+锁屏+横幅+角标）、1 中（震动+锁屏+横幅）、2 弱（静音+锁屏+横幅） */
fun channelFor(sound:Int):String=when(sound){0->"classes_strong";1->"classes_medium";else->"classes_weak"}

/** 确保三个通知渠道已创建（应用启动、排程与收到广播时都会调用）。 */
fun ensureChannels(c:Context){
 if(Build.VERSION.SDK_INT<26)return
 val nm=c.getSystemService(NotificationManager::class.java)
 // 清理旧版本的三档渠道（旧 ID 与新档位语义不同，避免设置里出现重复渠道）
 runCatching{nm.deleteNotificationChannel("classes")}
 runCatching{nm.deleteNotificationChannel("classes_vibrate")}
 runCatching{nm.deleteNotificationChannel("classes_silent")}
 if(nm.getNotificationChannel("classes_strong")==null) nm.createNotificationChannel(NotificationChannel("classes_strong","课程提醒 · 强",NotificationManager.IMPORTANCE_HIGH).apply{
  description="响铃、震动、锁屏、横幅、桌面角标"
  enableVibration(true)
  setShowBadge(true)
  lockscreenVisibility=Notification.VISIBILITY_PUBLIC
 })
 if(nm.getNotificationChannel("classes_medium")==null) nm.createNotificationChannel(NotificationChannel("classes_medium","课程提醒 · 中",NotificationManager.IMPORTANCE_HIGH).apply{
  description="震动、锁屏、横幅（静音）"
  setSound(null,null)
  enableVibration(true)
  setShowBadge(false)
  lockscreenVisibility=Notification.VISIBILITY_PUBLIC
 })
 if(nm.getNotificationChannel("classes_weak")==null) nm.createNotificationChannel(NotificationChannel("classes_weak","课程提醒 · 弱",NotificationManager.IMPORTANCE_HIGH).apply{
  description="静音、锁屏、横幅"
  setSound(null,null)
  enableVibration(false)
  setShowBadge(false)
  lockscreenVisibility=Notification.VISIBILITY_PUBLIC
 })
}

fun reschedule(c:Context){
 val p=PlanStore.load(c); val am=c.getSystemService(AlarmManager::class.java)
 ensureChannels(c)
 // 每日刷新未来排程窗口，防止超过预先排程日期后提醒中断。
 val daily=Intent(c,Alerts::class.java).setAction("edu.fjjxu.hub.ALERT.REPLAN")
 val dailyPi=PendingIntent.getBroadcast(c,0x4A5848,daily,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 val next=LocalDate.now().plusDays(if(LocalTime.now().hour>=4)1 else 0).atTime(4,5).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
 val canExact=Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms()
 try{
  if(canExact)am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,dailyPi)
  else if(Build.VERSION.SDK_INT>=23)am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,dailyPi)
  else am.set(AlarmManager.RTC_WAKEUP,next,dailyPi)
 }catch(_:SecurityException){
  try{ if(Build.VERSION.SDK_INT>=23)am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,dailyPi) else am.set(AlarmManager.RTC_WAKEUP,next,dailyPi) }catch(_:Exception){}
 }
 val now=ZonedDateTime.now(); val today=now.toLocalDate()
 // 重新创建未来三周的单课提醒，触发后由广播滚动补排。
 val prefs=c.getSharedPreferences("scheduled_alerts",0)
  prefs.getStringSet("ids", emptySet()).orEmpty().forEach { value -> runCatching { val id=value.toInt(); val old=Intent(c,Alerts::class.java).setAction("edu.fjjxu.hub.ALERT.$id");am.cancel(PendingIntent.getBroadcast(c,id,old,PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)) } }
 val scheduled=mutableSetOf<String>()

 var nextAt=Long.MAX_VALUE; var nextLabel=""; var exactUsed=false
 fun schedule(code:Int,intent:Intent,z:ZonedDateTime){
  scheduled+=code.toString()
  val atMs=z.toInstant().toEpochMilli()
  if(atMs<nextAt){nextAt=atMs;nextLabel=(intent.getStringExtra("title")?:"")+" · "+z.toLocalDateTime().toString().replace('T',' ').take(16)}
  val pi=PendingIntent.getBroadcast(c,code,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  // 系统允许精确闹钟（API<31 或已授予 SCHEDULE_EXACT_ALARM）时使用 setExactAndAllowWhileIdle，Doze 下也能准点触发；
  // 未授权时退回 setAndAllowWhileIdle 作为兜底，设置页会提示用户去开启权限。
  if(canExact){
   try{ am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,atMs,pi); exactUsed=true; return }
   catch(_:SecurityException){}
  }
  try{ if(Build.VERSION.SDK_INT>=23)am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,atMs,pi) else am.set(AlarmManager.RTC_WAKEUP,atMs,pi) }catch(_:Exception){}
 }

 for(offset in 0..6){
  val d=today.plusDays(offset.toLong())
  // 与课表/小组件一致：按「当前学期（activeTerm 优先）」取当天的课，而不是只按日期区间硬匹配
  val term=p.currentTerm(d)
  for(l in term.on(d)){
   val startRaw=times.getOrElse(l.first-1){times.last()}; val endRaw=times.getOrElse(l.last-1){times.last()}
   val start=LocalTime.parse(startRaw.substringBefore('-')); val end=LocalTime.parse(endRaw.substringAfter('-'))
   val timings=mutableListOf<Triple<String,String,LocalTime>>()
   val courseText="${l.name}${if(l.room.isNotBlank())" · "+l.room else ""} · ${startRaw.substringBefore('-')}-${endRaw.substringAfter('-')}"
   // 上课提前提醒：p.minutes 为提前分钟数，0 表示“立即”（准点上课提醒）
   if(p.enabled&&p.start){
    val lead=p.minutes.coerceAtLeast(0)
    val title=if(lead>0)"上课提醒：距离第${cnNum(l.first)}节上课还有${lead}分钟" else "上课提醒：第${cnNum(l.first)}节开始上课"
    timings+=Triple(title,courseText,start.minusMinutes(lead.toLong()))
   }
   // 下课提醒：endMinutes 为提前分钟数，0 表示“立即”（准点下课提醒）
   if(p.enabled&&p.end){
    val lead=p.endMinutes.coerceAtLeast(0)
    val title=if(lead>0)"下课提醒：距离第${cnNum(l.last)}节下课还有${lead}分钟" else "下课提醒：第${cnNum(l.last)}节已下课，放松下眼睛吧"
    timings+=Triple(title,courseText,end.minusMinutes(lead.toLong()))
   }
   for((titleText,bodyText,at) in timings){
    val z=d.atTime(at).atZone(ZoneId.systemDefault())
    if(z.isBefore(now.plusSeconds(5)))continue
    val code=("${l.id}|$d|$titleText").hashCode()
    val intent=Intent(c,Alerts::class.java).setAction("edu.fjjxu.hub.ALERT.$code").putExtra("title",titleText).putExtra("body",bodyText).putExtra("date",d.toString()).putExtra("lesson",l.id)
    schedule(code,intent,z)
   }
  }
 }

 // 晚间汇总：不受当天是否落在学期日期范围内影响（与 iOS 一致，按 currentTerm 计算明天的课）
 if(p.enabled&&p.summary){
  val parts=p.summaryTime.split(":")
  val sh=parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0,23)?:21
  val sm=parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0,59)?:0
  for(offset in 0..6){
   val d=today.plusDays(offset.toLong())
   val z=d.atTime(sh,sm).atZone(ZoneId.systemDefault())
   if(z.isBefore(now.plusSeconds(5)))continue
   val tomorrow=d.plusDays(1)
   val nextList=p.on(tomorrow)
   if(nextList.isEmpty())continue
   val lines=nextList.take(4).map{l-> val st=times.getOrElse(l.first-1){""}.substringBefore('-'); st+" "+l.name+(if(l.room.isNotBlank())" · "+l.room else "")}
   var bodyText=lines.joinToString("\n")
   if(nextList.size>4)bodyText+="\n等 ${nextList.size} 门课"
   val code=("summary|$d").hashCode()
   val intent=Intent(c,Alerts::class.java).setAction("edu.fjjxu.hub.ALERT.$code").putExtra("title","明天有 ${nextList.size} 门课").putExtra("body",bodyText).putExtra("date",tomorrow.toString())
   schedule(code,intent,z)
  }
 }
 prefs.edit().putStringSet("ids",scheduled)
  .putInt("count",scheduled.size)
  .putString("next",if(nextAt==Long.MAX_VALUE) "" else nextLabel)
  .putBoolean("exact",exactUsed)
  .apply()
 runCatching{KeepAliveService.updateNotification(c)}
}

/** 立即发一条测试通知，用来确认通知渠道与权限是否正常。 */
fun sendTestNotification(c:Context){
 ensureChannels(c)
 val p=PlanStore.load(c)
 val channel=channelFor(p.sound)
 val nm=c.getSystemService(NotificationManager::class.java)
 val intent=Intent(c,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
 val pi=PendingIntent.getActivity(c,999001,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 val text="这是一条来自江夏校园通的测试通知，说明通知渠道工作正常。"
 nm.notify(999001,NotificationCompat.Builder(c,channel)
  .setSmallIcon(android.R.drawable.ic_dialog_info)
  .setContentTitle("测试通知")
  .setContentText(text)
  .setStyle(NotificationCompat.BigTextStyle().bigText(text))
  .setContentIntent(pi)
  .setAutoCancel(true)
  .build())
}

/** 调试用：在指定秒数后排一条测试通知，返回排程结果信息（精确/近似、触发时刻、通知权限）。 */
fun scheduleDebugNotification(c:Context,seconds:Long,title:String,body:String):String{
 ensureChannels(c)
 val am=c.getSystemService(AlarmManager::class.java)
 val canExact=Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms()
 val trigger=System.currentTimeMillis()+seconds*1000L
 val fmt=java.text.SimpleDateFormat("HH:mm:ss",Locale.CHINA)
 val code=("debug|$trigger").hashCode()
 val intent=Intent(c,Alerts::class.java).setAction("edu.fjjxu.hub.ALERT.$code")
  .putExtra("title",title).putExtra("body",body)
  .putExtra("date",LocalDate.now().toString()).putExtra("lesson","debug")
 val pi=PendingIntent.getBroadcast(c,code,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 var usedExact=false
 if(canExact){
  try{ am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,trigger,pi); usedExact=true }catch(_:SecurityException){ usedExact=false }
 }
 if(!usedExact){
  try{ if(Build.VERSION.SDK_INT>=23)am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,trigger,pi) else am.set(AlarmManager.RTC_WAKEUP,trigger,pi) }catch(_:Exception){}
 }
 val notifOk=Build.VERSION.SDK_INT<33||c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED
 return "已排程 ${fmt.format(java.util.Date(trigger))} · ${if(usedExact)"精确闹钟" else "近似闹钟"} · 通知权限${if(notifOk)"已允许" else "未允许"}"
}

private fun cnNum(n:Int):String=listOf("零","一","二","三","四","五","六","七","八","九","十","十一","十二","十三").getOrElse(n){n.toString()}
