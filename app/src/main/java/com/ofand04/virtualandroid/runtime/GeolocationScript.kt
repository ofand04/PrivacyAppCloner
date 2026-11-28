package com.ofand04.virtualandroid.runtime

import com.ofand04.virtualandroid.model.LocationPolicy
import java.util.Locale

object GeolocationScript {
    /** Document-start script that replaces the guest page's geolocation and language APIs. Inputs must already be validated. */
    fun build(policy: LocationPolicy, latitude: Double?, longitude: Double?, languageTag: String): String {
        val mode = when (policy) {
            LocationPolicy.FIXED_VIRTUAL -> if (latitude != null && longitude != null) "FIXED" else "UNAVAILABLE"
            LocationPolicy.BLOCKED -> "BLOCKED"
            LocationPolicy.UNAVAILABLE -> "UNAVAILABLE"
        }
        val lat = if (mode == "FIXED") String.format(Locale.ROOT, "%.6f", latitude) else "0"
        val lon = if (mode == "FIXED") String.format(Locale.ROOT, "%.6f", longitude) else "0"
        val lang = languageTag.filter { it.isLetterOrDigit() || it == '-' }
        return """
            (function(){try{
              var mode='$mode',lat=$lat,lon=$lon,lang='$lang';
              function fail(cb){ if(!cb) return; var blocked=(mode==='BLOCKED');
                cb({code:blocked?1:2,message:blocked?'User denied Geolocation':'Position unavailable',PERMISSION_DENIED:1,POSITION_UNAVAILABLE:2,TIMEOUT:3}); }
              var geo={
                getCurrentPosition:function(ok,err){ setTimeout(function(){
                  if(mode==='FIXED'){ if(ok) ok({coords:{latitude:lat,longitude:lon,accuracy:25,altitude:null,altitudeAccuracy:null,heading:null,speed:null},timestamp:Date.now()}); }
                  else fail(err); },0); },
                watchPosition:function(ok,err){ geo.getCurrentPosition(ok,err); return 1; },
                clearWatch:function(){}
              };
              Object.defineProperty(navigator,'geolocation',{get:function(){return geo;},configurable:true});
              Object.defineProperty(navigator,'language',{get:function(){return lang;},configurable:true});
              Object.defineProperty(navigator,'languages',{get:function(){return [lang];},configurable:true});
            }catch(e){}})();
        """.trimIndent()
    }
}
