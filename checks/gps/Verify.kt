import android.content.Context
import android.location.*
import android.os.*
import com.minimalist.carlauncher.monitor.GpsCourseMonitor
import com.minimalist.carlauncher.roads.Atlas
import java.io.File

fun main() {
    val atlas = Atlas { File("app/src/main/assets",it).inputStream() }
    val gps=LocationManager()
    val ctx=Context(gps)
    var displayed=false
    var valid=0
    var live=false
    var pulse=false
    var cached=false
    fun create(context: Context) = GpsCourseMonitor(context, {_,fresh->live=fresh}, {lon,lat,fast,oldFix->
        cached=oldFix
        pulse=fast
        check(atlas.find(lon,lat)?.id == 0)
        displayed=true
        valid++
    }, { cached=displayed; pulse=false })
    val monitor=create(ctx)
    ctx.permission=-1
    monitor.start()
    check(gps.active==null)
    ctx.permission=0
    monitor.start()
    monitor.start()
    check(gps.registrations==1)
    monitor.onLocationChanged(Location(accuracy=100f))
    monitor.onLocationChanged(Location(longitude=0.0,latitude=0.0))
    monitor.onLocationChanged(Location(longitude=Double.NaN))
    check(!displayed && !live && ctx.prefs.saved.isEmpty())
    monitor.onLocationChanged(Location())
    check(displayed && !live && valid==1)
    val old=Location()
    Handler.advance(1000)
    monitor.onLocationChanged(Location(speed=10f))
    check(valid==2 && live)
    monitor.onLocationChanged(old)
    check(valid==2)
    Handler.advance(7999)
    check(displayed)
    Handler.advance(1)
    check(displayed && !live && cached && !pulse)
    monitor.onLocationChanged(old)
    check(displayed && cached && valid==2)
    monitor.onLocationChanged(Location(speed=11f))
    check(displayed && live && !cached)
    monitor.onProviderDisabled("gps")
    check(displayed && !live && cached && !pulse)
    Handler.advance(1000)
    monitor.onLocationChanged(Location(speed=.3f))
    check(displayed && !live)
    check(!pulse)
    for ((speed,expected) in listOf(39 to false,40 to true,36 to true,30 to true,29 to false,32 to false,66 to true)) {
        Handler.advance(1000)
        monitor.onLocationChanged(Location(speed=speed/3.6f))
        check(pulse == expected)
    }
    Handler.advance(8000)
    Handler.advance(1000)
    monitor.onLocationChanged(Location(speed=35/3.6f))
    check(!pulse)
    check(ctx.prefs.writes==1)
    Handler.advance(1000)
    monitor.onLocationChanged(Location(longitude=121.540001,latitude=31.220002,speed=25f))
    check(pulse && !cached && ctx.prefs.writes==2)
    Handler.advance(1000)
    monitor.onLocationChanged(Location(accuracy=90f))
    Handler.advance(7000)
    check(cached && !pulse && !live && ctx.prefs.writes==2)
    monitor.stop()
    displayed=false
    check(gps.active==null && Handler.tasks.isEmpty() && !displayed)
    Handler.advance(2000)
    monitor.onLocationChanged(Location(speed=11f))
    check(!displayed)
    // Re-create both the monitor and context with only the persisted pair.
    val restored=Context(gps)
    restored.prefs.saved.putAll(ctx.prefs.saved)
    val restarted=create(restored)
    restored.permission=-1
    restarted.start()
    check(!displayed && gps.active==null)
    restored.permission=0
    restarted.start()
    check(displayed && cached && !pulse && !live && restored.prefs.writes==0)
    val lon=Double.fromBits(restored.prefs.saved.getValue("lon"))
    val lat=Double.fromBits(restored.prefs.saved.getValue("lat"))
    check(lon==121.540001 && lat==31.220002)
    val selector=com.minimalist.carlauncher.roads.FrameSelector(atlas)
    check(selector.select(lon,lat,true)?.city==0 && selector.label.endsWith("浦东新区"))
    restarted.onLocationChanged(Location())
    check(!cached && displayed && restored.prefs.writes==1)
    restarted.stop()
    check(Handler.tasks.isEmpty())
    println("GPS cache, restart, permission gate, invalid fixes, 8s timeout, pulse, recovery and shutdown passed")
}
