
package com.wearstudent.phone
import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
object WatchSync{
  const val PATH="/wear-student/sync"
  fun payload(dati:JSONObject?,bigliettini:List<Bigliettino>):String{
    val root=if(dati!=null)JSONObject(dati.toString()) else JSONObject()
    val esistenti=root.optJSONArray("bigliettini")?:JSONArray()
    val titoli=mutableSetOf<String>()
    for(i in 0 until esistenti.length()) titoli.add(esistenti.optJSONObject(i)?.optString("titolo")?:"")
    for(b in bigliettini){ if(b.titolo !in titoli){ val o=JSONObject(); o.put("titolo",b.titolo); o.put("materia",b.materia); o.put("righe",JSONArray(b.righe)); esistenti.put(o)}}
    root.put("bigliettini",esistenti); root.put("aggiornato_il",LocalDateTime.now().toString()); root.put("origine","telefono")
    var s=root.toString()
    while(s.toByteArray().size>95000 && esistenti.length()>0){ esistenti.remove(esistenti.length()-1); root.put("bigliettini",esistenti); s=root.toString() }
    return s}
  fun nodi(ctx:Context)=Tasks.await(Wearable.getNodeClient(ctx).connectedNodes,10,TimeUnit.SECONDS)
  fun diagnostica(ctx:Context):String{
    val sb=StringBuilder()
    sb.append("App telefono: ").append(ctx.packageName).append("\n")
    try{ val local=Tasks.await(Wearable.getNodeClient(ctx).localNode,10,TimeUnit.SECONDS); sb.append("Telefono nodo: ").append(local.displayName).append(" (").append(local.id.take(8)).append(")\n") }catch(e:Exception){ sb.append("Nodo locale: ERRORE ").append(e.message).append("\n") }
    try{ val n=nodi(ctx); if(n.isEmpty()) sb.append("Watch collegato: NESSUNO\nControlla: watch acceso, Bluetooth, stessa app Wear Student installata sul watch (versione nuova), telefono e watch accoppiati.\n") else n.forEach{sb.append("Watch collegato: ").append(it.displayName).append(" (").append(it.id.take(8)).append(") vicino=").append(it.isNearby).append("\n")} }catch(e:Exception){ sb.append("NodeClient: ERRORE ").append(e.javaClass.simpleName).append(" ").append(e.message).append("\n") }
    try{ val cap=Tasks.await(Wearable.getCapabilityClient(ctx).getCapability("wear_student_sync",CapabilityClient.FILTER_REACHABLE),10,TimeUnit.SECONDS); sb.append("Capability wear_student_sync: ").append(cap.nodes.size).append(" nodo/i\n"); if(cap.nodes.isEmpty()) sb.append("(se il watch e collegato ma qui e 0: sul watch c'e la vecchia app o firma diversa: disinstalla e reinstalla entrambi i nuovi APK)\n") }catch(e:Exception){ sb.append("Capability: ERRORE ").append(e.message).append("\n") }
    return sb.toString()}
  fun ping(ctx:Context):String{ val n=nodi(ctx); if(n.isEmpty()) return "Watch non trovato: nessun nodo collegato"
    var ok=0; for(node in n){ try{ Tasks.await(Wearable.getMessageClient(ctx).sendMessage(node.id,"/wear-student/message","ping".toByteArray()),10,TimeUnit.SECONDS); ok++ }catch(e:Exception){ Log.w("WatchSync","ping",e) } }
    return if(ok>0) "Ping inviato a $ok watch: controlla il toast sul watch" else "Ping fallito su ${n.size} nodo/i" }
  fun invia(ctx:Context,dati:JSONObject?,bigliettini:List<Bigliettino>):String{
    val json=payload(dati,bigliettini); Log.i("WatchSync","invio bytes="+json.toByteArray().size)
    val nodes=try{ nodi(ctx) }catch(e:Exception){ return "Errore NodeClient: ${e.message}" }
    val req=PutDataMapRequest.create(PATH).apply{ dataMap.putString("json",json); dataMap.putLong("ts",System.currentTimeMillis()) }.asPutDataRequest().setUrgent()
    try{ Tasks.await(Wearable.getDataClient(ctx).putDataItem(req),15,TimeUnit.SECONDS) }catch(e:Exception){ return "Errore DataClient: ${e.javaClass.simpleName} ${e.message}" }
    var msg=0; for(node in nodes){ try{ Tasks.await(Wearable.getMessageClient(ctx).sendMessage(node.id,"/wear-student/message",System.currentTimeMillis().toString().toByteArray()),10,TimeUnit.SECONDS); msg++ }catch(e:Exception){ Log.w("WatchSync","message",e) } }
    return if(nodes.isEmpty()) "Watch NON trovato: dati salvati, si sincronizzano quando il watch si collega. Apri Stato watch." else "Inviato al watch ✅ (${nodes.size} nodo/i, messaggio $msg, ${json.toByteArray().size/1024} KB)" }
}
