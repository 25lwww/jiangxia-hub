package edu.fjjxu.hub

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.app.PendingIntent
import android.content.*
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val labels=listOf("一","二","三","四","五","六","日")
private fun openPending(c:Context,date:LocalDate):PendingIntent {
 val i=Intent(c,MainActivity::class.java).putExtra("date",date.toString()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
 return PendingIntent.getActivity(c,date.toEpochDay().toInt(),i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}
private fun nav(c:Context,cls:Class<*>,id:Int,delta:Int):PendingIntent{
 val i=Intent(c,cls).setAction("edu.fjjxu.hub.widget.NAV").putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id).putExtra("delta",delta)
 i.data=android.net.Uri.parse("hub://widget/$id/$delta")
 return PendingIntent.getBroadcast(c,id*10+delta+5,i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}
private fun dateFor(c:Context,id:Int):LocalDate=runCatching{LocalDate.parse(c.getSharedPreferences("widgets",0).getString("date$id",LocalDate.now().toString()))}.getOrDefault(LocalDate.now())
private fun setDate(c:Context,id:Int,d:LocalDate){c.getSharedPreferences("widgets",0).edit().putString("date$id",d.toString()).putInt("page$id",0).apply()}
private fun plan(c:Context)=PlanStore.load(c)
private fun time(l:Lesson):String="${times.getOrElse(l.first-1){""}.substringBefore('-')}-${times.getOrElse(l.last-1){""}.substringAfter('-')}"

private fun resetPending(c:Context,id:Int):PendingIntent=PendingIntent.getBroadcast(c,id*10+9,Intent(c,DayWidget::class.java).setAction("edu.fjjxu.hub.widget.RESET").putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
private fun scheduleReset(c:Context,id:Int){c.getSystemService(AlarmManager::class.java)?.set(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+60_000,resetPending(c,id))}
private fun cancelReset(c:Context,id:Int){c.getSystemService(AlarmManager::class.java)?.cancel(resetPending(c,id))}

class DayWidget:AppWidgetProvider(){
 override fun onReceive(c:Context,i:Intent){
  super.onReceive(c,i)
  val id=i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1)
  if(i.action=="edu.fjjxu.hub.widget.RESET"){
   if(id>=0){setDate(c,id,LocalDate.now());update(c,AppWidgetManager.getInstance(c),intArrayOf(id))}
   return
  }
  if(i.action=="edu.fjjxu.hub.widget.NAV"){
   if(id>=0){val d=dateFor(c,id);val delta=i.getIntExtra("delta",0);when(delta){ -1->setDate(c,id,d.minusDays(1));1->setDate(c,id,d.plusDays(1));2->c.getSharedPreferences("widgets",0).edit().putInt("page$id",(c.getSharedPreferences("widgets",0).getInt("page$id",0)-1).coerceAtLeast(0)).apply();3->c.getSharedPreferences("widgets",0).edit().putInt("page$id",c.getSharedPreferences("widgets",0).getInt("page$id",0)+1).apply() };if(delta==-1||delta==1)scheduleReset(c,id);update(c,AppWidgetManager.getInstance(c),intArrayOf(id))}
  }
 }
 override fun onDeleted(c:Context,ids:IntArray){ids.forEach{cancelReset(c,it)};super.onDeleted(c,ids)}
 override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray)=update(c,m,ids)
 companion object { fun update(c:Context,m:AppWidgetManager,ids:IntArray){val p=plan(c);for(id in ids){val d=dateFor(c,id);val ls=p.on(d);val prefs=c.getSharedPreferences("widgets",0);val page=prefs.getInt("page$id",0).coerceAtMost((ls.size-1).coerceAtLeast(0));val rv=RemoteViews(c.packageName,R.layout.widget_day)
  rv.setTextViewText(R.id.date,"${d.monthValue}月${d.dayOfMonth}日 · ${if(d==LocalDate.now())"今天" else "当天"}有 ${ls.size} 门课");rv.setTextViewText(R.id.weekday,"星期${labels[d.dayOfWeek.value-1]}")
  val visible=ls.drop(page).take(2)
  val periodIds=listOf(R.id.period1,R.id.period2);val timeIds=listOf(R.id.time1,R.id.time2);val courseIds=listOf(R.id.course1,R.id.course2);val roomIds=listOf(R.id.room1,R.id.room2)
  for(idx in 0..1){
   val l=visible.getOrNull(idx)
   rv.setTextViewText(periodIds[idx],l?.let{"${it.first}-${it.last}"}?:"")
   rv.setTextViewText(timeIds[idx],l?.let{time(it)}?:"")
   rv.setTextViewText(courseIds[idx],l?.name.orEmpty())
   rv.setTextViewText(roomIds[idx],l?.room.orEmpty())
   listOf(periodIds[idx],timeIds[idx],courseIds[idx],roomIds[idx]).forEach{v->rv.setOnClickPendingIntent(v,openPending(c,d))}
  }
  rv.setTextViewText(R.id.prev,"‹");rv.setOnClickPendingIntent(R.id.prev,nav(c,DayWidget::class.java,id,-1));rv.setOnClickPendingIntent(R.id.next,nav(c,DayWidget::class.java,id,1));rv.setOnClickPendingIntent(R.id.up,nav(c,DayWidget::class.java,id,2));rv.setOnClickPendingIntent(R.id.down,nav(c,DayWidget::class.java,id,3))
  rv.setViewVisibility(R.id.up,if(page<=0)View.INVISIBLE else View.VISIBLE);rv.setViewVisibility(R.id.down,if(page+2>=ls.size)View.INVISIBLE else View.VISIBLE);rv.setOnClickPendingIntent(R.id.date,openPending(c,d));rv.setOnClickPendingIntent(R.id.weekday,openPending(c,d));m.updateAppWidget(id,rv)
 }} }
}

fun refreshWidgets(c:Context){val m=AppWidgetManager.getInstance(c);val ids=m.getAppWidgetIds(android.content.ComponentName(c,DayWidget::class.java));DayWidget.update(c,m,ids)}
