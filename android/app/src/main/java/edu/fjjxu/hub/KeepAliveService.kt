package edu.fjjxu.hub

import android.app.*
import android.content.*
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

/**
 * 后台常驻服务（参考 GKD 的 specialUse 前台服务策略）：
 * 只维持一条低优先级常驻通知，不做轮询、不持 WakeLock，静默低耗电。
 */
class KeepAliveService:Service(){
 override fun onBind(intent:Intent?):IBinder?=null

 override fun onCreate(){
  super.onCreate()
  running=true
  ensureChannel(this)
  startForeground(NOTIFY_ID,buildNotification(this))
 }

 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
  if(intent?.action==ACTION_STOP){stopSelf();return START_NOT_STICKY}
  return START_STICKY
 }

 override fun onDestroy(){running=false;super.onDestroy()}

 companion object{
  const val CHANNEL_ID="hub_keep_alive"
  const val NOTIFY_ID=8801
  const val ACTION_STOP="edu.fjjxu.hub.KEEPALIVE_STOP"
  const val PREF="hub_keepalive"
  const val KEY_ENABLED="enabled"
  @Volatile var running=false

  private fun buildNotification(c:Context):Notification{
   val open=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   val stop=PendingIntent.getService(c,1,Intent(c,KeepAliveService::class.java).setAction(ACTION_STOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   val lessons=runCatching{PlanStore.load(c).on(java.time.LocalDate.now())}.getOrDefault(emptyList())
   val now=java.time.LocalTime.now()
   val text=when{
    lessons.isEmpty()->"今天没有课，时间由你把握"
    else->{
     val remaining=lessons.count{ l->
      runCatching{
       val raw=times.getOrElse(l.first-1){times.last()}
       java.time.LocalTime.parse(raw.substringBefore('-')).isAfter(now)
      }.getOrDefault(false)
     }
     when{ remaining<=0->"课都上完了，好好休息一下吧"; else->"还剩 $remaining 节课" }
    }
   }
   return NotificationCompat.Builder(c,CHANNEL_ID)
    .setSmallIcon(android.R.drawable.ic_menu_info_details)
    .setContentTitle("江夏校园通 · 后台运行中")
    .setContentText(text)
    .setOngoing(true)
    .setShowWhen(false)
    .setPriority(NotificationCompat.PRIORITY_LOW)
    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
    .setContentIntent(open)
    .addAction(0,"停止",stop)
    .build()
  }

  /** 课程数据变化/重排时刷新常驻通知里的“今天有 X 门课”。 */
  fun updateNotification(c:Context){
   if(!running)return
   runCatching{
    ensureChannel(c)
    c.getSystemService(NotificationManager::class.java).notify(NOTIFY_ID,buildNotification(c))
   }
  }

  fun ensureChannel(c:Context){
   if(Build.VERSION.SDK_INT<26)return
   val nm=c.getSystemService(NotificationManager::class.java)
   if(nm.getNotificationChannel(CHANNEL_ID)==null) nm.createNotificationChannel(NotificationChannel(CHANNEL_ID,"后台常驻通知",NotificationManager.IMPORTANCE_LOW).apply{
    description="后台常驻通知（静默、低耗电）"
    setSound(null,null)
    enableVibration(false)
    setShowBadge(false)
   })
  }

  fun enabled(c:Context):Boolean=c.getSharedPreferences(PREF,0).getBoolean(KEY_ENABLED,false)
  fun setEnabled(c:Context,on:Boolean){c.getSharedPreferences(PREF,0).edit().putBoolean(KEY_ENABLED,on).apply()}

  fun start(c:Context){
   setEnabled(c,true)
   ensureChannel(c)
   runCatching{
    val i=Intent(c,KeepAliveService::class.java)
    if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i) else c.startService(i)
   }
  }

  fun stop(c:Context){
   setEnabled(c,false)
   runCatching{c.stopService(Intent(c,KeepAliveService::class.java))}
  }
 }
}
