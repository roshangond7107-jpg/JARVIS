package com.jarvis.assistant.ui
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.*

private val NC = Color(0xFF63DDF2)
private val NP = Color(0xFF172331)
private val NT = Color(0xFFEAF4FA)

@Composable
fun NeetScientificCalculatorDialog(onDismiss: () -> Unit) {
 var input by remember { mutableStateOf("") }
 var output by remember { mutableStateOf("0") }
 var err by remember { mutableStateOf("") }
 var deg by remember { mutableStateOf(true) }
 var tab by remember { mutableStateOf("SCI") }
 AlertDialog(onDismissRequest=onDismiss,title={Text("NEET SCIENTIFIC CALCULATOR",color=NT,fontSize=14.sp,fontWeight=FontWeight.Bold)},text={
  Column(Modifier.fillMaxWidth().heightIn(max=590.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
   Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) { listOf("SCI","CONSTANTS","FORMULAS").forEach { t -> Surface(onClick={tab=t},color=if(tab==t) Color(0xFF174456) else NP,shape=RoundedCornerShape(7.dp)){Text(t,Modifier.padding(9.dp),color=NC,fontSize=9.sp)} } }
   if(tab=="SCI") {
    Surface(color=Color(0xFF08111B),shape=RoundedCornerShape(9.dp)){Column(Modifier.fillMaxWidth().padding(10.dp),horizontalAlignment=Alignment.End){Text(input,color=Color.LightGray,fontSize=12.sp);Text(output,color=NT,fontSize=25.sp);if(err.isNotEmpty()) Text(err,color=Color(0xFFFF9999),fontSize=10.sp)}}
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){ listOf(if(deg)"DEG" else "RAD","AC","⌫").forEach { k -> Surface(onClick={when(k){"DEG"->deg=true;"RAD"->deg=false;"AC"->{input="";output="0";err=""};"⌫"->input=input.dropLast(1)}},color=NP,shape=RoundedCornerShape(6.dp)){Text(k,Modifier.padding(8.dp),color=NC,fontSize=10.sp)} } }
    listOf(listOf("7","8","9","÷","sin"),listOf("4","5","6","×","cos"),listOf("1","2","3","−","tan"),listOf("0",".","(",")","+"),listOf("π","√","x²","^","log"),listOf("ln","e","!","Ans","=")).forEach { row ->
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){row.forEach { k -> Surface(Modifier.weight(1f).height(39.dp).clickable {
      err=""
      when(k){"="->runCatching{val v=NEParser(input,deg).parse();require(v.isFinite());output=fmt(v);input=v.toString()}.onFailure{err=it.message?:"Invalid expression"}
       "π"->input+="pi";"√"->input+="sqrt("; "sin","cos","tan","log","ln"->input+=k+"("; "x²"->input+="^2";"÷"->input+="/";"×"->input+="*";"−"->input+="-";"Ans"->input+=output;else->input+=k}
     },color=if(k=="=") Color(0xFF174456) else NP,shape=RoundedCornerShape(6.dp)){Box(contentAlignment=Alignment.Center){Text(k,color=if(k=="=")NC else NT,fontSize=12.sp,fontWeight=FontWeight.SemiBold)}}} }
    }
    Text("Supports brackets, powers, factorial, trig, inverse trig, square root, log, ln and scientific notation.",color=Color(0xFF8293A8),fontSize=9.sp)
   } else if(tab=="CONSTANTS") {
    val values=listOf("π" to "3.141592653589793","e" to "2.718281828459045","c speed of light" to "299792458","h Planck" to "6.62607015e-34","NA Avogadro" to "6.02214076e23","R gas constant" to "8.314462618","kB Boltzmann" to "1.380649e-23","G gravitation" to "6.67430e-11","g standard gravity" to "9.80665","electron charge" to "1.602176634e-19","electron mass" to "9.1093837e-31","proton mass" to "1.6726219e-27","epsilon zero" to "8.8541878128e-12")
    Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){values.forEach{(n,v)->Row(Modifier.fillMaxWidth().background(NP,RoundedCornerShape(6.dp)).clickable{input+=v;tab="SCI"}.padding(8.dp),horizontalArrangement=Arrangement.SpaceBetween){Text(n,color=NT,fontSize=10.sp);Text(v,color=NC,fontSize=9.sp)}}}
   } else {
    val data=listOf("PHYSICS" to listOf("v = u + at","s = ut + ½at²","F = ma","W = Fs cosθ","P = W/t","KE = ½mv²","PE = mgh","V = IR","P = VI","Q = mcΔT","λ = h/p","E = mc²"),"CHEMISTRY" to listOf("M = moles / volume (L)","M₁V₁ = M₂V₂","pH = −log₁₀[H⁺]","pOH = −log₁₀[OH⁻]","pH + pOH = 14 at 25°C","PV = nRT","q = mcΔT","moles = mass / molar mass","Kp = Kc(RT)^Δn"),"BIOLOGY" to listOf("Magnification = image / actual size","Population density = individuals / area","Hardy–Weinberg: p + q = 1","p² + 2pq + q² = 1"))
    Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){data.forEach{(n,fs)->Text(n,color=NC,fontSize=10.sp,fontWeight=FontWeight.Bold);fs.forEach{f->Text(f,Modifier.fillMaxWidth().background(NP,RoundedCornerShape(6.dp)).padding(8.dp),color=NT,fontSize=11.sp)}}}
    Text("Formula reference: verify units and conditions before substitution.",color=Color(0xFF8293A8),fontSize=9.sp)
   }
  }
 },confirmButton={TextButton(onClick=onDismiss){Text("CLOSE",color=NC)}},containerColor=Color(0xFF0B121C),titleContentColor=NT,textContentColor=NT)
}
private fun fmt(v:Double)=if(abs(v)>=1e9||(abs(v)<=1e-6&&v!=0.0))String.format(Locale.US,"%.8e",v) else String.format(Locale.US,"%.10g",v)
private class NEParser(val s:String,val deg:Boolean){
 var p=0
 fun parse():Double{val v=expr();ws();require(p==s.length){"Unexpected input"};return v}
 fun expr():Double{var v=term();while(true){ws();v=when{eat('+')->v+term();eat('-')->v-term();else->return v}}}
 fun term():Double{var v=power();while(true){ws();v=when{eat('*')->v*power();eat('/')->v/power();eat('%')->v%power();p<s.length&&(s[p]=='('||s[p].isLetter()||s[p]=='π')->v*power();else->return v}}}
 fun power():Double{val v=unary();ws();return if(eat('^'))v.pow(power())else v}
 fun unary():Double{ws();if(eat('+'))return unary();if(eat('-'))return -unary();var v=primary();ws();while(eat('!')){require(v>=0&&v<=170&&v%1.0==0.0){"Factorial needs integer 0–170"};var f=1.0;for(i in 2..v.toInt())f*=i;v=f};return v}
 fun primary():Double{ws();if(eat('(')){val v=expr();ws();require(eat(')')){"Missing )"};return v};if(p<s.length&&(s[p].isDigit()||s[p]=='.'))return number()
  val st=p;while(p<s.length&&(s[p].isLetter()||s[p]=='π'))p++;require(p>st){"Expected value"};val n=s.substring(st,p).lowercase(Locale.ROOT)
  when(n){"pi","π"->return PI;"e"->return Math.E;"c"->return 299792458.0;"h"->return 6.62607015e-34;"na"->return 6.02214076e23;"r"->return 8.314462618;"g"->return 9.80665;"kb"->return 1.380649e-23;"me"->return 9.1093837e-31;"mp"->return 1.6726219e-27}
  ws();require(eat('(')){"Use $n(value)"};val x=expr();ws();require(eat(')')){"Missing )"};val a=if(deg)Math.toRadians(x)else x
  return when(n){"sqrt"->sqrt(x);"abs"->abs(x);"sin"->sin(a);"cos"->cos(a);"tan"->tan(a);"asin"->asin(x).let{if(deg)Math.toDegrees(it)else it};"acos"->acos(x).let{if(deg)Math.toDegrees(it)else it};"atan"->atan(x).let{if(deg)Math.toDegrees(it)else it};"log","log10"->log10(x);"ln"->ln(x);"exp"->exp(x);"floor"->floor(x);"ceil"->ceil(x);else->error("Unknown function $n")}
 }
 fun number():Double{val st=p;while(p<s.length&&(s[p].isDigit()||s[p]=='.'))p++;if(p<s.length&&(s[p]=='e'||s[p]=='E')){p++;if(p<s.length&&(s[p]=='+'||s[p]=='-'))p++;while(p<s.length&&s[p].isDigit())p++};return s.substring(st,p).toDouble()}
 fun eat(c:Char):Boolean{if(p<s.length&&s[p]==c){p++;return true};return false}
 fun ws(){while(p<s.length&&s[p].isWhitespace())p++}
}
