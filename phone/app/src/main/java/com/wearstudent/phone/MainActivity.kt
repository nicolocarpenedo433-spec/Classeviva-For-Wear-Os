package com.wearstudent.phone

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class Schermata(val label:String,val icona:String){
 HOME("Home","⌂"),TASK("Task","✓"),PDF("PDF","▤"),BIGLIETTINI("Note","✎"),POMODORO("Pomo","◷"),
 VERIFICHE("Verifiche","▦"),VOTI("Voti","★"),ORARIO("Orario","◴"),CERCA("Cerca","⌕"),WATCH("Watch","⌚")
}
class MainActivity:ComponentActivity(){override fun onCreate(s:Bundle?){super.onCreate(s);setContent{WearStudentTheme{App()}}}}

fun arr(o:JSONObject?,k:String):List<JSONObject>{val a=o?.optJSONArray(k)?:return emptyList();return (0 until a.length()).mapNotNull{a.optJSONObject(it)}}
fun str(o:JSONObject,vararg ks:String):String{for(k in ks){val v=o.optString(k);if(v.isNotBlank()&&v!="null")return v};return ""}
fun dataIt(s:String):String{return try{LocalDate.parse(s.take(10)).format(DateTimeFormatter.ofPattern("EEE d MMM",Locale.ITALIAN))}catch(e:Exception){s}}
fun giorniA(s:String):Long{return try{ChronoUnit.DAYS.between(LocalDate.now(),LocalDate.parse(s.take(10)))}catch(e:Exception){999}}
fun giornoKey(d:DayOfWeek):String=when(d){DayOfWeek.MONDAY->"lunedi";DayOfWeek.TUESDAY->"martedi";DayOfWeek.WEDNESDAY->"mercoledi";DayOfWeek.THURSDAY->"giovedi";DayOfWeek.FRIDAY->"venerdi";DayOfWeek.SATURDAY->"sabato";else->"domenica"}
fun lezioni(o:JSONObject?,d:LocalDate):List<JSONObject>{val or=o?.optJSONObject("orario")?:return emptyList();val a=or.optJSONArray(giornoKey(d.dayOfWeek))?:or.optJSONArray(d.dayOfWeek.name.lowercase())?:return emptyList();return (0 until a.length()).mapNotNull{a.optJSONObject(it)}.sortedBy{str(it,"inizio","ora","dalle")}}
fun prossimaLezione(o:JSONObject?):Pair<LocalDate,JSONObject>?{val now=LocalTime.now();for(i in 0..7){val d=LocalDate.now().plusDays(i.toLong());for(l in lezioni(o,d)){val ini=str(l,"inizio","ora","dalle");if(i>0||ini.isBlank()||try{LocalTime.parse(ini.take(5))>=now}catch(e:Exception){true})return d to l}};return null}
fun prossimaVerifica(o:JSONObject?):JSONObject?=arr(o,"verifiche").filter{giorniA(str(it,"data","scadenza"))>=0}.minByOrNull{str(it,"data","scadenza")}
fun prossimeTask(o:JSONObject?):List<JSONObject> = arr(o,"task").sortedBy{str(it,"scadenza","data")}
fun medie(o:JSONObject?):List<Pair<String,Double>>{val v=arr(o,"voti");if(v.isNotEmpty())return v.map{str(it,"materia","nome") to (it.optDouble("media",it.optDouble("voto",0.0)))}.filter{it.first.isNotBlank()}.sortedBy{it.second};val ob=o?.optJSONObject("voti")?:return emptyList();return ob.keys().asSequence().map{it to ob.optDouble(it)}.sortedBy{it.second}.toList()}
fun fmtMedia(m:Double):String=if(m==0.0)"—" else String.format(Locale.ITALIAN,"%.2f",m)

