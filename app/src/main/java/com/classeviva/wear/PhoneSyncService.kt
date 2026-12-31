
package com.classeviva.wear
import android.content.Intent
import android.widget.Toast
import android.os.Handler
import android.os.Looper
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import org.json.JSONObject
class PhoneSyncService:WearableListenerService(){
  override fun onDataChanged(events:DataEventBuffer){ for(e in events){ if(e.type==DataEvent.TYPE_CHANGED && e.dataItem.uri.path=="/wear-student/sync"){ val json=DataMapItem.fromDataItem(e.dataItem).dataMap.getString("json"); if(json!=null) salva(json) } } }
  override fun onMessageReceived(e:MessageEvent){ val t=String(e.data); if(t.startsWith("{")) salva(t) }
  private fun salva(json:String){ try{ val o=JSONObject(json); if(!o.has("orario") && !o.has("task") && !o.has("bigliettini")) return
    getSharedPreferences("school_data",MODE_PRIVATE).edit().putString("json",json).putLong("ts",System.currentTimeMillis()).apply()
    sendBroadcast(Intent("com.wearstudent.SYNC").setPackage(packageName)); Handler(Looper.getMainLooper()).post{Toast.makeText(this,"Ricevuto dal telefono ✅",Toast.LENGTH_LONG).show()} }catch(e:Exception){} }
}
