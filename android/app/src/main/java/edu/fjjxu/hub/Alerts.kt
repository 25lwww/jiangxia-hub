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
  val title=intent.getStringExtra("title")?:"课程提醒"
  val body=intent.getStringExtra("body")?:"课程即将开始"
  val day=intent.getStringExtra("date")?:LocalDate.now().toString()
  val lesson=intent.getStringExtra("lesson")?:""
  val go=Intent(context,MainActivity::class.java).putExtra("date",day).putExtra("lesson",lesson).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
  val pi=PendingIntent.getActivity(context,lesson.hashCode(),go,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val p=PlanStore.load(context)
  val channel=when(p.sound){1->"classes_vibrate";2->"classes_silent";else->"classes"}
  val nm=context.getSystemService(NotificationManager::class.java)
  if(Build.VERSION.SDK_INT>=26){
   if(nm.getNotificationChannel(channel)==null){val importance=if(p.sound==2)NotificationManager.IMPORTANCE_LOW else NotificationManager.IMPORTANCE_DEFAULT; val c=NotificationChannel(channel,"课程提醒",importance);if(p.sound==1)c.enableVibration(true);if(p.sound==2)c.setSound(null,null);nm.createNotificationChannel(c)}
  }
  nm.notify(lesson.hashCode(),NotificationCompat.Builder(context,channel).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(body).setStyle(NotificationCompat.BigTextStyle().bigText(body)).setContentIntent(pi).setAutoCancel(true).build())
  reschedule(context)
 }
}

class BootReceiver:BroadcastReceiver(){ override fun onReceive(context:Context,intent:Intent){reschedule(context)} }

fun reschedule(c:Context){
 val p=PlanStore.load(c); val am=c.getSystemService(AlarmManager::class.java)
 // 每日刷新未来排程窗口，防止超过预先排程日期后提醒中断。
 val daily=Intent(c,Alerts::class.java).setAction("edu.fjjxu.hub.ALERT.REPLAN")
 val dailyPi=PendingIntent.getBroadcast(c,0x4A5848,daily,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 val next=LocalDate.now().plusDays(if(LocalTime.now().hour>=4)1 else 0).atTime(4,5).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
 try{if(Build.VERSION.SDK_INT>=23)am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,dailyPi) else am.set(AlarmManager.RTC_WAKEUP,next,dailyPi)}catch(_:Exception){}
 val now=ZonedDateTime.now(); val today=now.toLocalDate()
 // 重新创建未来三周的单课提醒，触发后由广播滚动补排。
 val prefs=c.getSharedPreferences("scheduled_alerts",0)
  prefs.getStringSet("ids", emptySet()).orEmpty().forEach { value -> runCatching { val id=value.toInt(); val old=Intent(c,Alerts::class.java).setAction("edu.fjjxu.hub.ALERT.$id");am.cancel(PendingIntent.getBroadcast(c,id,old,PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)) } }
 val scheduled=mutableSetOf<String>()
 for(offset in 0..21){
  val d=today.plusDays(offset.toLong()); val term=p.terms.firstOrNull { val start=runCatching{LocalDate.parse(it.start)}.getOrDefault(today);!d.isBefore(start)&&d.isBefore(start.plusWeeks(it.count.toLong())) } ?:continue
  for(l in term.on(d)){
   val startRaw=times.getOrElse(l.first-1){times.last()}; val endRaw=times.getOrElse(l.last-1){times.last()}
   val start=LocalTime.parse(startRaw.substringBefore('-')); val end=LocalTime.parse(endRaw.substringAfter('-'))
   val timings=mutableListOf<Triple<String,LocalTime,String>>()
   if(p.enabled)timings+=Triple("课前${p.minutes}分钟",start.minusMinutes(p.minutes.toLong()),"${l.name} · ${l.room}")
   if(p.enabled&&p.start)timings+=Triple("${l.name} · ${l.room}",start,"${l.name} · ${l.room}")
   if(p.end)timings+=Triple("${l.name} 下课",end,"${l.name} · ${l.room}")
   for((label,at,bodyText) in timings){
    val z=d.atTime(at).atZone(ZoneId.systemDefault())
    if(z.isBefore(now.plusSeconds(5)))continue
    val code=("${l.id}|$d|$label").hashCode()
    val intent=Intent(c,Alerts::class.java).setAction("edu.fjjxu.hub.ALERT.$code").putExtra("title",label).putExtra("body","$bodyText · ${at.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm",Locale.CHINA))}").putExtra("date",d.toString()).putExtra("lesson",l.id)
    scheduled+=code.toString()
    val pi=PendingIntent.getBroadcast(c,code,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val exact=p.strong&&Build.VERSION.SDK_INT>=31&&am.canScheduleExactAlarms()
    try { if(exact)am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,z.toInstant().toEpochMilli(),pi) else if(Build.VERSION.SDK_INT>=23)am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,z.toInstant().toEpochMilli(),pi) else am.set(AlarmManager.RTC_WAKEUP,z.toInstant().toEpochMilli(),pi) } catch(_:SecurityException) { am.set(AlarmManager.RTC_WAKEUP,z.toInstant().toEpochMilli(),pi) }
 }
   // 晚间汇总：开启「课程提醒」且打开「前晚汇总」后，按设置的时间提示明天有几门课、第一节是什么课（与 iOS 端一致）
   if(p.enabled&&p.summary){
    val tomorrow=d.plusDays(1)
    val parts=p.summaryTime.split(":")
    val sh=parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0,23)?:21
    val sm=parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0,59)?:0
    val z=d.atTime(sh,sm).atZone(ZoneId.systemDefault())
    if(!z.isBefore(now.plusSeconds(5))){
     val nextTerm=p.terms.firstOrNull{ val s=runCatching{LocalDate.parse(it.start)}.getOrDefault(today); !tomorrow.isBefore(s)&&tomorrow.isBefore(s.plusWeeks(it.count.toLong())) }
     val nextList=nextTerm?.on(tomorrow).orEmpty()
     if(nextList.isNotEmpty()){
      val lines=nextList.take(4).map{l-> val st=times.getOrElse(l.first-1){""}.substringBefore('-'); st+" "+l.name+(if(l.room.isNotBlank())" · "+l.room else "")}
      var bodyText=lines.joinToString("\n")
      if(nextList.size>4)bodyText+="\n等 ${nextList.size} 门课"
      val code=("summary|$d").hashCode()
      val intent=Intent(c,Alerts::class.java).setAction("edu.fjjxu.hub.ALERT.$code").putExtra("title","明天有 ${nextList.size} 门课").putExtra("body",bodyText).putExtra("date",tomorrow.toString())
      scheduled+=code.toString()
      val pi=PendingIntent.getBroadcast(c,code,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
      val exact=p.strong&&Build.VERSION.SDK_INT>=31&&am.canScheduleExactAlarms()
      try { if(exact)am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,z.toInstant().toEpochMilli(),pi) else if(Build.VERSION.SDK_INT>=23)am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,z.toInstant().toEpochMilli(),pi) else am.set(AlarmManager.RTC_WAKEUP,z.toInstant().toEpochMilli(),pi) } catch(_:SecurityException) { am.set(AlarmManager.RTC_WAKEUP,z.toInstant().toEpochMilli(),pi) }
     }
    }
   }
 }
 prefs.edit().putStringSet("ids",scheduled).apply()
}
}