@Composable fun App(){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope()
 var schermata by remember{mutableStateOf(Schermata.HOME)}
 var dati by remember{mutableStateOf<JSONObject?>(Sync.cache(ctx))}
 var bigliettini by remember{mutableStateOf(ArchivioLocale.carica(ctx))}
 var stato by remember{mutableStateOf("Dati Notion via GitHub · invio diretto al watch via Bluetooth")}
 var secondi by remember{mutableIntStateOf(25*60)};var attivo by remember{mutableStateOf(false)};var pausa by remember{mutableStateOf(false)}
 LaunchedEffect(attivo){while(attivo&&secondi>0){delay(1000);secondi--};if(attivo&&secondi==0){attivo=false;pausa=!pausa;secondi=if(pausa)5*60 else 25*60}}
 LaunchedEffect(Unit){val d=withContext(Dispatchers.IO){Sync.scarica(ctx)};if(d!=null){dati=d;stato="Aggiornato da Notion (GitHub)"}}
 fun aggiorna(){scope.launch{stato="Aggiorno da Notion…";val d=withContext(Dispatchers.IO){Sync.scarica(ctx)};if(d!=null){dati=d;stato="Aggiornato da Notion (GitHub)"}else stato="Offline: uso la cache"}}
 fun inviaWatch(){stato="Invio al watch…";Toast.makeText(ctx,"Invio al watch…",Toast.LENGTH_SHORT).show();scope.launch{val r=try{withTimeoutOrNull(25000){withContext(Dispatchers.IO){WatchSync.invia(ctx,dati,bigliettini)}}?:"Timeout invio watch: apri Stato watch"}catch(e:Exception){"Errore invio watch: ${e.message}"};stato=r;Toast.makeText(ctx,r,Toast.LENGTH_LONG).show()}}
 SfondoApp{
  Column(Modifier.fillMaxSize().padding(horizontal=18.dp).padding(top=44.dp,bottom=150.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)){
   when(schermata){
    Schermata.HOME->Home(dati,bigliettini,stato,secondi,attivo,pausa,{attivo=!attivo},{schermata=it},{aggiorna()},{inviaWatch()})
    Schermata.TASK->Lista("Task","Le tue task da Notion",prossimeTask(dati).map{str(it,"titolo","nome") to "${str(it,"materia")} · ${dataIt(str(it,"scadenza","data"))} · ${giorniA(str(it,"scadenza","data"))}g"})
    Schermata.VERIFICHE->Lista("Verifiche","Prossime verifiche",arr(dati,"verifiche").sortedBy{str(it,"data")}.map{"${str(it,"materia")} · ${dataIt(str(it,"data"))}" to "${str(it,"argomento","titolo")} · tra ${giorniA(str(it,"data"))} giorni"})
    Schermata.VOTI->Lista("Voti","Medie per materia",medie(dati).map{it.first to "Media ${fmtMedia(it.second)}"})
    Schermata.ORARIO->Orario(dati)
    Schermata.PDF->Pdf(dati,bigliettini,{bigliettini=it;ArchivioLocale.salva(ctx,it)},{stato=it},{inviaWatch()})
    Schermata.BIGLIETTINI->Note(bigliettini,{bigliettini=it;ArchivioLocale.salva(ctx,it)},{inviaWatch()},stato)
    Schermata.POMODORO->Pomo(secondi,attivo,pausa,{attivo=!attivo},{attivo=false;pausa=false;secondi=25*60},{pausa=false;secondi=25*60},{pausa=true;secondi=5*60})
    Schermata.CERCA->Cerca(dati,bigliettini){schermata=it}
    Schermata.WATCH->StatoWatch(stato,{inviaWatch()})
   }
  }
  // Mini-barra tipo player sopra la navigazione
  val pv=prossimaVerifica(dati);val pt=prossimeTask(dati).firstOrNull()
  Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal=16.dp).padding(bottom=96.dp).shadow(14.dp,RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha=0.72f)).border(1.dp,GlassBorder,RoundedCornerShape(24.dp)).padding(12.dp),verticalAlignment=Alignment.CenterVertically){
   Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Rain700),contentAlignment=Alignment.Center){Text("W",color=Color.White,fontWeight=FontWeight.ExtraBold,fontSize=20.sp)}
   Spacer(Modifier.width(10.dp))
   Column(Modifier.weight(1f)){
    Text(if(pv!=null)"${str(pv,"materia")} · verifica ${dataIt(str(pv,"data"))}" else if(pt!=null)str(pt,"titolo") else "Nessuna scadenza",color=Ink,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
    Text("Pomodoro ${secondi/60}:${String.format("%02d",secondi%60)}${if(pausa)" · pausa" else ""}",color=InkSoft,fontSize=13.sp,maxLines=1)}
   Box(Modifier.size(46.dp).clip(CircleShape).background(Rain900).clickable{attivo=!attivo},contentAlignment=Alignment.Center){Text(if(attivo)"❚❚" else "▶",color=Color.White,fontSize=17.sp,fontWeight=FontWeight.Bold)}
  }
  // Barra flottante vetro a pillola + ricerca circolare separata
  Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal=14.dp).padding(bottom=22.dp),verticalAlignment=Alignment.CenterVertically){
   Row(Modifier.weight(1f).shadow(16.dp,RoundedCornerShape(50)).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha=0.66f)).border(1.dp,GlassBorder,RoundedCornerShape(50)).padding(horizontal=6.dp,vertical=7.dp),horizontalArrangement=Arrangement.SpaceEvenly){
    listOf(Schermata.HOME,Schermata.TASK,Schermata.PDF,Schermata.BIGLIETTINI,Schermata.POMODORO).forEach{s->
     val sel=schermata==s
     Column(Modifier.clip(RoundedCornerShape(50)).background(if(sel)Rain300.copy(alpha=0.55f) else Color.Transparent).clickable{schermata=s}.padding(horizontal=11.dp,vertical=5.dp),horizontalAlignment=Alignment.CenterHorizontally){
      Text(s.icona,color=if(sel)Rain900 else InkSoft,fontSize=21.sp,fontWeight=FontWeight.Bold)
      Text(s.label,color=if(sel)Rain900 else InkSoft,fontSize=10.sp,fontWeight=if(sel)FontWeight.Bold else FontWeight.Normal)}}
   }
   Spacer(Modifier.width(10.dp))
   Box(Modifier.size(62.dp).shadow(16.dp,CircleShape).clip(CircleShape).background(Color.White.copy(alpha=0.66f)).border(1.dp,GlassBorder,CircleShape).clickable{schermata=Schermata.CERCA},contentAlignment=Alignment.Center){Text("⌕",color=Rain900,fontSize=28.sp,fontWeight=FontWeight.Bold)}
  }
 }
}

