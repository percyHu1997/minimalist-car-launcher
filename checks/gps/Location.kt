package android.location
import android.os.*
class Location(var longitude:Double=121.4903155,var latitude:Double=31.2070046, var speed:Float=0f, val bearing:Float=45f,var accuracy:Float=5f) {
    var elapsedRealtimeNanos = SystemClock.time * 1_000_000L
    fun hasAccuracy()=true
    fun hasSpeed()=true
    fun hasBearing()=true
    fun hasBearingAccuracy()=true
    var bearingAccuracyDegrees=1f
    fun distanceTo(other:Location):Float=error("unexpected fallback")
    fun bearingTo(other:Location):Float=error("unexpected fallback")
}
interface LocationListener {
    fun onLocationChanged(location:Location)
    fun onProviderDisabled(provider:String)
    fun onProviderEnabled(provider:String)
    fun onStatusChanged(provider:String?,status:Int,extras:Bundle?)
}
class LocationManager {
    var active:LocationListener?=null
    var registrations=0
    fun requestLocationUpdates(provider:String,ms:Long,m:Float,l:LocationListener,looper:Looper) {
        check(provider == GPS_PROVIDER && ms == 1000L && active == null)
        registrations++
        active=l
    }
    fun removeUpdates(l:LocationListener) {check(l===active);active=null}
    companion object { const val GPS_PROVIDER="gps" }
}
