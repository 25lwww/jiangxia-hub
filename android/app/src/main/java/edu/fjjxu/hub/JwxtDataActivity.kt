package edu.fjjxu.hub

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class JwxtDataColors(val bg:Color,val surface:Color,val fg:Color,val secondary:Color,val accent:Color,val danger:Color)

fun openJwxtData(context:android.content.Context,mode:String){
    context.startActivity(Intent(context,JwxtDataActivity::class.java).putExtra("mode",mode).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** 教务成绩查询 / 考试安排。 */
class JwxtDataActivity:HapticActivity(){
    override fun onCreate(savedInstanceState:Bundle?){
        enableEdgeToEdge();super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true){override fun handleOnBackPressed(){finish()}})
        val mode=intent.getStringExtra("mode")?:"grades"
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
            MaterialTheme(colorScheme=scheme){
                HubInteractionFeedback{JwxtDataScreen(mode,colors,onBack={finish()})}
            }
        }
    }
}

@Composable private fun JwxtDataScreen(mode:String,colors:JwxtDataColors,onBack:()->Unit){
    val context=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    var loading by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var grades by remember{mutableStateOf<List<JwxtApi.Grade>>(emptyList())}
    var exams by remember{mutableStateOf<List<JwxtApi.Exam>>(emptyList())}
    var term by remember{mutableStateOf(PlanStore.load(context).currentTerm())}
    val title=if(mode=="exams")"考试安排" else "成绩查询"

    fun load(){
        if(loading)return
        loading=true;message="正在查询…"
        val t=term
        scope.launch{
            if(mode=="exams"){
                when(val r=withContext(Dispatchers.IO){JwxtApi.fetchExams(context,t)}){
                    is JwxtApi.ApiResult.Ok->{exams=r.data;message=if(r.data.isEmpty())"暂无考试安排" else ""}
                    JwxtApi.ApiResult.Expired->message="教务登录已失效，自动登录未成功，请先打开教务系统重新登录"
                    is JwxtApi.ApiResult.Error->message="查询失败：${r.message}"
                }
            }else{
                when(val r=withContext(Dispatchers.IO){JwxtApi.fetchGrades(context,t)}){
                    is JwxtApi.ApiResult.Ok->{grades=r.data;message=if(r.data.isEmpty())"暂无成绩" else ""}
                    JwxtApi.ApiResult.Expired->message="教务登录已失效，自动登录未成功，请先打开教务系统重新登录"
                    is JwxtApi.ApiResult.Error->message="查询失败：${r.message}"
                }
            }
            loading=false
        }
    }
    LaunchedEffect(mode){term=PlanStore.load(context).currentTerm();load()}

    Column(Modifier.fillMaxSize().background(colors.bg).windowInsetsPadding(WindowInsets.safeDrawing)){
        Row(Modifier.fillMaxWidth().padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically){
            TextButton(onClick=onBack){Text("返回",color=colors.accent)}
            Text(title,Modifier.weight(1f),fontSize=18.sp,fontWeight=FontWeight.SemiBold,color=colors.fg)
            TextButton(onClick={load()},enabled=!loading){Text("刷新",color=colors.accent)}
        }
        Text("${term.title} · 数据来自正方教务（${if(mode=="exams")"考试查询" else "成绩查询"}）",fontSize=11.sp,color=colors.secondary,modifier=Modifier.padding(horizontal=16.dp))
        if(loading)LinearProgressIndicator(Modifier.fillMaxWidth().padding(top=6.dp),color=colors.accent)
        if(message.isNotBlank()){
            Text(message,Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp),fontSize=12.sp,
                color=if(message.startsWith("查询失败")||message.contains("失效"))colors.danger else colors.secondary)
            if(message.contains("失效")){
                TextButton(onClick={context.startActivity(Intent(context,JwxtToolActivity::class.java).putExtra("name","教务系统").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}){
                    Text("去教务系统重新登录",color=colors.accent)
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=14.dp).padding(bottom=20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            if(mode=="exams"){
                exams.forEach{exam->ExamCard(exam,colors)}
            }else{
                grades.forEach{grade->GradeCard(grade,colors)}
            }
        }
    }
}

@Composable private fun GradeCard(g:JwxtApi.Grade,colors:JwxtDataColors){
    Surface(shape=RoundedCornerShape(14.dp),color=colors.surface,tonalElevation=1.dp,modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Row(verticalAlignment=Alignment.Top){
                Text(g.title,Modifier.weight(1f),fontSize=14.sp,fontWeight=FontWeight.SemiBold,color=colors.fg,maxLines=2,overflow=TextOverflow.Ellipsis)
                Spacer(Modifier.width(8.dp))
                Text(g.score.ifBlank{"--"},fontSize=20.sp,fontWeight=FontWeight.Bold,color=colors.accent)
            }
            val meta=listOf("学分 ${g.credit.ifBlank{"--"}}","绩点 ${g.gpa.ifBlank{"--"}}",if(g.teacher.isNotBlank())"教师 ${g.teacher}" else "",g.time).filter{it.isNotBlank()}.joinToString(" · ")
            if(meta.isNotBlank())Text(meta,fontSize=11.sp,color=colors.secondary)
        }
    }
}

@Composable private fun ExamCard(e:JwxtApi.Exam,colors:JwxtDataColors){
    Surface(shape=RoundedCornerShape(14.dp),color=colors.surface,tonalElevation=1.dp,modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
            Text(e.title,fontSize=14.sp,fontWeight=FontWeight.SemiBold,color=colors.fg,maxLines=2,overflow=TextOverflow.Ellipsis)
            if(e.time.isNotBlank())Text("时间：${e.time}",fontSize=12.sp,color=colors.fg)
            val place=listOf(if(e.location.isNotBlank())"地点 ${e.location}" else "",if(e.seat.isNotBlank())"座位 ${e.seat}" else "").filter{it.isNotBlank()}.joinToString(" · ")
            if(place.isNotBlank())Text(place,fontSize=12.sp,color=colors.fg)
            val meta=listOf(e.examName,if(e.teacher.isNotBlank())"教师 ${e.teacher}" else "",e.note).filter{it.isNotBlank()}.joinToString(" · ")
            if(meta.isNotBlank())Text(meta,fontSize=11.sp,color=colors.secondary)
        }
    }
}