@Composable fun Sezione(t:String){Text(t,color=Ink,fontSize=22.sp,fontWeight=FontWeight.ExtraBold)}
@Composable fun Riga(titolo:String,sotto:String,trailing:String=""){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(titolo,color=Ink,fontWeight=FontWeight.Bold,fontSize=16.sp);if(sotto.isNotBlank())Text(sotto,color=InkSoft,fontSize=13.sp)};if(trailing.isNotBlank())Text(trailing,color=Rain700,fontWeight=FontWeight.ExtraBold,fontSize=16.sp)}}
@Composable fun Lista(titolo:String,sotto:String,righe:List<Pair<String,String>>){
 Titolo(titolo);Sottotitolo(sotto)
 if(righe.isEmpty())GlassCard(Modifier.fillMaxWidth()){Text("Niente da mostrare. Aggiorna da Notion dalla Home.",color=InkSoft)}
 righe.forEach{GlassCard(Modifier.fillMaxWidth()){Riga(it.first,it.second)}}
}
@Composable fun Home(dati:JSONObject?,bigliettini:List<Bigliettino>,stato:String,secondi:Int,attivo:Boolean,pausa:Boolean,onPomo:()->Unit,go:(Schermata)->Unit,aggiorna:()->Unit,invia:()->Unit){
 val ora=LocalTime.now().hour;val saluto=when{ora<6->"Buonanotte";ora<13->"Buongiorno";ora<19->"Buon pomeriggio";else->"Buonasera"}
 Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM",Locale.ITALIAN)).replaceFirstChar{it.uppercase()},color=InkSoft,fontWeight=FontWeight.Bold,fontSize=14.sp)
 Titolo("$saluto 👋")
 Sottotitolo("Wear Student · l'app per chi \"studia\" davvero")
 GlassCard(Modifier.fillMaxWidth()){Text("⌚ Stato invio",color=Rain700,fontSize=12.sp,fontWeight=FontWeight.ExtraBold);Text(stato,color=Ink,fontSize=15.sp,fontWeight=FontWeight.Bold)}
 val pl=prossimaLezione(dati);val pv=prossimaVerifica(dati);val tasks=prossimeTask(dati);val oggi=tasks.filter{str(it,"scadenza","data").take(10)==LocalDate.now().toString()}
 GlassCard(Modifier.fillMaxWidth()){
  Text("PROSSIMA LEZIONE",color=Rain700,fontSize=12.sp,fontWeight=FontWeight.ExtraBold)
  if(pl!=null){Text(str(pl.second,"materia","nome"),color=Ink,fontSize=30.sp,fontWeight=FontWeight.ExtraBold);Text("${dataIt(pl.first.toString())} · ${str(pl.second,"inizio","ora")}–${str(pl.second,"fine")}",color=InkSoft)}
  else Text("Nessuna lezione in orario",color=Ink,fontSize=20.sp,fontWeight=FontWeight.Bold)}
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
  GlassCard(Modifier.weight(1f)){Text("VERIFICA",color=Rain700,fontSize=12.sp,fontWeight=FontWeight.ExtraBold)
   if(pv!=null){Text(str(pv,"materia"),color=Ink,fontSize=22.sp,fontWeight=FontWeight.ExtraBold);Text("${dataIt(str(pv,"data"))} · tra ${giorniA(str(pv,"data"))}g",color=InkSoft,fontSize=13.sp);Text(str(pv,"argomento"),color=InkSoft,fontSize=13.sp,maxLines=2,overflow=TextOverflow.Ellipsis)}
   else Text("Nessuna",color=Ink,fontWeight=FontWeight.Bold)}
  GlassCard(Modifier.weight(1f)){Text("TASK OGGI",color=Rain700,fontSize=12.sp,fontWeight=FontWeight.ExtraBold);Text("${oggi.size}",color=Ink,fontSize=30.sp,fontWeight=FontWeight.ExtraBold);Text(if(tasks.isNotEmpty())"Prossima: ${str(tasks[0],"titolo")}" else "Nessuna task",color=InkSoft,fontSize=13.sp,maxLines=2,overflow=TextOverflow.Ellipsis)}}
 Sezione("Azioni rapide")
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
  GlassButton("⌚ Invia al watch",Modifier.weight(1f),true){invia()};GlassButton("↻ Notion",Modifier.weight(1f)){aggiorna()}}
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
  GlassButton("⌚ Stato watch",Modifier.weight(1f)){go(Schermata.WATCH)};GlassButton("▤ PDF",Modifier.weight(1f)){go(Schermata.PDF)};GlassButton("✎ Bigliettini",Modifier.weight(1f)){go(Schermata.BIGLIETTINI)}}
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
  GlassButton("▦ Verifiche",Modifier.weight(1f)){go(Schermata.VERIFICHE)};GlassButton("★ Voti",Modifier.weight(1f)){go(Schermata.VOTI)};GlassButton("◴ Orario",Modifier.weight(1f)){go(Schermata.ORARIO)}}
 Sezione("Task in arrivo")
 GlassCard(Modifier.fillMaxWidth()){if(tasks.isEmpty())Text("Nessuna task",color=InkSoft);tasks.take(4).forEach{Riga(str(it,"titolo"),"${str(it,"materia")} · ${dataIt(str(it,"scadenza","data"))}","${giorniA(str(it,"scadenza","data"))}g");Spacer(Modifier.height(8.dp))}}
 Sezione("Medie più basse")
 GlassCard(Modifier.fillMaxWidth()){val m=medie(dati);if(m.isEmpty())Text("Nessun voto",color=InkSoft);m.take(3).forEach{Riga(it.first,"Da recuperare",fmtMedia(it.second));Spacer(Modifier.height(8.dp))}}
 Sezione("Pomodoro")
 GlassCard(Modifier.fillMaxWidth()){Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("${secondi/60}:${String.format("%02d",secondi%60)}",color=Ink,fontSize=34.sp,fontWeight=FontWeight.ExtraBold);Text(if(pausa)"Pausa" else "Focus 25 minuti",color=InkSoft)};GlassButton(if(attivo)"Pausa" else "▶ Start",primario=true){onPomo()}}}
 Sezione("PDF e bigliettini recenti")
 GlassCard(Modifier.fillMaxWidth()){val recenti=bigliettini.takeLast(3).reversed();if(recenti.isEmpty())Text("Nessun bigliettino locale: aggiungine uno da PDF o Note.",color=InkSoft);recenti.forEach{Riga(it.titolo,"${it.materia} · ${it.righe.size} righe per il watch");Spacer(Modifier.height(8.dp))};Spacer(Modifier.height(4.dp));GlassButton("⌚ Invia bigliettini al watch",Modifier.fillMaxWidth(),true){invia()}}
 Sezione("Orario di oggi")
 GlassCard(Modifier.fillMaxWidth()){val l=lezioni(dati,LocalDate.now());if(l.isEmpty())Text("Oggi niente lezioni 🎉",color=InkSoft);l.forEach{Riga(str(it,"materia","nome"),"","${str(it,"inizio","ora")}–${str(it,"fine")}");Spacer(Modifier.height(8.dp))}}
}
@Composable fun Orario(dati:JSONObject?){
 Titolo("Orario");Sottotitolo("Settimana da Notion")
 for(i in 0..5){val d=LocalDate.now().with(DayOfWeek.MONDAY).plusDays(i.toLong());val l=lezioni(dati,d);if(l.isNotEmpty()){Sezione(dataIt(d.toString()));GlassCard(Modifier.fillMaxWidth()){l.forEach{Riga(str(it,"materia","nome"),"","${str(it,"inizio","ora")}–${str(it,"fine")}");Spacer(Modifier.height(8.dp))}}}}
}
@Composable fun Pdf(dati:JSONObject?,bigliettini:List<Bigliettino>,salva:(List<Bigliettino>)->Unit,stato:(String)->Unit,invia:()->Unit){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope();var anteprima by remember{mutableStateOf("")}
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null)scope.launch{stato("Leggo il PDF…");try{val testo=withContext(Dispatchers.IO){PdfTools.estraiTesto(ctx,uri)};val righe=PdfTools.schermateWatch(testo);val nome=uri.lastPathSegment?.substringAfterLast('/')?.removeSuffix(".pdf")?:"PDF";salva(bigliettini+Bigliettino(nome,"PDF",righe));anteprima=righe.take(6).joinToString("\n");stato("PDF salvato come bigliettino ($nome). Invio al watch…");invia()}catch(e:Exception){stato("Errore PDF: ${e.message}")}}}
 Titolo("PDF per il watch");Sottotitolo("Scegli un PDF: lo adatto in schermate leggibili sul watch e lo invio subito via Bluetooth.")
 GlassButton("▤ Scegli PDF",Modifier.fillMaxWidth(),true){picker.launch("application/pdf")}
 if(anteprima.isNotBlank())GlassCard(Modifier.fillMaxWidth()){Text("Anteprima watch",color=Ink,fontWeight=FontWeight.ExtraBold);Text(anteprima,color=InkSoft,fontSize=14.sp)}
 GlassButton("⌚ Invia tutto al watch",Modifier.fillMaxWidth()){invia()}
}
@Composable fun Note(bigliettini:List<Bigliettino>,salva:(List<Bigliettino>)->Unit,invia:()->Unit,stato:String){
 var titolo by remember{mutableStateOf("")};var materia by remember{mutableStateOf("")};var testo by remember{mutableStateOf("")}
 Titolo("Bigliettini");Sottotitolo("I tuoi bigliettini: vanno al watch con un tocco.");Text(stato,color=Rain700,fontSize=13.sp,fontWeight=FontWeight.Bold)
 GlassButton("⌚ Invia al watch",Modifier.fillMaxWidth(),true){invia()}
 bigliettini.forEachIndexed{i,b->GlassCard(Modifier.fillMaxWidth()){Riga(b.titolo,"${b.materia} · ${b.righe.size} righe");Text(b.righe.take(4).joinToString("\n"),color=InkSoft,fontSize=13.sp);Spacer(Modifier.height(6.dp));GlassButton("Elimina"){salva(bigliettini.filterIndexed{j,_->j!=i})}}}
 Sezione("Nuovo bigliettino")
 GlassCard(Modifier.fillMaxWidth()){
  OutlinedTextField(titolo,{titolo=it},label={Text("Titolo")},modifier=Modifier.fillMaxWidth())
  OutlinedTextField(materia,{materia=it},label={Text("Materia")},modifier=Modifier.fillMaxWidth())
  OutlinedTextField(testo,{testo=it},label={Text("Testo (una riga per schermata watch)")},modifier=Modifier.fillMaxWidth(),minLines=4)
  Spacer(Modifier.height(8.dp))
  GlassButton("Salva bigliettino",Modifier.fillMaxWidth(),true){if(titolo.isNotBlank()&&testo.isNotBlank()){salva(bigliettini+Bigliettino(titolo,materia,PdfTools.schermateWatch(testo)));titolo="";materia="";testo=""}}}}
