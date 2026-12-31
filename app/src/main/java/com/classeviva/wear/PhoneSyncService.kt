
package com.classeviva.wear
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import org.json.JSONObject
class PhoneSyncService:WearableListenerService(){
  override fun onDataChanged(events:DataEventBuffer){ for(e in events){ Log.i("PhoneSync","data "+e.dataItem.uri); if(e.type==DataEvent.TYPE_CHANGED && e.dataItem.uri.path=="/wear-student/sync"){ val json=DataMapItem.fromDataItem(e.dataItem).dataMap.getString("json"); if(json!=null) salva(json) } } }
  override fun onMessageReceived(e:MessageEvent){ val t=String(e.data); Log.i("PhoneSync","message "+e.path+" "+t)
    getSharedPreferences("school_data",MODE_PRIVATE).edit().putLong("last_ping_ts",System.currentTimeMillis()).apply()
    if(t.startsWith("{")) salva(t) else toast("Ping dal telefono ✅") }
  override fun onCapabilityChanged(info:CapabilityInfo){ Log.i("PhoneSync","capability "+info.name+" nodes="+info.nodes.size) }
  private fun toast(msg:String){ Handler(Looper.getMainLooper()).post{Toast.makeText(this,msg,Toast.LENGTH_LONG).show()} }
  private fun salva(json:String){ try{ val o=JSONObject(json); if(!o.has("orario") && !o.has("task") && !o.has("bigliettini")) return
    getSharedPreferences("school_data",MODE_PRIVATE).edit().putString("json",json).putLong("ts",System.currentTimeMillis()).putLong("last_received_ts",System.currentTimeMillis()).putInt("last_bytes",json.toByteArray().size).putString("last_source",o.optString("origine","telefono")).apply()
    sendBroadcast(Intent("com.wearstudent.SYNC").setPackage(packageName)); toast("Ricevuto dal telefono ✅") }catch(e:Exception){ Log.w("PhoneSync","salva",e) } }
}
