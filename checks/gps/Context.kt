package android.content

class Context(val gps:android.location.LocationManager, val prefs: TestPreferences = TestPreferences()) {
    var permission = 0
    fun checkSelfPermission(permissionName:String) = permission
    fun getSystemService(c: Class<android.location.LocationManager>): android.location.LocationManager? = gps
    fun getSharedPreferences(name: String, mode: Int): TestPreferences {
        check(name == "last_gps_fix" && mode == MODE_PRIVATE && permission == 0)
        return prefs
    }
    companion object { const val MODE_PRIVATE = 0 }
}

class TestPreferences {
    val saved = mutableMapOf<String,Long>()
    var writes = 0
    fun getLong(name: String, fallback: Long) = saved[name] ?: fallback
    fun edit() = Editor()
    inner class Editor {
        private val pending = mutableMapOf<String,Long>()
        fun putLong(name: String, value: Long) = apply { pending[name] = value }
        fun apply() {
            check(pending.keys == setOf("lon", "lat"))
            saved.putAll(pending)
            writes++
        }
    }
}