@Composable fun Pomo(secondi:Int,attivo:Boolean,pausa:Boolean,toggle:()->Unit,reset:()->Unit,focus:()->Unit,riposo:()->Unit){
 Titolo("Pomodoro");Sottotitolo(if(pausa)"Pausa: respira 🌿" else "Focus: 25 minuti di studio")
 GlassCard(Modifier.fillMaxWidth()){Text("${secondi/60}:${String.format("%02d",secondi%60)}",color=Ink,fontSize=64.sp,fontWeight=FontWeight.ExtraBold);GlassButton(if(attivo)"❚❚ Pausa" else "▶ Start",Modifier.fillMaxWidth(),true){toggle()}}
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){GlassButton("Focus 25",Modifier.weight(1f)){focus()};GlassButton("Pausa 5",Modifier.weight(1f)){riposo()};GlassButton("Reset",Modifier.weight(1f)){reset()}}
}
@Composable fun Cerca(dati:JSONObject?,bigliettini:List<Bigliettino>,go:(Schermata)->Unit){
 var q by remember{mutableStateOf("")}
 Titolo("Cerca");Sottotitolo("Task, verifiche, voti, bigliettini")
 OutlinedTextField(q,{q=it},label={Text("Cerca…")},modifier=Modifier.fillMaxWidth())
 val risultati=mutableListOf<Pair<String,Schermata>>()
 prossimeTask(dati).forEach{risultati.add("✓ ${str(it,"titolo")} · ${dataIt(str(it,"scadenza","data"))}" to Schermata.TASK)}
 arr(dati,"verifiche").forEach{risultati.add("▦ ${str(it,"materia")} · ${dataIt(str(it,"data"))}" to Schermata.VERIFICHE)}
 medie(dati).forEach{risultati.add("★ ${it.first} · ${fmtMedia(it.second)}" to Schermata.VOTI)}
 bigliettini.forEach{risultati.add("✎ ${it.titolo} · ${it.materia}" to Schermata.BIGLIETTINI)}
 risultati.filter{q.isBlank()||it.first.contains(q,true)}.take(30).forEach{r->GlassCard(Modifier.fillMaxWidth().clickable{go(r.second)}){Text(r.first,color=Ink,fontWeight=FontWeight.Bold)}}
}

