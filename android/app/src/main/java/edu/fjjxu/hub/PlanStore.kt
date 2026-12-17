package edu.fjjxu.hub

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.time.LocalDate

object PlanStore {
    private val json=Json { ignoreUnknownKeys=true; encodeDefaults=true }
    fun load(c:Context):Plan = runCatching { json.decodeFromString<Plan>(c.getSharedPreferences("plan",0).getString("data","")!!) }.getOrElse { Plan() }.let{ p -> if(p.terms.any{it.count!=25}) p.copy(terms=p.terms.map{it.copy(count=25)}) else p }
    fun save(c:Context,p:Plan) {
        c.getSharedPreferences("plan",0).edit().putString("data",json.encodeToString(p)).apply()
        Thread({ reschedule(c); refreshWidgets(c) },"hub-plan-save").start()
    }
    fun export(p:Plan)=json.encodeToString(p)
    fun parse(s:String)=json.decodeFromString<Plan>(s)
}

fun openJwxt(c:Context) {
    val i=Intent(c,JwxtActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    c.startActivity(i)
}

/** Loads the saved plan and resolves the term to show without discarding a user's explicit term selection. */
fun displayPlan(c:Context):Plan{
    val loaded=PlanStore.load(c)
    val now=LocalDate.now()
    val active=loaded.activeTerm.takeIf{t->loaded.terms.any{it.title==t}}
        ?: loaded.terms.firstOrNull{val s=it.firstMonday();!now.isBefore(s)&&now.isBefore(s.plusWeeks(it.count.toLong()))}?.title
        ?: loaded.terms.first().title
    return loaded.copy(activeTerm=active)
}
