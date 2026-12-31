
package com.wearstudent.phone
import android.content.Context
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
object WatchSync{
  const val PATH="/wear-student/sync"
  fun payload(dati:JSONObject?,bigliettini:List<Bigliettino>):String{
    val root=if(dati!=null)JSONObject(dati.toString()) else JSONObject()
    val esistenti=root.optJSONArray("bigliettini")?:JSONArray()
    val titoli=mutableSetOf<String>()
    for(i in 0 until esistenti.length()) titoli.add(esistenti.optJSONObject(i)?.optString("titolo")?:"")
    for(b in bigliettini){ if(b.titolo !in titoli){ val o=JSONObject(); o.put("titolo",b.titolo); o.put("materia",b.materia); o.put("righe",JSONArray(b.righe)); esistenti.put(o)}}
    root.put("bigliettini",esistenti)
    root.put("aggiornato_il",LocalDateTime.now().toString())
    root.put("origine","telefono")
    var s=root.toString()
    while(s.toByteArray().size>95000 && esistenti.length()>0){ esistenti.remove(esistenti.length()-1); root.put("bigliettini",esistenti); s=root.toString() }
    return s}
  fun invia(ctx:Context,dati:JSONObject?,bigliettini:List<Bigliettino>):String{
    val json=payload(dati,bigliettini)
    val req=PutDataMapRequest.create(PATH).apply{ dataMap.putString("json",json); dataMap.putLong("ts",System.currentTimeMillis()) }.asPutDataRequest().setUrgent()
    Tasks.await(Wearable.getDataClient(ctx).putDataItem(req))
    var nodi=0
    try{ val cap=Tasks.await(Wearable.getCapabilityClient(ctx).getCapability("wear_student_sync",com.google.android.gms.wearable.CapabilityClient.FILTER_REACHABLE)); nodi=cap.nodes.size }catch(e:Exception){}
    if(nodi==0){ try{ nodi=Tasks.await(Wearable.getNodeClient(ctx).connectedNodes).size }catch(e:Exception){} }
    try{ val nodes=Tasks.await(Wearable.getNodeClient(ctx).connectedNodes); for(n in nodes) Tasks.await(Wearable.getMessageClient(ctx).sendMessage(n.id,"/wear-student/message",System.currentTimeMillis().toString().toByteArray())) }catch(e:Exception){}
    return if(nodi>0) "Inviato al watch ($nodi nodo/i collegato/i)" else "Salvato in Data Layer: si sincronizza appena il watch si collega"}
}