@Composable fun StatoWatch(stato:String,invia:()->Unit){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope();var info by remember{mutableStateOf("Tocca Aggiorna stato")};var esito by remember{mutableStateOf(stato)}
 fun aggiorna(){info="Controllo connessione…";scope.launch{info=try{withTimeoutOrNull(20000){withContext(Dispatchers.IO){WatchSync.diagnostica(ctx)}}?:"Timeout diagnostica"}catch(e:Exception){"Errore: ${e.message}"}}}
 LaunchedEffect(Unit){aggiorna()}
 Titolo("Stato watch ⌚");Sottotitolo("Connessione Bluetooth/Data Layer telefono → watch")
 GlassCard(Modifier.fillMaxWidth()){Text(info,color=Ink,fontSize=15.sp)}
 GlassCard(Modifier.fillMaxWidth()){Text("Ultimo invio",color=Rain700,fontSize=12.sp,fontWeight=FontWeight.ExtraBold);Text(esito,color=Ink,fontWeight=FontWeight.Bold)}
 GlassButton("↻ Aggiorna stato",Modifier.fillMaxWidth()){aggiorna()}
 GlassButton("Ping al watch",Modifier.fillMaxWidth()){esito="Ping…";Toast.makeText(ctx,"Ping al watch…",Toast.LENGTH_SHORT).show();scope.launch{val r=try{withTimeoutOrNull(15000){withContext(Dispatchers.IO){WatchSync.ping(ctx)}}?:"Timeout ping"}catch(e:Exception){"Errore ping: ${e.message}"};esito=r;Toast.makeText(ctx,r,Toast.LENGTH_LONG).show()}}}
 GlassButton("⌚ Invia dati al watch",Modifier.fillMaxWidth(),true){invia()}
 GlassCard(Modifier.fillMaxWidth()){Text("Se dice Watch non trovato o capability 0:",color=Ink,fontWeight=FontWeight.ExtraBold);Text("1. Disinstalla la vecchia Wear Student da telefono E watch.\n2. Installa i nuovi APK di questa build su entrambi (stesso applicationId com.wearstudent, stessa firma).\n3. Watch acceso e accoppiato via Bluetooth/Wi-Fi.\n4. Riapri qui e tocca Aggiorna stato.",color=InkSoft)}}
