package edu.fjjxu.hub

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private fun cipher(pass:CharArray,salt:ByteArray,nonce:ByteArray,mode:Int):Cipher {
 val spec=PBEKeySpec(pass,salt,240_000,256)
 val raw=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
 val c=Cipher.getInstance("AES/GCM/NoPadding")
 c.init(mode,SecretKeySpec(raw,"AES"),GCMParameterSpec(128,nonce));raw.fill(0);spec.clearPassword();return c
}
private fun exportEncrypted(text:String,pass:String):ByteArray {
 require(pass.length>=8){"备份密码至少8位"};val r=SecureRandom();val salt=ByteArray(16).also(r::nextBytes);val nonce=ByteArray(12).also(r::nextBytes);val encrypted=cipher(pass.toCharArray(),salt,nonce,Cipher.ENCRYPT_MODE).doFinal(text.toByteArray(Charsets.UTF_8))
 return "JXH1".toByteArray()+salt+nonce+encrypted
}
private fun importEncrypted(bytes:ByteArray,pass:String):String {
 require(bytes.size>32&&String(bytes,0,4)=="JXH1"){"不是江夏校园通备份文件"};val salt=bytes.copyOfRange(4,20);val nonce=bytes.copyOfRange(20,32);return cipher(pass.toCharArray(),salt,nonce,Cipher.DECRYPT_MODE).doFinal(bytes.copyOfRange(32,bytes.size)).toString(Charsets.UTF_8)
}

@Composable fun BackupPanel(p:Plan,apply:(Plan)->Unit){
 val c= LocalContext.current; var pass by remember{mutableStateOf("")};var message by remember{mutableStateOf("")};var incoming by remember{mutableStateOf<Plan?>(null)}
 val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri:Uri?->if(uri!=null)runCatching{c.contentResolver.openOutputStream(uri)!!.use{it.write(exportEncrypted(PlanStore.export(p),pass))};message="加密备份已导出"}.onFailure{message=it.message?:"导出失败"}}
 val open=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri:Uri?->if(uri!=null)runCatching{val b=c.contentResolver.openInputStream(uri)!!.use{it.readBytes()};incoming=PlanStore.parse(importEncrypted(b,pass));message="预览：备份中有 ${incoming!!.terms.sumOf{it.lessons.size}} 门课程；现有数据有 ${p.terms.sumOf{it.lessons.size}} 门"}.onFailure{message=it.message?:"密码错误或文件损坏"}}
 OutlinedTextField(pass,{pass=it},label={Text("备份密码（至少8位）")},singleLine=true,visualTransformation=PasswordVisualTransformation())
 androidx.compose.foundation.layout.Row { TextButton(onClick={if(pass.length>=8)save.launch("jiangxia-hub-backup.jxh") else message="备份密码至少8位"}){Text("加密导出")};TextButton(onClick={if(pass.isNotEmpty())open.launch(arrayOf("*/*")) else message="请输入备份密码"}){Text("选择备份导入")} }
 if(message.isNotEmpty())Text(message,style=MaterialTheme.typography.bodySmall)
 incoming?.let{backup->AlertDialog(onDismissRequest={incoming=null},title={Text("备份冲突预览")},text={Text("本地 ${p.terms.size} 个学期 / ${p.terms.sumOf{it.lessons.size}} 门课程\n备份 ${backup.terms.size} 个学期 / ${backup.terms.sumOf{it.lessons.size}} 门课程\n选择覆盖本地，或以学期名称合并（同名学期采用备份）。")},confirmButton={TextButton(onClick={apply(backup);incoming=null;message="备份已恢复（覆盖）"}){Text("全部覆盖")}},dismissButton={androidx.compose.foundation.layout.Row {TextButton(onClick={apply(p.copy(terms=(p.terms.filterNot{old->backup.terms.any{it.title==old.title}}+backup.terms)));incoming=null;message="备份已合并（同名学期采用备份）"}){Text("合并")};TextButton(onClick={incoming=null}){Text("取消")}}})}
}
