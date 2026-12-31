import com.minimalist.carlauncher.roads.*
import java.io.File
import kotlin.math.abs
import kotlin.system.measureNanoTime

private class Counter : Strokes {
    var points = 0
    var lines = 0
    var levels = 0
    override fun point(first: Boolean, x: Float, y: Float) {
        check(x in -2f..1282f && y in -26f..746f)
        points++
        if (first) lines++
    }
    override fun finish(level: Int) { check(level == levels++) }
}

fun main(args: Array<String>) {
    val base = File(args.getOrElse(0) { "app/src/main/assets" })
    val catalog = File(base, "roads/catalog.tsv").readLines().map { it.split('\t') }
    val atlas = Atlas { File(base,it).inputStream() }
    check(atlas.cities.size == catalog.size)
    check(catalog.size == 391 && catalog.map { it[11] }.distinct().size == 34)
    check(catalog.sumOf { it[10].toInt() } == 3207)
    val times = mutableListOf<Long>()
    var points = 0
    fun lon(id: Int) = catalog[id][2].toDouble()
    fun lat(id: Int) = catalog[id][3].toDouble()
    for (city in atlas.cities) {
        val id = city.id
        val row = catalog[id]
        check(atlas.find(lon(id),lat(id)) === city) { "Wrong city for ${row[1]}" }
        val selector = FrameSelector(atlas)
        check(selector.select(lon(id),lat(id)) == city.detail)
        check(selector.label.startsWith(row[1]))
        check(city.detail != null && city.overview != null) { "Missing roads for ${row[1]}" }
        check(city.detail.x(lon(id)) == 640f && city.detail.y(lat(id)) == 360f)
        check(city.overview.contains(lon(id),lat(id)))
        for ((k,frame) in listOf(city.detail, city.overview).withIndex()) {
            val file = File(base,frame.asset)
            check(file.length() == row[4+k].toLong())
            val counter = Counter()
            times += measureNanoTime { readRoads(file.inputStream(),counter) }
            check(counter.lines == row[6+k].toInt() && counter.lines > 0 && counter.levels == 5)
            check(counter.points >= counter.lines * 2)
            points += counter.points
        }
        val next = (1..catalog.size).map { (id + it) % catalog.size }.first { atlas.cities[it].detail != null }
        repeat(2) { check(selector.select(lon(next),lat(next))?.city == id) }
        check(selector.select(lon(id),lat(id))?.city == id)
        repeat(3) { selector.select(lon(next),lat(next)) }
        check(selector.select(lon(next),lat(next))?.city == next)
        repeat(3) { selector.select(0.0,0.0) }
        check(selector.select(0.0,0.0) == null)
    }
    val sh = FrameSelector(atlas)
    val frame = sh.select(121.4903155,31.2070046)!!
    check(abs(frame.x(121.4903155)-675.267f)<0.01f)
    check(abs(frame.y(31.2070046)-449.47f)<0.01f)
    check(sh.select(121.805,31.15)?.overview == true)
    check(sh.select(121.4903155,31.2070046)?.overview == true)
    check(atlas.find(116.391,39.907)?.name == "北京市")
    val district = FrameSelector(atlas)
    val original = district.select(121.4903155,31.2070046)
    check(district.label == "上海市  ·  黄浦区") { district.label }
    repeat(2) { check(district.select(121.54,31.22) == original) }
    check(district.label.endsWith("黄浦区"))
    district.select(121.4903155,31.2070046)
    repeat(3) { check(district.select(121.54,31.22) == original) }
    check(district.label == "上海市  ·  浦东新区")
    repeat(3) { district.select(119.68,29.8) }
    check(district.label == "杭州市  ·  桐庐县") { district.label }
    repeat(3) { district.select(0.0,0.0) }
    check(district.label.isEmpty())
    val restored = FrameSelector(atlas)
    check(restored.select(121.4903155,31.2070046,true) == original)
    check(restored.label == "上海市  ·  黄浦区")
    check(restored.select(121.54,31.22,true) == original)
    check(restored.label.endsWith("浦东新区"))
    restored.select(119.68,29.8,true)
    check(restored.label == "杭州市  ·  桐庐县")
    val reads = mutableListOf<String>()
    val lazySelector = FrameSelector(Atlas { reads.add(it); File(base,it).inputStream() })
    check(reads == listOf("roads/index.bin"))
    repeat(100) { lazySelector.select(121.477,31.236) }
    check(reads == listOf("roads/index.bin","roads/0_area.bin"))

    val elapsed = measureNanoTime {
        repeat(10000) { check(sh.select(121.48,31.22)?.city == 0) }
    }
    println("Checked ${catalog.size} cities, ${times.size} maps, $points vertices, city transitions, GPS projection, leaving coverage")
    println("Host JVM only: P95 decode without drawing ${times.sorted()[(times.size*.95).toInt()] / 1e6} ms, same-city check ${elapsed/1e7} us average")
}
